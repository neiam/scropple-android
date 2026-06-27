package org.neiam.scropple.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.neiam.scropple.app.AppContainer
import org.neiam.scropple.app.engine.AppFilter

@Composable
fun SettingsScreen(container: AppContainer) {
    val prefs = container.prefsStore
    var allowlist by remember { mutableStateOf(prefs.allowlistMode) }
    val persistentNotif by prefs.persistentNotification.collectAsState()
    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* if denied the notification simply won't appear; user can retry */ }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Allow-list mode", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Only scrobble apps you explicitly allow. Off = scrobble " +
                        "everything except the built-in video deny-list.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = allowlist,
                onCheckedChange = { allowlist = it; prefs.allowlistMode = it },
            )
        }

        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Persistent notification", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Show a minimal, always-on indicator that Scropple is active, " +
                        "updated with the current track.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(
                checked = persistentNotif,
                onCheckedChange = { on ->
                    prefs.setPersistentNotification(on)
                    if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                },
            )
        }

        Spacer(Modifier.height(24.dp))
        Text("Filtering", style = MaterialTheme.typography.titleMedium)
        Text(
            "Video apps are filtered out by default. Scropple also drops tracks " +
                "with no artist metadata and tracks under 30 seconds.",
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Default deny-list (${AppFilter.DEFAULT_DENY.size}):",
            style = MaterialTheme.typography.labelMedium,
        )
        AppFilter.DEFAULT_DENY.forEach {
            Text("• $it", style = MaterialTheme.typography.bodySmall)
        }
    }
}
