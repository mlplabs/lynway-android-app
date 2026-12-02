package org.lynway.wms.feature.operation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.CellDto
import org.lynway.wms.core.network.LocationDto
import org.lynway.wms.core.network.WarehouseDto
import org.lynway.wms.core.network.ZoneDto
import org.lynway.wms.core.ui.components.ScanTextField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerSheet(
    title: String,
    container: AppContainer,
    showQuantity: Boolean = false,
    maxQuantity: Int? = null,
    allowContainerTarget: Boolean = true,
    preferredZoneType: String? = null,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (targetLocation: LocationDto, quantity: Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    var warehouses by remember { mutableStateOf<List<WarehouseDto>>(emptyList()) }
    var selectedWhs by remember { mutableStateOf<WarehouseDto?>(null) }

    var zones by remember { mutableStateOf<List<ZoneDto>>(emptyList()) }
    var selectedZone by remember { mutableStateOf<ZoneDto?>(null) }

    var cells by remember { mutableStateOf<List<CellDto>>(emptyList()) }
    var scanInput by remember { mutableStateOf("") }
    var qtyInput by remember { mutableStateOf("1") }
    var isLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        isLoading = true
        runCatching { container.api.listWarehouses().data }
            .onSuccess { list ->
                warehouses = list
                if (list.size == 1) selectedWhs = list.first()
            }
            .onFailure { errorText = it.message }
        isLoading = false
    }

    LaunchedEffect(selectedWhs) {
        val whs = selectedWhs ?: return@LaunchedEffect
        selectedZone = null
        cells = emptyList()
        isLoading = true
        runCatching { container.api.listZones(whs.id).data }
            .onSuccess { list ->
                zones = list
                val available = list.filter { it.type != "DISPATCH" && it.type != "CARRY" }
                selectedZone = available.firstOrNull { it.type == preferredZoneType }
                    ?: available.singleOrNull()
            }
            .onFailure { errorText = it.message }
        isLoading = false
    }

    LaunchedEffect(selectedZone) {
        val zone = selectedZone ?: return@LaunchedEffect
        cells = emptyList()
        if (zone.hasCells) {
            isLoading = true
            runCatching { container.api.listCells(zone.id).data }
                .onSuccess { cells = it }
                .onFailure { errorText = it.message }
            isLoading = false
        }
    }

    fun resolveScannedTarget(code: String) {
        scope.launch {
            isLoading = true
            errorText = null
            val qty = qtyInput.toIntOrNull() ?: 1
            runCatching { container.api.scanCode(code).data }
                .onSuccess { res ->
                    when (res.type.uppercase()) {
                        "CELL" -> {
                            val cell = res.cell
                            if (cell == null) {
                                errorText = "Ячейка не найдена"
                            } else if (cell.notAllowedIn) {
                                errorText = "Ячейка ${cell.name} закрыта для размещения"
                            } else {
                                onConfirm(LocationDto(cell.whsId, cell.zoneId, cellId = cell.id), qty)
                            }
                        }
                        "CONTAINER" -> {
                            val cnt = res.container
                            val loc = cnt?.location
                            if (!allowContainerTarget) {
                                errorText = "Сюда нельзя поместить в тару"
                            } else if (cnt == null || loc == null) {
                                errorText = "Контейнер не размещён на складе"
                            } else {
                                onConfirm(
                                    LocationDto(loc.whsId, loc.zoneId, cellId = loc.cellId, containerId = cnt.id),
                                    qty
                                )
                            }
                        }
                        else -> errorText = "Код не является ячейкой или контейнером"
                    }
                }
                .onFailure { errorText = it.message ?: "Код не распознан" }
            isLoading = false
        }
    }

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            val code = scannedCode
            onConsumeScannedCode()
            resolveScannedTarget(code)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)

            if (showQuantity) {
                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it.filter { ch -> ch.isDigit() } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = {
                        Text(if (maxQuantity != null) "Количество (доступно: $maxQuantity)" else "Количество")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            ScanTextField(
                value = scanInput,
                onValueChange = { scanInput = it },
                label = if (allowContainerTarget) "Скан ячейки или тары" else "Скан ячейки",
                onScanClick = onOpenScanner,
                onSubmit = { if (it.isNotBlank()) resolveScannedTarget(it) }
            )

            errorText?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            if (isLoading) {
                CircularProgressIndicator()
            }

            // Выбор склада
            if (warehouses.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    warehouses.forEach { whs ->
                        FilterChip(
                            selected = selectedWhs?.id == whs.id,
                            onClick = { selectedWhs = whs },
                            label = { Text(whs.name) }
                        )
                    }
                }
            }

            // Выбор зоны
            val availableZones = zones.filter { it.type != "DISPATCH" && it.type != "RECEIVING" }
            if (availableZones.isNotEmpty()) {
                Text("Зона", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    availableZones.forEach { zone ->
                        FilterChip(
                            selected = selectedZone?.id == zone.id,
                            onClick = { selectedZone = zone },
                            label = { Text(zone.name) }
                        )
                    }
                }
            }

            // Безадресная зона -> кнопка ОК в зону
            selectedZone?.let { zone ->
                val qty = qtyInput.toIntOrNull() ?: 1
                if (!zone.hasCells) {
                    Button(
                        onClick = { onConfirm(LocationDto(zone.warehouseId, zone.id, cellId = null), qty) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !showQuantity || (qty > 0 && (maxQuantity == null || qty <= maxQuantity))
                    ) {
                        Text("ОК — разместить в зону «${zone.name}»")
                    }
                } else {
                    Text("Выберите ячейку", style = MaterialTheme.typography.labelLarge)
                    LazyColumn(
                        modifier = Modifier.height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(cells, key = { it.id }) { cell ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !cell.notAllowedIn) {
                                        onConfirm(LocationDto(cell.whsId, cell.zoneId, cellId = cell.id), qty)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(cell.name, style = MaterialTheme.typography.titleMedium)
                                    if (cell.notAllowedIn) {
                                        Text("Вход запрещён", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}