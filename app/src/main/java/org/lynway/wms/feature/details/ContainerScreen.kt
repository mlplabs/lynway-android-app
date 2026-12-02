package org.lynway.wms.feature.details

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.ContainerDetailsDto
import org.lynway.wms.core.network.DispatchContainerRequestDto
import org.lynway.wms.core.network.LocationDto
import org.lynway.wms.core.network.MoveContainerRequestDto
import org.lynway.wms.core.network.PlaceContainerRequestDto
import org.lynway.wms.core.network.UnnestContainerRequestDto
import org.lynway.wms.feature.operation.LocationPickerSheet
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContainerScreen(
    containerId: Int,
    container: AppContainer,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenChildContainer: (Int) -> Unit,
    onOpenItem: (Int) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var details by remember { mutableStateOf<ContainerDetailsDto?>(null) }
    var pickingAction by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            runCatching { container.api.getContainerById(containerId).data }
                .onSuccess { details = it }
                .onFailure { snackbar.showSnackbar(it.message ?: "Ошибка загрузки") }
        }
    }

    LaunchedEffect(containerId) { reload() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(details?.name?.ifBlank { "Контейнер #$containerId" } ?: "Контейнер #$containerId")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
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
                    Text(path, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (loc == null) {
                        Button(onClick = { pickingAction = "place" }) {
                            Text("Разместить на склад")
                        }
                    } else if (cnt.parentId != 0) {
                        Button(onClick = { pickingAction = "unnest" }) {
                            Text("Извлечь наружу")
                        }
                    } else {
                        Button(onClick = { pickingAction = "move" }) {
                            Text("Переместить тару")
                        }
                        OutlinedButton(onClick = {
                            scope.launch {
                                val from = LocationDto(loc.whsId, loc.zoneId, loc.cellId)
                                runCatching {
                                    container.api.dispatchContainer(
                                        UUID.randomUUID().toString(),
                                        DispatchContainerRequestDto(
                                            containerId = containerId,
                                            from = from
                                        )
                                    )
                                }.onSuccess {
                                    snackbar.showSnackbar("Тара списана в отгрузку")
                                    reload()
                                }.onFailure {
                                    snackbar.showSnackbar(it.message ?: "Ошибка списания")
                                }
                            }
                        }) {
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

    pickingAction?.let { action ->
        LocationPickerSheet(
            title = "Выберите место назначения",
            container = container,
            allowContainerTarget = false,
            scannedCode = scannedCode,
            onConsumeScannedCode = onConsumeScannedCode,
            onOpenScanner = onOpenScanner,
            onDismiss = { pickingAction = null },
            onConfirm = { targetLoc, _ ->
                pickingAction = null
                val loc = details?.location
                scope.launch {
                    runCatching {
                        val key = UUID.randomUUID().toString()
                        when (action) {
                            "place" -> container.api.placeContainer(
                                key,
                                PlaceContainerRequestDto(containerId, targetLoc)
                            )
                            "unnest" -> container.api.unnestContainer(
                                key,
                                UnnestContainerRequestDto(containerId, targetLoc)
                            )
                            else -> {
                                val from = LocationDto(loc!!.whsId, loc.zoneId, loc.cellId)
                                container.api.moveContainer(
                                    key,
                                    MoveContainerRequestDto(containerId, from, targetLoc)
                                )
                            }
                        }
                    }.onSuccess {
                        snackbar.showSnackbar("Выполнено")
                        reload()
                    }.onFailure {
                        snackbar.showSnackbar(it.message ?: "Ошибка операции")
                    }
                }
            }
        )
    }
}
