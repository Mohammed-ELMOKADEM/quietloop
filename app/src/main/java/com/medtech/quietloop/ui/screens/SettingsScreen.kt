package com.medtech.quietloop.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.medtech.quietloop.QuietLoopApplication
import com.medtech.quietloop.ads.AdBannerView
import com.medtech.quietloop.data.model.AppThemeMode
import com.medtech.quietloop.data.model.UserSettings
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    app: QuietLoopApplication,
    settings: UserSettings,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pro Upgrade Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (settings.isProUnlocked) "QuietLoop Pro Active" else "Remove Ads & Unlock All",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (settings.isProUnlocked) {
                            "Thank you for supporting QuietLoop! All sounds are permanently unlocked and ads are disabled."
                        } else {
                            "One-time purchase to permanently remove all banner/rewarded ads and unlock every sound."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!settings.isProUnlocked) {
                        Button(
                            onClick = {
                                // Play Billing purchase flow hook (toggles Pro in debug/test)
                                scope.launch { app.settingsRepository.setProUnlocked(true) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null)
                            Text("  Upgrade to Pro")
                        }
                    }
                }
            }

            // Theme Selector
            Text("Night Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = {
                            scope.launch { app.settingsRepository.setThemeMode(mode) }
                        },
                        label = { Text(mode.displayName) }
                    )
                }
            }

            // Fade-out Duration
            Text("Sleep Timer Fade-Out", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(10, 30, 60).forEach { secs ->
                    FilterChip(
                        selected = settings.fadeOutSeconds == secs,
                        onClick = {
                            scope.launch { app.settingsRepository.setFadeOutSeconds(secs) }
                        },
                        label = { Text("${secs}s") }
                    )
                }
            }

            // Audio Credits
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Audio Credits & Licenses", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Synthetic White, Pink, and Brown noise are generated 100% locally on-device. Additional ambient loops use CC0 / CC BY 4.0 commercial-safe audio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Privacy & Rate App
            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Mohammed-ELMOKADEM"))
                    runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Privacy Policy")
            }

            OutlinedButton(
                onClick = {
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("market://details?id=${context.packageName}")
                    )
                    runCatching { context.startActivity(intent) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Rate QuietLoop on Google Play")
            }

            Spacer(Modifier.height(8.dp))
        }

        AdBannerView(isProUnlocked = settings.isProUnlocked)
    }
}
