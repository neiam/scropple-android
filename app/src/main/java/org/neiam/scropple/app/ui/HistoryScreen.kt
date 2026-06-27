package org.neiam.scropple.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.neiam.scropple.app.AppContainer
import org.neiam.scropple.app.data.db.DispatchEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(container: AppContainer) {
    val rows by container.db.dispatchDao().recent().collectAsState(initial = emptyList())
    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("History", style = MaterialTheme.typography.headlineSmall)
        if (rows.isEmpty()) {
            Text(
                "No scrobbles yet.",
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyColumn {
                items(rows, key = { it.id }) { row -> HistoryRow(row, fmt.format(Date(row.timestampSec * 1000))) }
            }
        }
    }
}

@Composable
private fun HistoryRow(row: DispatchEntity, time: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (row.delivered) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
            contentDescription = if (row.delivered) "delivered" else "pending",
            tint = if (row.delivered) MaterialTheme.colorScheme.primary else Color.Gray,
        )
        Column(Modifier.padding(start = 12.dp)) {
            Text("${row.track}", style = MaterialTheme.typography.titleSmall)
            Text(
                "${row.artist} · ${row.backendId.take(8)} · $time",
                style = MaterialTheme.typography.labelSmall,
                color = Color.Gray,
            )
        }
    }
}
