package org.lynway.wms.feature.operation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.time.delay
import org.lynway.wms.core.FeatureFlags
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.CellDto
import org.lynway.wms.core.network.LocationDto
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
    onConfirm: (targetLocation: LocationDto, quantity: Int) -> Unit,
    viewModel: LocationPickerViewModel = viewModel(
        key = "loc_picker_${title}_${allowContainerTarget}_$preferredZoneType",
        factory = LocationPickerViewModel.provideFactory(
            container = container,
            allowContainerTarget = allowContainerTarget,
            preferredZoneType = preferredZoneType
        )
    )
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            onConsumeScannedCode()
            viewModel.onBarcodeScanned(scannedCode)
        }
    }

    val confirmed = viewModel.confirmedResult
    LaunchedEffect(confirmed) {
        if (confirmed != null) {
            viewModel.consumeConfirmedResult()
            onConfirm(confirmed.first, confirmed.second)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { BottomSheetDefaults.windowInsets }
    ) {
        LocationPickerContent(
            title = title,
            state = viewModel.uiState,
            showQuantity = showQuantity,
            maxQuantity = maxQuantity,
            allowContainerTarget = allowContainerTarget,
            onEvent = viewModel::onEvent,
            onOpenScanner = onOpenScanner
        )
    }
}

@Composable
fun LocationPickerContent(
    title: String,
    state: LocationPickerUiState,
    showQuantity: Boolean = false,
    maxQuantity: Int? = null,
    allowContainerTarget: Boolean = true,
    onEvent: (LocationPickerEvent) -> Unit,
    onOpenScanner: () -> Unit
) {

    val qty = state.qtyInput.text.toIntOrNull() ?: 0
    val isQtyValid = !showQuantity || (qty > 0 && (maxQuantity == null || qty <= maxQuantity))
    val qtyFocusRequester = remember { FocusRequester() }

    // Запрашиваем фокус один раз при появлении шторки
    LaunchedEffect(showQuantity) {
        if (showQuantity && FeatureFlags.AUTO_FOCUS_QTY_IN_PICKER) {
            // Небольшая задержка нужна, чтобы ModalBottomSheet успел инициализироваться и принять фокус
            delay(150)
            qtyFocusRequester.requestFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)

        if (showQuantity) {
            OutlinedTextField(
                value = state.qtyInput,
                onValueChange = { onEvent(LocationPickerEvent.QtyChanged(it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(qtyFocusRequester),

                singleLine = true,
                label = {
                    Text(if (maxQuantity != null) "Количество (доступно: $maxQuantity)" else "Количество")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }

        ScanTextField(
            value = state.scanInput,
            onValueChange = { onEvent(LocationPickerEvent.ScanInputChanged(it)) },
            label = if (allowContainerTarget) "Скан или поиск ячейки / тары" else "Скан или поиск ячейки",
            onScanClick = onOpenScanner,
            onSubmit = { onEvent(LocationPickerEvent.SubmitScan(it)) }
        )

        state.errorText?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        if (state.isLoading) {
            CircularProgressIndicator()
        }

        // Выбор склада
        if (state.warehouses.size > 1) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.warehouses.forEach { whs ->
                    FilterChip(
                        selected = state.selectedWhs?.id == whs.id,
                        onClick = { onEvent(LocationPickerEvent.SelectWarehouse(whs)) },
                        label = { Text(whs.name) },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.selectedWhs?.id == whs.id
                        )
                    )
                }
            }
        }

        // Выбор зоны
        val availableZones = state.zones.filter { it.type != "DISPATCH" && it.type != "RECEIVING" }
        if (availableZones.isNotEmpty()) {
            Text("Зона", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableZones.forEach { zone ->
                    FilterChip(
                        selected = state.selectedZone?.id == zone.id,
                        onClick = { onEvent(LocationPickerEvent.SelectZone(zone)) },
                        label = { Text(zone.name) },
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.selectedZone?.id == zone.id
                        )
                    )
                }
            }
        }

        // Список ячеек показываем ТОЛЬКО если выбрана адресная зона (hasCells == true)
        state.selectedZone?.let { zone ->
            if (zone.hasCells) {
                Text("Выберите ячейку", style = MaterialTheme.typography.labelLarge)
                LazyColumn(
                    modifier = Modifier.height(200.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(state.cells, key = { it.id }) { cell ->
                        val isSelected = state.selectedTarget?.location?.cellId == cell.id &&
                                state.selectedTarget.location.containerId == null
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !cell.notAllowedIn) {
                                    onEvent(LocationPickerEvent.SelectCell(cell))
                                },
                            border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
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

        // Кнопка всегда на экране, меняется только её активность и подпись
        val target = state.selectedTarget
        Button(
            onClick = { onEvent(LocationPickerEvent.ConfirmTarget) },
            modifier = Modifier.fillMaxWidth(),
            enabled = target != null && isQtyValid && !state.isLoading
        ) {
            Text(
                text = if (target != null) {
                    "ОК — разместить в ${target.title}"
                } else {
                    "Выберите место назначения"
                }
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun LocationPickerPreview() {
    val testZone = ZoneDto(id = 1, warehouseId = 1, name = "Хранение А", type = "STORAGE", hasCells = true)
    Surface {
        LocationPickerContent(
            title = "Перемещение товара",
            showQuantity = true,
            maxQuantity = 15,
            state = LocationPickerUiState(
                qtyInput = TextFieldValue("5"),
                zones = listOf(testZone),
                selectedZone = testZone,
                selectedTarget = SelectedTarget(
                    title = "ячейку A-01-01",
                    location = LocationDto(whsId = 1, zoneId = 1, cellId = 10)
                ),
                cells = listOf(
                    CellDto(id = 10, whsId = 1, zoneId = 1, name = "A-01-01", notAllowedIn = false),
                    CellDto(id = 11, whsId = 1, zoneId = 1, name = "A-01-02", notAllowedIn = true)
                )
            ),
            onEvent = {},
            onOpenScanner = {}
        )
    }
}
