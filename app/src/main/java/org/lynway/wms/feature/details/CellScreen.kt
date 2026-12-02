package org.lynway.wms.feature.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.CellDetailsDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CellScreen(
    cellId: Int,
    container: AppContainer,
    onOpenContainer: (Int) -> Unit,
    onOpenItem: (Int) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var cell by remember { mutableStateOf<CellDetailsDto?>(null) }

    LaunchedEffect(cellId) {
        scope.launch {
            runCatching { container.api.getCellById(cellId).data }
                .onSuccess { cell = it }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(cell?.name?.ifBlank { "Ячейка #$cellId" } ?: "Ячейка #$cellId") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            cell?.let { c ->
                if (c.notAllowedIn) {
                    Text("⛔ Размещение запрещено", color = MaterialTheme.colorScheme.error)
                }
                if (c.notAllowedOut) {
                    Text("⛔ Отбор запрещён", color = MaterialTheme.colorScheme.error)
                }

                Text("Содержимое ячейки", style = MaterialTheme.typography.titleMedium)

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(c.containers, key = { "cnt_${it.id}" }) { cnt ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenContainer(cnt.id) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("📦 ${cnt.name.ifBlank { "Тара #${cnt.id}" }}")
                                Text(
                                    "Позиций: ${cnt.itemsCount}, вложенных тар: ${cnt.childContainersCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(c.items, key = { "itm_${it.itemId}" }) { row ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenItem(row.itemId) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("${row.name} — ${row.quantity} шт.")
                            }
                        }
                    }
                }
            }
        }
    }
}
