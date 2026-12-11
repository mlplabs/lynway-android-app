package org.lynway.wms.feature.details.cell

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.lynway.wms.core.di.AppContainer

// 1. Связка с ViewModel (для NavHost)
@Composable
fun CellScreen(
    cellId: Int,
    container: AppContainer,
    onOpenContainer: (Int) -> Unit,
    onOpenItem: (Int) -> Unit,
    onBack: () -> Unit,
    viewModel: CellViewModel = viewModel(
        key = "cell_$cellId",
        factory = CellViewModel.provideFactory(cellId, container)
    )
) {
    CellContent(
        state = viewModel.uiState,
        onOpenContainer = onOpenContainer,
        onOpenItem = onOpenItem,
        onBack = onBack
    )
}

// 2. Чистый UI (Stateless)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CellContent(
    state: CellUiState,
    onOpenContainer: (Int) -> Unit,
    onOpenItem: (Int) -> Unit,
    onBack: () -> Unit
) {
    val cell = state.cell

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(cell?.name?.ifBlank { "Ячейка #${state.cellId}" } ?: "Ячейка #${state.cellId}") },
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

// 3. Превью (заглушка без сети)
@Preview(showBackground = true)
@Composable
private fun CellPreview() {
    CellContent(
        state = CellUiState(cellId = 42),
        onOpenContainer = {},
        onOpenItem = {},
        onBack = {}
    )
}
