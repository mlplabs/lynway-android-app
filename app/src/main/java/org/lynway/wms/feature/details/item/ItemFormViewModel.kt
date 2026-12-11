package org.lynway.wms.feature.details.item

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.ItemSuggestDto
import org.lynway.wms.core.network.ManufacturerDto
import org.lynway.wms.core.network.ResolveItemRequestDto
import org.lynway.wms.core.network.ResolveManufacturerRequestDto
import org.lynway.wms.core.network.UpdateItemRequestDto

// 1. Снимок состояния формы
data class ItemFormUiState(
    val baseItemId: Int? = null,
    val isEdit: Boolean = false,
    val resolvedBaseId: Int? = null,
    val selectedBaseName: String? = null,
    val name: String = "",
    val nameSuggestions: List<ItemSuggestDto> = emptyList(),
    val mfgQuery: String = "",
    val selectedMfg: ManufacturerDto? = null,
    val mfgSuggestions: List<ManufacturerDto> = emptyList(),
    val sku: String = "",
    val barcode: String = "",
    val tags: List<String> = emptyList(),
    val tagInput: String = "",
    val tagSuggestions: List<String> = emptyList(),
    val infoMessage: String? = null,
    val error: String? = null,
    val isSaving: Boolean = false
)

// 2. События от UI
sealed interface ItemFormEvent {
    data class NameChanged(val value: String) : ItemFormEvent
    data object ClearBaseItem : ItemFormEvent
    data class SelectNameSuggestion(val item: ItemSuggestDto) : ItemFormEvent

    data class MfgQueryChanged(val value: String) : ItemFormEvent
    data class SelectMfg(val mfg: ManufacturerDto) : ItemFormEvent
    data object ClearMfg : ItemFormEvent
    data object ResolveOrCreateMfg : ItemFormEvent

    data class SkuChanged(val value: String) : ItemFormEvent
    data class BarcodeChanged(val value: String) : ItemFormEvent

    data class TagInputChanged(val value: String) : ItemFormEvent
    data class AddTag(val rawTag: String) : ItemFormEvent
    data class RemoveTag(val tag: String) : ItemFormEvent

    data object Submit : ItemFormEvent
}

// 3. ViewModel
class ItemFormViewModel(
    private val container: AppContainer,
    private val baseItemId: Int?,
    private val isEdit: Boolean,
    initialBarcode: String
) : ViewModel() {

    var uiState by mutableStateOf(
        ItemFormUiState(
            baseItemId = baseItemId,
            isEdit = isEdit,
            resolvedBaseId = baseItemId,
            barcode = initialBarcode
        )
    )
        private set

    // Одноразовое событие навигации при успешном сохранении
    var savedItemId by mutableStateOf<Int?>(null)
        private set

    private var nameSuggestJob: Job? = null
    private var mfgSuggestJob: Job? = null
    private var tagSuggestJob: Job? = null

    init {
        if (baseItemId != null && baseItemId > 0) {
            loadBaseItem(baseItemId)
        }
    }

    fun onEvent(event: ItemFormEvent) {
        when (event) {
            is ItemFormEvent.NameChanged -> onNameChanged(event.value)
            ItemFormEvent.ClearBaseItem -> {
                uiState = uiState.copy(
                    resolvedBaseId = null,
                    selectedBaseName = null,
                    infoMessage = "Сброшена привязка к базовому товару — будет создан новый"
                )
            }
            is ItemFormEvent.SelectNameSuggestion -> {
                val sug = event.item
                applyExistingItem(
                    id = sug.id,
                    itemName = sug.name,
                    mfgId = sug.manufacturerId,
                    mfgName = sug.manufacturerName,
                    itemSku = sug.sku,
                    itemBarcode = sug.barcode,
                    itemTags = sug.tags,
                    hint = "Выбран товар #${sug.id}. Без изменений — откроется он; с изменениями — создастся копия."
                )
            }
            is ItemFormEvent.MfgQueryChanged -> onMfgQueryChanged(event.value)
            is ItemFormEvent.SelectMfg -> {
                uiState = uiState.copy(
                    selectedMfg = event.mfg,
                    mfgQuery = event.mfg.name,
                    mfgSuggestions = emptyList()
                )
            }
            ItemFormEvent.ClearMfg -> {
                uiState = uiState.copy(mfgQuery = "", selectedMfg = null, mfgSuggestions = emptyList())
            }
            ItemFormEvent.ResolveOrCreateMfg -> resolveOrCreateMfg(uiState.mfgQuery)
            is ItemFormEvent.SkuChanged -> uiState = uiState.copy(sku = event.value)
            is ItemFormEvent.BarcodeChanged -> uiState = uiState.copy(barcode = event.value)
            is ItemFormEvent.TagInputChanged -> onTagInputChanged(event.value)
            is ItemFormEvent.AddTag -> addTag(event.rawTag)
            is ItemFormEvent.RemoveTag -> {
                uiState = uiState.copy(tags = uiState.tags.filterNot { it == event.tag })
            }
            ItemFormEvent.Submit -> submitForm()
        }
    }

    fun onBarcodeScanned(rawCode: String) {
        val code = rawCode.trim()
        if (code.isEmpty()) return

        if (isEdit) {
            uiState = uiState.copy(barcode = code)
            return
        }

        viewModelScope.launch {
            uiState = uiState.copy(error = null, infoMessage = null)
            runCatching { container.api.scanCode(code).data }
                .onSuccess { res ->
                    val found = if (res.type.equals("ITEM", ignoreCase = true)) {
                        res.item ?: res.items.firstOrNull()
                    } else null

                    if (found != null) {
                        applyExistingItem(
                            id = found.id,
                            itemName = found.name,
                            mfgId = found.manufacturerId,
                            mfgName = found.manufacturerName,
                            itemSku = found.sku,
                            itemBarcode = found.barcode ?: code,
                            itemTags = found.tags,
                            hint = "Найден товар #${found.id}. Без изменений — откроется он; с изменениями — создастся копия."
                        )
                    } else {
                        uiState = uiState.copy(barcode = code)
                    }
                }
                .onFailure {
                    uiState = uiState.copy(barcode = code)
                }
        }
    }

    private fun loadBaseItem(id: Int) {
        viewModelScope.launch {
            runCatching { container.api.getItemDetails(id).data }
                .onSuccess { orig ->
                    applyExistingItem(
                        id = orig.id,
                        itemName = orig.name,
                        mfgId = orig.manufacturerId,
                        mfgName = orig.manufacturerName,
                        itemSku = orig.sku,
                        itemBarcode = orig.barcode,
                        itemTags = orig.tags,
                        hint = if (isEdit) null else "Базовый товар #${orig.id}. При изменении ключевых полей будет создан клон."
                    )
                }
        }
    }

    private fun applyExistingItem(
        id: Int,
        itemName: String,
        mfgId: Int?,
        mfgName: String?,
        itemSku: String?,
        itemBarcode: String?,
        itemTags: List<String>,
        hint: String?
    ) {
        val mfg = if (mfgId != null && !mfgName.isNullOrBlank()) ManufacturerDto(mfgId, mfgName) else null
        uiState = uiState.copy(
            resolvedBaseId = id,
            selectedBaseName = itemName,
            name = itemName,
            sku = itemSku.orEmpty(),
            barcode = itemBarcode.orEmpty(),
            tags = itemTags,
            selectedMfg = mfg,
            mfgQuery = mfg?.name.orEmpty(),
            mfgSuggestions = emptyList(),
            nameSuggestions = emptyList(),
            infoMessage = hint
        )
    }

    private fun onNameChanged(value: String) {
        val resetBase = uiState.selectedBaseName != value.trim()
        uiState = uiState.copy(
            name = value,
            selectedBaseName = if (resetBase) null else uiState.selectedBaseName
        )

        nameSuggestJob?.cancel()
        if (isEdit) return

        val q = value.trim()
        if (q.length < 2 || uiState.selectedBaseName == q) {
            uiState = uiState.copy(nameSuggestions = emptyList())
            return
        }

        nameSuggestJob = viewModelScope.launch {
            delay(250)
            runCatching { container.api.suggestItems(q, limit = 8).data }
                .onSuccess { uiState = uiState.copy(nameSuggestions = it) }
        }
    }

    private fun onMfgQueryChanged(value: String) {
        val resetMfg = uiState.selectedMfg?.name != value.trim()
        uiState = uiState.copy(
            mfgQuery = value,
            selectedMfg = if (resetMfg) null else uiState.selectedMfg
        )

        mfgSuggestJob?.cancel()
        val q = value.trim()
        if (q.isEmpty() || uiState.selectedMfg?.name == q) {
            uiState = uiState.copy(mfgSuggestions = emptyList())
            return
        }

        mfgSuggestJob = viewModelScope.launch {
            delay(250)
            runCatching { container.api.suggestManufacturers(q).data }
                .onSuccess { uiState = uiState.copy(mfgSuggestions = it) }
        }
    }

    private fun onTagInputChanged(value: String) {
        uiState = uiState.copy(tagInput = value)
        tagSuggestJob?.cancel()

        val q = value.trim().removePrefix("#").trim()
        if (q.isEmpty()) {
            uiState = uiState.copy(tagSuggestions = emptyList())
            return
        }
        tagSuggestJob = viewModelScope.launch {
            delay(200)
            runCatching { container.api.suggestTags(q, limit = 12).data }
                .onSuccess { list ->
                    val filtered = list.filter { sug ->
                        uiState.tags.none { normalizeTagKey(it) == normalizeTagKey(sug) }
                    }
                    uiState = uiState.copy(tagSuggestions = filtered)
                }
        }
    }
    private fun normalizeTagKey(s: String): String =
        s.trim().removePrefix("#").trim().lowercase().replace('ё', 'е')
    private fun addTag(raw: String) {
        val clean = raw.trim().removePrefix("#").trim()
        if (clean.isEmpty()) return
        val matchedExisting = uiState.tagSuggestions.firstOrNull {
            normalizeTagKey(it) == normalizeTagKey(clean)
        }
        val finalTag = matchedExisting ?: clean.lowercase()
        val updatedTags = if (uiState.tags.none { normalizeTagKey(it) == normalizeTagKey(finalTag) }) {
            uiState.tags + finalTag
        } else {
            uiState.tags
        }
        uiState = uiState.copy(tags = updatedTags, tagInput = "", tagSuggestions = emptyList())
    }
    private fun resolveOrCreateMfg(mfgName: String) {
        viewModelScope.launch {
            uiState = uiState.copy(error = null)
            runCatching {
                container.api.resolveManufacturer(
                    ResolveManufacturerRequestDto(name = mfgName.trim())
                ).data.manufacturer
            }.onSuccess { created ->
                uiState = uiState.copy(
                    selectedMfg = created,
                    mfgQuery = created.name,
                    mfgSuggestions = emptyList()
                )
            }.onFailure { e ->
                uiState = uiState.copy(error = "Не удалось выбрать производителя: ${e.message}")
            }
        }
    }
    private fun submitForm() {
        viewModelScope.launch {
            uiState = uiState.copy(isSaving = true, error = null)
            runCatching {
                val finalMfgId = if (uiState.selectedMfg != null) {
                    uiState.selectedMfg!!.id
                } else if (uiState.mfgQuery.trim().isNotBlank()) {
                    container.api.resolveManufacturer(
                        ResolveManufacturerRequestDto(name = uiState.mfgQuery.trim())
                    ).data.manufacturer.id
                } else {
                    null
                }
                if (baseItemId != null && isEdit) {
                    container.api.updateItem(
                        baseItemId,
                        UpdateItemRequestDto(
                            name = uiState.name.trim(),
                            manufacturerId = finalMfgId,
                            sku = uiState.sku.trim().ifBlank { null },
                            barcode = uiState.barcode.trim().ifBlank { null },
                            tags = uiState.tags
                        )
                    ).data.id
                } else {
                    container.api.resolveItem(
                        ResolveItemRequestDto(
                            baseId = uiState.resolvedBaseId,
                            name = uiState.name.trim(),
                            manufacturerId = finalMfgId,
                            sku = uiState.sku.trim().ifBlank { null },
                            barcode = uiState.barcode.trim().ifBlank { null },
                            tags = uiState.tags
                        )
                    ).data.item.id
                }
            }.onSuccess { id ->
                savedItemId = id
            }.onFailure { e ->
                uiState = uiState.copy(error = e.message ?: "Ошибка сохранения")
            }
            uiState = uiState.copy(isSaving = false)
        }
    }
    companion object {
        fun provideFactory(
            container: AppContainer,
            baseItemId: Int?,
            isEdit: Boolean,
            initialBarcode: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ItemFormViewModel(
                    container = container,
                    baseItemId = baseItemId,
                    isEdit = isEdit,
                    initialBarcode = initialBarcode
                )
            }
        }
    }
}