package com.medtech.quietloop.data.model

enum class SoundCategory(val displayName: String) {
    SYNTHETIC("Synthetic Noise"),
    WEATHER("Weather"),
    NATURE("Nature"),
    COSY_FOCUS("Cosy & Focus")
}

enum class AppThemeMode(val displayName: String) {
    AMOLED_BLACK("AMOLED Black"),
    MIDNIGHT_BLUE("Midnight Blue")
}

data class SoundTrack(
    val id: String,
    val name: String,
    val category: SoundCategory,
    val isPremium: Boolean = false,
    val isSynthetic: Boolean = false
)

data class ActiveTrackState(
    val soundId: String,
    val volume: Float = 0.7f
)

data class SoundPreset(
    val id: String,
    val name: String,
    val description: String,
    val tracks: List<ActiveTrackState>,
    val isBuiltIn: Boolean = false
)

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.AMOLED_BLACK,
    val fadeOutSeconds: Int = 30,
    val isProUnlocked: Boolean = false,
    val rewardedUnlockExpiryMillis: Long = 0L
) {
    fun hasPremiumAccess(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return isProUnlocked || nowMillis < rewardedUnlockExpiryMillis
    }
}

data class MixerUiState(
    val activeTracks: Map<String, Float> = emptyMap(),
    val isPlaying: Boolean = false,
    val timerRemainingSeconds: Long? = null,
    val timerTotalSeconds: Long? = null
)

object SoundCatalog {
    const val MAX_SIMULTANEOUS_TRACKS = 5

    val ALL_SOUNDS = listOf(
        // Synthetic Noise (Generated offline on-device)
        SoundTrack("white_noise", "White Noise", SoundCategory.SYNTHETIC, isPremium = false, isSynthetic = true),
        SoundTrack("pink_noise", "Pink Noise", SoundCategory.SYNTHETIC, isPremium = false, isSynthetic = true),
        SoundTrack("brown_noise", "Brown Noise", SoundCategory.SYNTHETIC, isPremium = false, isSynthetic = true),

        // Weather
        SoundTrack("soft_rain", "Soft Rain", SoundCategory.WEATHER, isPremium = false),
        SoundTrack("heavy_rain_tent", "Rain on Tent", SoundCategory.WEATHER, isPremium = false),
        SoundTrack("distant_thunder", "Distant Thunder", SoundCategory.WEATHER, isPremium = true),
        SoundTrack("gentle_wind", "Gentle Wind", SoundCategory.WEATHER, isPremium = false),

        // Nature
        SoundTrack("ocean_waves", "Ocean Waves", SoundCategory.NATURE, isPremium = false),
        SoundTrack("forest_river", "Forest River", SoundCategory.NATURE, isPremium = false),
        SoundTrack("campfire", "Campfire", SoundCategory.NATURE, isPremium = true),
        SoundTrack("night_crickets", "Night Crickets", SoundCategory.NATURE, isPremium = true),

        // Cosy & Focus
        SoundTrack("box_fan", "Box Fan", SoundCategory.COSY_FOCUS, isPremium = false),
        SoundTrack("night_train", "Night Train", SoundCategory.COSY_FOCUS, isPremium = true),
        SoundTrack("airplane_cabin", "Airplane Cabin", SoundCategory.COSY_FOCUS, isPremium = true),
        SoundTrack("cat_purr", "Cat Purring", SoundCategory.COSY_FOCUS, isPremium = true),
        SoundTrack("cafe_ambience", "Café Ambience", SoundCategory.COSY_FOCUS, isPremium = true),
        SoundTrack("clock_tick", "Soft Clock", SoundCategory.COSY_FOCUS, isPremium = false),
        SoundTrack("library_room", "Quiet Library", SoundCategory.COSY_FOCUS, isPremium = true)
    )

    val BUILT_IN_PRESETS = listOf(
        SoundPreset(
            id = "deep_sleep",
            name = "Deep Sleep",
            description = "Brown noise + soft rain for uninterrupted rest",
            tracks = listOf(
                ActiveTrackState("brown_noise", 0.65f),
                ActiveTrackState("soft_rain", 0.55f)
            ),
            isBuiltIn = true
        ),
        SoundPreset(
            id = "max_focus",
            name = "Max Focus",
            description = "Pink noise + subtle box fan for deep work",
            tracks = listOf(
                ActiveTrackState("pink_noise", 0.50f),
                ActiveTrackState("box_fan", 0.45f)
            ),
            isBuiltIn = true
        ),
        SoundPreset(
            id = "stormy_night",
            name = "Stormy Night",
            description = "Rain on tent + distant thunder + gentle wind",
            tracks = listOf(
                ActiveTrackState("heavy_rain_tent", 0.70f),
                ActiveTrackState("distant_thunder", 0.45f),
                ActiveTrackState("gentle_wind", 0.35f)
            ),
            isBuiltIn = true
        )
    )
}
