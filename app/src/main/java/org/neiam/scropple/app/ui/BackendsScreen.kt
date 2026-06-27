package org.neiam.scropple.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.neiam.scropple.app.AppContainer
import org.neiam.scropple.app.backend.HttpBackend
import org.neiam.scropple.app.backend.LastfmBackend
import org.neiam.scropple.app.backend.ListenBrainzBackend
import org.neiam.scropple.app.backend.ScrobbleData
import org.neiam.scropple.app.data.BackendConfig
import org.neiam.scropple.app.data.BackendType
import java.util.UUID

@Composable
fun BackendsScreen(container: AppContainer) {
    val configs by container.configStore.configs.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Backends", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { showAdd = true }) { Text("Add") }
        }
        Spacer(Modifier.height(12.dp))

        if (configs.isEmpty()) {
            Text(
                "No backends yet. Add Last.fm, ListenBrainz, or a custom HTTP server.",
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(configs, key = { it.id }) { cfg ->
                    BackendRow(
                        cfg = cfg,
                        onToggle = { container.configStore.upsert(cfg.copy(enabled = it)) },
                        onDelete = { container.configStore.remove(cfg.id) },
                    )
                }
            }
        }
    }

    if (showAdd) {
        AddBackendDialog(container, onDismiss = { showAdd = false })
    }
}

@Composable
private fun BackendRow(cfg: BackendConfig, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(cfg.label, style = MaterialTheme.typography.titleMedium)
                Text(cfg.type.name, style = MaterialTheme.typography.labelSmall)
            }
            Switch(checked = cfg.enabled, onCheckedChange = onToggle)
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete")
            }
        }
    }
}

@Composable
private fun AddBackendDialog(container: AppContainer, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(BackendType.HTTP) }
    var label by remember { mutableStateOf("") }
    var field1 by remember { mutableStateOf("") } // url / username / token
    var field2 by remember { mutableStateOf("") } // token / password
    var error by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun test() {
        error = null
        testOk = null
        val name = label.ifBlank { type.name.lowercase() }
        val sample = ScrobbleData(
            artist = "Scropple",
            track = "Test Connection",
            album = null,
            albumArtist = null,
            durationSec = null,
            timestampSec = System.currentTimeMillis() / 1000,
        )
        busy = true
        scope.launch {
            val res: Result<Unit> = when (type) {
                BackendType.HTTP ->
                    HttpBackend("test", name, field1.trim(), field2.trim(), container.httpClient)
                        .updateNowPlaying(sample)
                BackendType.LISTENBRAINZ ->
                    ListenBrainzBackend("test", name, field1.trim(), container.httpClient)
                        .updateNowPlaying(sample)
                BackendType.LASTFM ->
                    LastfmBackend.authenticate(field1.trim(), field2, container.httpClient).map { }
            }
            busy = false
            res.onSuccess { testOk = "Connection OK" }
                .onFailure { error = it.message ?: "Test failed" }
        }
    }

    fun save() {
        error = null
        val id = UUID.randomUUID().toString()
        val name = label.ifBlank { type.name.lowercase() }
        when (type) {
            BackendType.HTTP -> {
                container.configStore.upsert(
                    BackendConfig(id, type, name, httpBaseUrl = field1.trim(), httpToken = field2.trim()),
                )
                onDismiss()
            }
            BackendType.LISTENBRAINZ -> {
                container.configStore.upsert(
                    BackendConfig(id, type, name, listenBrainzToken = field1.trim()),
                )
                onDismiss()
            }
            BackendType.LASTFM -> {
                busy = true
                scope.launch {
                    val res = LastfmBackend.authenticate(field1.trim(), field2, container.httpClient)
                    busy = false
                    res.onSuccess { sk ->
                        container.configStore.upsert(
                            BackendConfig(id, type, name, lastfmSessionKey = sk, lastfmUsername = field1.trim()),
                        )
                        onDismiss()
                    }.onFailure { error = it.message ?: "Last.fm sign-in failed" }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = ::save, enabled = !busy) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Add backend") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BackendType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.name.lowercase()) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = label, onValueChange = { label = it },
                    label = { Text("Label") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                when (type) {
                    BackendType.HTTP -> {
                        OutlinedTextField(field1, { field1 = it }, label = { Text("Base URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(field2, { field2 = it }, label = { Text("Bearer token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    BackendType.LISTENBRAINZ -> {
                        OutlinedTextField(field1, { field1 = it }, label = { Text("User token") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    BackendType.LASTFM -> {
                        OutlinedTextField(field1, { field1 = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            field2, { field2 = it }, label = { Text("Password") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
    )
}
