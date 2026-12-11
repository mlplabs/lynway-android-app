package org.lynway.wms.feature.details.container

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.feature.operation.LocationPickerSheet

// 1. Связка с ViewModel и модальным окном выбора локации
@Composable
fun ContainerScreen(
    containerId: Int,
    container: AppContainer,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenChildContainer: (Int) -> Unit,
    onOpenItem: (Int) -> Unit,
    onBack: () -> Unit,
    viewModel: ContainerViewModel = viewModel(
        key = "container_$containerId",
        factory = ContainerViewModel.provideFactory(containerId, container)
    )
) {
    val snackbar = remember { SnackbarHostState() }
    val state = viewModel.uiState
    val message = viewModel.snackbarMessage

    // Показываем Snackbar, когда ViewModel выставляет сообщение
    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    ContainerContent(
        state = state,
        snackbarHostState = snackbar,
        onEvent = viewModel::onEvent,
        onOpenChildContainer = onOpenChildContainer,
        onOpenItem = onOpenItem,
        onBack = onBack
    )

    // Модальное окно выбора локации оставляем на уровне экрана,
    // чтобы ContainerContent не зависел от AppContainer
    if (state.pickingAction != null) {
        LocationPickerSheet(
            title = "Выберите место назначения",
            container = container,
            allowContainerTarget = false,
            scannedCode = scannedCode,
            onConsumeScannedCode = onConsumeScannedCode,
            onOpenScanner = onOpenScanner,
            onDismiss = { viewModel.onEvent(ContainerEvent.DismissPicking) },
            onConfirm = { targetLoc, _ ->
                viewModel.onEvent(ContainerEvent.ConfirmLocation(targetLoc))
            }
        )
    }
}

// 2. Чистый UI (Stateless)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContainerContent(
    state: ContainerUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onEvent: (ContainerEvent) -> Unit,
    onOpenChildContainer: (Int) -> Unit,
    onOpenItem: (Int) -> Unit,
    onBack: () -> Unit
) {
    val details = state.details

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(details?.name?.ifBlank { "Контейнер #${state.containerId}" } ?: "Контейнер #${state.containerId}")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            details?.let { cnt ->
                val loc = cnt.location
                if (loc != null) {
                    val path = listOfNotNull(
                        loc.whsName.ifBlank { null },
                        loc.zoneName.ifBlank { null },
                        loc.cellName,
                        loc.parentName
                    ).joinToString(" → ")
                    Text(
                        text = path,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (loc == null) {
                        Button(onClick = { onEvent(ContainerEvent.StartPicking("place")) }) {
                            Text("Разместить на склад")
                        }
                    } else if (cnt.parentId != 0) {
                        Button(onClick = { onEvent(ContainerEvent.StartPicking("unnest")) }) {
                            Text("Извлечь наружу")
                        }
                    } else {
                        Button(onClick = { onEvent(ContainerEvent.StartPicking("move")) }) {
                            Text("Переместить тару")
                        }
                        OutlinedButton(onClick = { onEvent(ContainerEvent.DispatchContainer) }) {
                            Text("Отгрузить")
                        }
                    }
                }

                Text("Содержимое тары", style = MaterialTheme.typography.titleMedium)

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(cnt.containers, key = { "cnt_${it.id}" }) { child ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenChildContainer(child.id) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text("📦 ${child.name.ifBlank { "Тара #${child.id}" }}")
                                Text(
                                    "Позиций: ${child.itemsCount}, вложенных тар: ${child.childContainersCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(cnt.items, key = { "itm_${it.itemId}" }) { row ->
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

// 3. Превью (без сети и без LocationPickerSheet)
@Preview(showBackground = true)
@Composable
private fun ContainerPreview() {
    ContainerContent(
        state = ContainerUiState(containerId = 105),
        onEvent = {},
        onOpenChildContainer = {},
        onOpenItem = {},
        onBack = {}
    )
}
