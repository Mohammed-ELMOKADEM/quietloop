package com.medtech.quietloop.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.medtech.quietloop.data.model.MixerUiState
import com.medtech.quietloop.data.model.SoundCatalog
import com.medtech.quietloop.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

object MixerController {
    private val _state = MutableStateFlow(MixerUiState())
    val state: StateFlow<MixerUiState> = _state.asStateFlow()

    internal fun updateState(transform: (MixerUiState) -> MixerUiState) {
        _state.update(transform)
    }

    fun toggleSound(context: Context, soundId: String, defaultVolume: Float = 0.7f) {
        val intent = Intent(context, SoundMixerService::class.java).apply {
            action = SoundMixerService.ACTION_TOGGLE_SOUND
            putExtra(SoundMixerService.EXTRA_SOUND_ID, soundId)
            putExtra(SoundMixerService.EXTRA_VOLUME, defaultVolume)
        }
        startMixerService(context, intent)
    }

    fun setVolume(context: Context, soundId: String, volume: Float) {
        val intent = Intent(context, SoundMixerService::class.java).apply {
            action = SoundMixerService.ACTION_SET_VOLUME
            putExtra(SoundMixerService.EXTRA_SOUND_ID, soundId)
            putExtra(SoundMixerService.EXTRA_VOLUME, volume)
        }
        context.startService(intent)
    }

    fun togglePlayPause(context: Context) {
        val intent = Intent(context, SoundMixerService::class.java).apply {
            action = SoundMixerService.ACTION_TOGGLE_PLAY_PAUSE
        }
        startMixerService(context, intent)
    }

    fun stopAll(context: Context) {
        val intent = Intent(context, SoundMixerService::class.java).apply {
            action = SoundMixerService.ACTION_STOP_ALL
        }
        context.startService(intent)
    }

    fun applyPreset(context: Context, tracks: Map<String, Float>) {
        val intent = Intent(context, SoundMixerService::class.java).apply {
            action = SoundMixerService.ACTION_APPLY_PRESET
            putExtra(SoundMixerService.EXTRA_PRESET_IDS, tracks.keys.toTypedArray())
            putExtra(SoundMixerService.EXTRA_PRESET_VOLS, tracks.values.toFloatArray())
        }
        startMixerService(context, intent)
    }

    fun startTimer(context: Context, minutes: Int, fadeOutSeconds: Int) {
        val intent = Intent(context, SoundMixerService::class.java).apply {
            action = SoundMixerService.ACTION_START_TIMER
            putExtra(SoundMixerService.EXTRA_TIMER_MINUTES, minutes)
            putExtra(SoundMixerService.EXTRA_FADE_SECONDS, fadeOutSeconds)
        }
        startMixerService(context, intent)
    }

    fun cancelTimer(context: Context) {
        val intent = Intent(context, SoundMixerService::class.java).apply {
            action = SoundMixerService.ACTION_CANCEL_TIMER
        }
        context.startService(intent)
    }

    private fun startMixerService(context: Context, intent: Intent) {
        context.startForegroundService(intent)
    }
}

class SoundMixerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val players = mutableMapOf<String, ExoPlayer>()
    private var timerJob: Job? = null
    private var fadeOutSeconds: Int = 30
    private lateinit var mediaSession: MediaSessionCompat

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        mediaSession = MediaSessionCompat(this, "QuietLoopSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    if (!MixerController.state.value.isPlaying) {
                        MixerController.togglePlayPause(this@SoundMixerService)
                    }
                }

                override fun onPause() {
                    if (MixerController.state.value.isPlaying) {
                        MixerController.togglePlayPause(this@SoundMixerService)
                    }
                }

                override fun onStop() {
                    MixerController.stopAll(this@SoundMixerService)
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_SOUND -> {
                val soundId = intent.getStringExtra(EXTRA_SOUND_ID) ?: return START_NOT_STICKY
                val volume = intent.getFloatExtra(EXTRA_VOLUME, 0.7f)
                handleToggleSound(soundId, volume)
            }
            ACTION_SET_VOLUME -> {
                val soundId = intent.getStringExtra(EXTRA_SOUND_ID) ?: return START_NOT_STICKY
                val volume = intent.getFloatExtra(EXTRA_VOLUME, 0.7f).coerceIn(0f, 1f)
                handleSetVolume(soundId, volume)
            }
            ACTION_TOGGLE_PLAY_PAUSE -> handleTogglePlayPause()
            ACTION_STOP_ALL -> handleStopAll()
            ACTION_APPLY_PRESET -> {
                val ids = intent.getStringArrayExtra(EXTRA_PRESET_IDS) ?: emptyArray()
                val vols = intent.getFloatArrayExtra(EXTRA_PRESET_VOLS) ?: FloatArray(0)
                handleApplyPreset(ids, vols)
            }
            ACTION_START_TIMER -> {
                val mins = intent.getIntExtra(EXTRA_TIMER_MINUTES, 30)
                fadeOutSeconds = intent.getIntExtra(EXTRA_FADE_SECONDS, 30)
                handleStartTimer(mins)
            }
            ACTION_CANCEL_TIMER -> {
                timerJob?.cancel()
                timerJob = null
                restoreAllVolumes()
                MixerController.updateState { it.copy(timerRemainingSeconds = null, timerTotalSeconds = null) }
                updateNotification()
            }
        }
        return START_STICKY
    }

    private fun handleToggleSound(soundId: String, defaultVolume: Float) {
        val current = MixerController.state.value.activeTracks
        if (current.containsKey(soundId)) {
            players.remove(soundId)?.release()
            val updated = current - soundId
            MixerController.updateState {
                it.copy(
                    activeTracks = updated,
                    isPlaying = updated.isNotEmpty() && it.isPlaying
                )
            }
            if (updated.isEmpty()) {
                handleStopAll()
                return
            }
        } else {
            if (current.size >= SoundCatalog.MAX_SIMULTANEOUS_TRACKS) return
            val player = createPlayerForSound(soundId, defaultVolume)
            if (player != null) {
                players[soundId] = player
                player.play()
                val updated = current + (soundId to defaultVolume)
                MixerController.updateState {
                    it.copy(activeTracks = updated, isPlaying = true)
                }
            }
        }
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    private fun handleSetVolume(soundId: String, volume: Float) {
        players[soundId]?.volume = volume
        MixerController.updateState { state ->
            if (state.activeTracks.containsKey(soundId)) {
                state.copy(activeTracks = state.activeTracks + (soundId to volume))
            } else {
                state
            }
        }
    }

    private fun handleTogglePlayPause() {
        val current = MixerController.state.value
        if (current.activeTracks.isEmpty()) return
        val nextPlaying = !current.isPlaying
        players.values.forEach { player ->
            if (nextPlaying) player.play() else player.pause()
        }
        MixerController.updateState { it.copy(isPlaying = nextPlaying) }
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    private fun handleApplyPreset(ids: Array<String>, vols: FloatArray) {
        players.values.forEach { it.release() }
        players.clear()

        val newMap = linkedMapOf<String, Float>()
        ids.take(SoundCatalog.MAX_SIMULTANEOUS_TRACKS).forEachIndexed { index, soundId ->
            val vol = vols.getOrElse(index) { 0.7f }.coerceIn(0f, 1f)
            val player = createPlayerForSound(soundId, vol)
            if (player != null) {
                players[soundId] = player
                player.play()
                newMap[soundId] = vol
            }
        }

        MixerController.updateState {
            it.copy(activeTracks = newMap, isPlaying = newMap.isNotEmpty())
        }
        if (newMap.isNotEmpty()) {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun handleStartTimer(minutes: Int) {
        timerJob?.cancel()
        val totalSec = (minutes * 60L).coerceAtLeast(10L)
        MixerController.updateState {
            it.copy(timerRemainingSeconds = totalSec, timerTotalSeconds = totalSec)
        }
        startForeground(NOTIFICATION_ID, buildNotification())

        timerJob = serviceScope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1000L)
                remaining--
                MixerController.updateState { it.copy(timerRemainingSeconds = remaining) }

                // Progressive fade-out during the last fadeOutSeconds
                if (remaining <= fadeOutSeconds && fadeOutSeconds > 0) {
                    val factor = remaining.toFloat() / fadeOutSeconds.toFloat()
                    val baseVolumes = MixerController.state.value.activeTracks
                    players.forEach { (id, player) ->
                        val baseVol = baseVolumes[id] ?: 0.7f
                        player.volume = (baseVol * factor).coerceIn(0f, 1f)
                    }
                }

                if (remaining % 15L == 0L || remaining <= 10L) {
                    updateNotification()
                }
            }
            handleStopAll()
        }
    }

    private fun restoreAllVolumes() {
        val baseVolumes = MixerController.state.value.activeTracks
        players.forEach { (id, player) ->
            player.volume = baseVolumes[id] ?: 0.7f
        }
    }

    private fun handleStopAll() {
        timerJob?.cancel()
        timerJob = null
        players.values.forEach { it.release() }
        players.clear()
        MixerController.updateState {
            MixerUiState(activeTracks = emptyMap(), isPlaying = false)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createPlayerForSound(soundId: String, volume: Float): ExoPlayer? {
        val track = SoundCatalog.ALL_SOUNDS.firstOrNull { it.id == soundId }
        val mediaUri: Uri = if (track?.isSynthetic == true) {
            val wavFile = SyntheticNoiseGenerator.getOrCreateNoiseWav(this, soundId)
            Uri.fromFile(wavFile)
        } else {
            val resId = resources.getIdentifier(soundId, "raw", packageName)
            if (resId != 0) {
                Uri.parse("android.resource://$packageName/$resId")
            } else {
                // Graceful fallback to synthetic pink noise if .ogg asset is not yet bundled in res/raw
                val fallback = SyntheticNoiseGenerator.getOrCreateNoiseWav(this, "pink_noise")
                Uri.fromFile(fallback)
            }
        }

        return ExoPlayer.Builder(this).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            repeatMode = Player.REPEAT_MODE_ONE
            this.volume = volume
            prepare()
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "QuietLoop Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Active ambient sound mixer and sleep timer controls"
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification() {
        updateMediaSessionState()
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun updateMediaSessionState() {
        val state = MixerController.state.value
        val playbackState = if (state.isPlaying) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_PAUSED
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_STOP

        mediaSession.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(playbackState, PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1.0f)
                .build()
        )

        val timerText = state.timerRemainingSeconds?.let { sec ->
            val mins = sec / 60
            val remSec = sec % 60
            String.format(Locale.US, " · Timer %02d:%02d", mins, remSec)
        } ?: ""

        mediaSession.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, "QuietLoop (${state.activeTracks.size} active)")
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, (if (state.isPlaying) "Playing" else "Paused") + timerText)
                .build()
        )
    }

    private fun buildNotification(): Notification {
        val state = MixerController.state.value
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIntent = PendingIntent.getForegroundService(
            this,
            1,
            Intent(this, SoundMixerService::class.java).apply { action = ACTION_TOGGLE_PLAY_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getForegroundService(
            this,
            2,
            Intent(this, SoundMixerService::class.java).apply { action = ACTION_STOP_ALL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timerText = state.timerRemainingSeconds?.let { sec ->
            val mins = sec / 60
            val remSec = sec % 60
            String.format(Locale.US, " · Timer %02d:%02d", mins, remSec)
        } ?: ""

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(if (state.isPlaying) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause)
            .setContentTitle("QuietLoop (${state.activeTracks.size} active)")
            .setContentText((if (state.isPlaying) "Playing" else "Paused") + timerText)
            .setContentIntent(openAppIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(state.isPlaying)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1)
            )
            .addAction(
                if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (state.isPlaying) "Pause" else "Play",
                playPauseIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop",
                stopIntent
            )
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        timerJob?.cancel()
        players.values.forEach { it.release() }
        players.clear()
        mediaSession.isActive = false
        mediaSession.release()
        serviceScope.cancel()
    }

    companion object {
        private const val CHANNEL_ID = "quietloop_playback"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_TOGGLE_SOUND = "com.medtech.quietloop.ACTION_TOGGLE_SOUND"
        const val ACTION_SET_VOLUME = "com.medtech.quietloop.ACTION_SET_VOLUME"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.medtech.quietloop.ACTION_TOGGLE_PLAY_PAUSE"
        const val ACTION_STOP_ALL = "com.medtech.quietloop.ACTION_STOP_ALL"
        const val ACTION_APPLY_PRESET = "com.medtech.quietloop.ACTION_APPLY_PRESET"
        const val ACTION_START_TIMER = "com.medtech.quietloop.ACTION_START_TIMER"
        const val ACTION_CANCEL_TIMER = "com.medtech.quietloop.ACTION_CANCEL_TIMER"

        const val EXTRA_SOUND_ID = "extra_sound_id"
        const val EXTRA_VOLUME = "extra_volume"
        const val EXTRA_PRESET_IDS = "extra_preset_ids"
        const val EXTRA_PRESET_VOLS = "extra_preset_vols"
        const val EXTRA_TIMER_MINUTES = "extra_timer_minutes"
        const val EXTRA_FADE_SECONDS = "extra_fade_seconds"
    }
}
