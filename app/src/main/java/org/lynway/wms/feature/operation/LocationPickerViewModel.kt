package org.lynway.wms.feature.operation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.launch
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.CellDto
import org.lynway.wms.core.network.LocationDto
import org.lynway.wms.core.network.WarehouseDto
import org.lynway.wms.core.network.ZoneDto
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

// Описание выбранного места назначения (зона, ячейка или контейнер)
data class SelectedTarget(
    val title: String,
    val location: LocationDto
)

// Снимок состояния шторки
data class LocationPickerUiState(
    val warehouses: List<WarehouseDto> = emptyList(),
    val selectedWhs: WarehouseDto? = null,
    val zones: List<ZoneDto> = emptyList(),
    val selectedZone: ZoneDto? = null,
    val cells: List<CellDto> = emptyList(),
    val scanInput: String = "",
    val selectedTarget: SelectedTarget? = null,
    val qtyInput: TextFieldValue = TextFieldValue(
        text = "1",
        selection = TextRange(0, 1) // Выделяем от 0 до 1 символа при старте
    ),
    val isLoading: Boolean = false,
    val errorText: String? = null
)

// Действия пользователя
sealed interface LocationPickerEvent {
    data class QtyChanged(val value: TextFieldValue) : LocationPickerEvent
    data class ScanInputChanged(val value: String) : LocationPickerEvent
    data class SubmitScan(val code: String) : LocationPickerEvent
    data class SelectWarehouse(val whs: WarehouseDto) : LocationPickerEvent
    data class SelectZone(val zone: ZoneDto) : LocationPickerEvent
    data class SelectCell(val cell: CellDto) : LocationPickerEvent
    data object ConfirmTarget : LocationPickerEvent
}

class LocationPickerViewModel(
    private val container: AppContainer,
    private val allowContainerTarget: Boolean,
    private val preferredZoneType: String?
) : ViewModel() {

    var uiState by mutableStateOf(LocationPickerUiState())
        private set

    // Одноразовый результат выбора для передачи наружу
    var confirmedResult by mutableStateOf<Pair<LocationDto, Int>?>(null)
        private set

    init {
        loadWarehouses()
    }

    fun consumeConfirmedResult() {
        confirmedResult = null
    }

    fun onEvent(event: LocationPickerEvent) {
        when (event) {
            is LocationPickerEvent.QtyChanged -> {
                val digitsOnly = event.value.text.filter { it.isDigit() }
                uiState = uiState.copy(
                    qtyInput = event.value.copy(text = digitsOnly)
                )
            }
            is LocationPickerEvent.ScanInputChanged -> {
                // При ручном вводе деактивируем выбранную зону и сбрасываем старую цель
                uiState = uiState.copy(
                    scanInput = event.value,
                    selectedZone = if (event.value.isNotEmpty()) null else uiState.selectedZone,
                    cells = if (event.value.isNotEmpty()) emptyList() else uiState.cells,
                    selectedTarget = if (event.value.isNotEmpty()) null else uiState.selectedTarget,
                    errorText = null
                )
            }
            is LocationPickerEvent.SubmitScan -> {
                if (event.code.isNotBlank()) {
                    resolveScannedTarget(event.code)
                }
            }
            is LocationPickerEvent.SelectWarehouse -> selectWarehouse(event.whs)
            is LocationPickerEvent.SelectZone -> selectZone(event.zone)
            is LocationPickerEvent.SelectCell -> {
                val cell = event.cell
                if (!cell.notAllowedIn) {
                    uiState = uiState.copy(
                        selectedTarget = SelectedTarget(
                            title = "ячейку ${cell.name}",
                            location = LocationDto(cell.whsId, cell.zoneId, cellId = cell.id)
                        ),
                        errorText = null
                    )
                }
            }
            LocationPickerEvent.ConfirmTarget -> {
                val target = uiState.selectedTarget ?: return
                val qty = uiState.qtyInput.text.toIntOrNull() ?: 1
                confirmedResult = target.location to qty
            }
        }
    }

    fun onBarcodeScanned(code: String) {
        if (code.isNotBlank()) {
            uiState = uiState.copy(scanInput = code)
            resolveScannedTarget(code)
        }
    }

    private fun loadWarehouses() {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorText = null)
            runCatching { container.api.listWarehouses().data }
                .onSuccess { list ->
                    uiState = uiState.copy(warehouses = list, isLoading = false)
                    if (list.size == 1) {
                        selectWarehouse(list.first())
                    }
                }
                .onFailure { e ->
                    uiState = uiState.copy(isLoading = false, errorText = e.message)
                }
        }
    }

    private fun selectWarehouse(whs: WarehouseDto) {
        uiState = uiState.copy(
            selectedWhs = whs,
            selectedZone = null,
            zones = emptyList(),
            cells = emptyList(),
            selectedTarget = null,
            isLoading = true,
            errorText = null
        )
        viewModelScope.launch {
            runCatching { container.api.listZones(whs.id).data }
                .onSuccess { list ->
                    val available = list.filter { it.type != "DISPATCH" && it.type != "CARRY" }
                    val autoZone = available.firstOrNull { it.type == preferredZoneType }
                        ?: available.singleOrNull()

                    uiState = uiState.copy(zones = list, isLoading = false)
                    if (autoZone != null) {
                        selectZone(autoZone)
                    }
                }
                .onFailure { e ->
                    uiState = uiState.copy(isLoading = false, errorText = e.message)
                }
        }
    }

    private fun selectZone(zone: ZoneDto) {
        // Повторное нажатие на выбранную зону деактивирует её
        if (uiState.selectedZone?.id == zone.id) {
            uiState = uiState.copy(
                selectedZone = null,
                cells = emptyList(),
                selectedTarget = null,
                errorText = null
            )
            return
        }

        // Если зона безадресная (hasCells == false), сразу делаем её выбранной целью
        val initialTarget = if (!zone.hasCells) {
            SelectedTarget(
                title = "зону «${zone.name}»",
                location = LocationDto(zone.warehouseId, zone.id, cellId = null)
            )
        } else {
            null
        }

        uiState = uiState.copy(
            selectedZone = zone,
            cells = emptyList(),
            scanInput = "",
            selectedTarget = initialTarget,
            errorText = null
        )

        if (!zone.hasCells) return

        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true)
            runCatching { container.api.listCells(zone.id).data }
                .onSuccess { uiState = uiState.copy(cells = it, isLoading = false) }
                .onFailure { e -> uiState = uiState.copy(isLoading = false, errorText = e.message) }
        }
    }

    private fun resolveScannedTarget(code: String) {
        viewModelScope.launch {
            // Деактивируем ручной выбор зоны, так как сканируется конкретный объект
            uiState = uiState.copy(
                isLoading = true,
                errorText = null,
                selectedZone = null,
                cells = emptyList(),
                selectedTarget = null
            )
            runCatching { container.api.scanCode(code.trim()).data }
                .onSuccess { res ->
                    when (res.type.uppercase()) {
                        "CELL" -> {
                            val cell = res.cell
                            if (cell == null) {
                                uiState = uiState.copy(errorText = "Ячейка не найдена")
                            } else if (cell.notAllowedIn) {
                                uiState = uiState.copy(errorText = "Ячейка ${cell.name} закрыта для размещения")
                            } else {
                                uiState = uiState.copy(
                                    selectedTarget = SelectedTarget(
                                        title = "ячейку ${cell.name}",
                                        location = LocationDto(cell.whsId, cell.zoneId, cellId = cell.id)
                                    )
                                )
                            }
                        }
                        "CONTAINER" -> {
                            val cnt = res.container
                            val loc = cnt?.location
                            if (!allowContainerTarget) {
                                uiState = uiState.copy(errorText = "Сюда нельзя поместить в тару")
                            } else if (cnt == null || loc == null) {
                                uiState = uiState.copy(errorText = "Контейнер не размещён на складе")
                            } else {
                                val titleName = cnt.name.ifBlank { "тару #${cnt.id}" }
                                uiState = uiState.copy(
                                    selectedTarget = SelectedTarget(
                                        title = titleName,
                                        location = LocationDto(
                                            loc.whsId,
                                            loc.zoneId,
                                            cellId = loc.cellId,
                                            containerId = cnt.id
                                        )
                                    )
                                )
                            }
                        }
                        else -> uiState = uiState.copy(errorText = "Код не является ячейкой или контейнером")
                    }
                }
                .onFailure { e ->
                    uiState = uiState.copy(errorText = e.message ?: "Код не распознан")
                }
            uiState = uiState.copy(isLoading = false)
        }
    }
    companion object {
        fun provideFactory(
            container: AppContainer,
            allowContainerTarget: Boolean,
            preferredZoneType: String?
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                LocationPickerViewModel(
                    container = container,
                    allowContainerTarget = allowContainerTarget,
                    preferredZoneType = preferredZoneType
                )
            }
        }
    }
}