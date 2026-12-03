package org.lynway.wms.feature.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.ManufacturerDto
import org.lynway.wms.core.network.ResolveItemRequestDto
import org.lynway.wms.core.network.ResolveManufacturerRequestDto
import org.lynway.wms.core.network.UpdateItemRequestDto
import org.lynway.wms.core.ui.components.AppButton
import org.lynway.wms.core.ui.components.ScanTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import org.lynway.wms.core.network.ItemSuggestDto

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ItemFormScreen(
    container: AppContainer,
    baseItemId: Int? = null,
    isEdit: Boolean = false,
    initialBarcode: String = "",
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onSaved: (itemId: Int) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf(initialBarcode) }

    var mfgQuery by remember { mutableStateOf("") }
    var selectedMfg by remember { mutableStateOf<ManufacturerDto?>(null) }
    var mfgSuggestions by remember { mutableStateOf<List<ManufacturerDto>>(emptyList()) }

    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    var tags by remember { mutableStateOf<List<String>>(emptyList()) }
    var tagInput by remember { mutableStateOf("") }
    var isTagFocused by remember { mutableStateOf(false) }
    var tagSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    val tagBringIntoView = remember { BringIntoViewRequester() }
    var resolvedBaseId by remember(baseItemId) { mutableStateOf(baseItemId) }
    var selectedBaseName by remember { mutableStateOf<String?>(null) }
    var nameSuggestions by remember { mutableStateOf<List<ItemSuggestDto>>(emptyList()) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    fun applyExistingItem(
        id: Int,
        itemName: String,
        mfgId: Int?,
        mfgName: String?,
        itemSku: String?,
        itemBarcode: String?,
        itemTags: List<String>,
        hint: String
    ) {
        resolvedBaseId = id
        selectedBaseName = itemName
        name = itemName
        sku = itemSku.orEmpty()
        barcode = itemBarcode.orEmpty()
        tags = itemTags
        if (mfgId != null && !mfgName.isNullOrBlank()) {
            selectedMfg = ManufacturerDto(mfgId, mfgName)
            mfgQuery = mfgName
        } else {
            selectedMfg = null
            mfgQuery = ""
        }
        mfgSuggestions = emptyList()
        nameSuggestions = emptyList()
        infoMessage = hint
    }

    LaunchedEffect(tagSuggestions, isTagFocused) {
        if (isTagFocused || tagSuggestions.isNotEmpty()) {
            delay(150) // ждём открытия клавиатуры
            tagBringIntoView.bringIntoView()
        }
    }

    fun normalizeTagKey(s: String): String =
        s.trim().removePrefix("#").trim().lowercase().replace('ё', 'е')

    fun addTag(raw: String) {
        val clean = raw.trim().removePrefix("#").trim()
        if (clean.isEmpty()) return

        val matchedExisting = tagSuggestions.firstOrNull {
            normalizeTagKey(it) == normalizeTagKey(clean)
        }
        val finalTag = matchedExisting ?: clean.lowercase()

        if (tags.none { normalizeTagKey(it) == normalizeTagKey(finalTag) }) {
            tags = tags + finalTag
        }
        tagInput = ""
    }

    LaunchedEffect(baseItemId) {
        if (baseItemId != null && baseItemId > 0) {
            runCatching { container.api.getItemDetails(baseItemId).data }
                .onSuccess { orig ->
                    applyExistingItem(
                        id = orig.id,
                        itemName = orig.name,
                        mfgId = orig.manufacturerId,
                        mfgName = orig.manufacturerName,
                        itemSku = orig.sku,
                        itemBarcode = orig.barcode,
                        itemTags = orig.tags,
                        hint = if (isEdit) "" else "Базовый товар #${orig.id}. При изменении ключевых полей будет создан клон."
                    )
                    if (isEdit) infoMessage = null
                }
        }
    }

    LaunchedEffect(name, selectedBaseName, isEdit) {
        if (isEdit) return@LaunchedEffect
        val q = name.trim()
        if (q.length < 2 || selectedBaseName == q) {
            nameSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        runCatching { container.api.suggestItems(q, limit = 8).data }
            .onSuccess { nameSuggestions = it }
    }


    LaunchedEffect(mfgQuery, selectedMfg) {
        val q = mfgQuery.trim()
        if (q.isEmpty() || selectedMfg?.name == q) {
            mfgSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        runCatching { container.api.suggestManufacturers(q).data }
            .onSuccess { mfgSuggestions = it }
    }

    LaunchedEffect(tagInput, tags) {
        val q = tagInput.trim().removePrefix("#").trim()
        if (q.isEmpty()) {
            tagSuggestions = emptyList()
            return@LaunchedEffect
        }
        delay(200)
        runCatching { container.api.suggestTags(q, limit = 12).data }
            .onSuccess { list ->
                tagSuggestions = list.filter { sug ->
                    tags.none { normalizeTagKey(it) == normalizeTagKey(sug) }
                }
            }
    }


    LaunchedEffect(scannedCode) {
        val code = scannedCode?.trim()
        if (code.isNullOrEmpty()) return@LaunchedEffect

        onConsumeScannedCode()

        if (isEdit) {
            barcode = code
            return@LaunchedEffect
        }

        scope.launch {
            error = null
            infoMessage = null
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
                        barcode = code
                    }
                }
                .onFailure {
                    // 404 или не найден — просто подставляем ШК для нового товара
                    barcode = code
                }
        }
    }



    fun resolveOrCreateMfg(mfgName: String) {
        scope.launch {
            error = null
            runCatching {
                container.api.resolveManufacturer(
                    ResolveManufacturerRequestDto(name = mfgName.trim())
                ).data.manufacturer
            }.onSuccess { created ->
                selectedMfg = created
                mfgQuery = created.name
                mfgSuggestions = emptyList()
            }.onFailure { e ->
                error = "Не удалось выбрать производителя: ${e.message}"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            baseItemId != null && isEdit -> "Редактировать товар"
                            baseItemId != null -> "Клонировать товар (FCC)"
                            else -> "Новый товар"
                        }
                    )
                },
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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (selectedBaseName != it.trim()) {
                        selectedBaseName = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        if (resolvedBaseId != null && !isEdit) "Наименование * (база #$resolvedBaseId)"
                        else "Наименование *"
                    )
                },
                trailingIcon = {
                    if (resolvedBaseId != null && !isEdit) {
                        IconButton(onClick = {
                            resolvedBaseId = null
                            selectedBaseName = null
                            infoMessage = "Сброшена привязка к базовому товару — будет создан новый"
                        }) {
                            Icon(Icons.Default.Clear, contentDescription = "Отвязать от базового товара")
                        }
                    }
                }
            )

            if (!isEdit && nameSuggestions.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = "Похожие товары в базе:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        nameSuggestions.forEach { sug ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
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
                                    .padding(8.dp)
                            ) {
                                Text(sug.name, style = MaterialTheme.typography.bodyMedium)
                                val sub = listOfNotNull(sug.manufacturerName, sug.sku, sug.barcode)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = mfgQuery,
                onValueChange = {
                    mfgQuery = it
                    if (selectedMfg?.name != it.trim()) {
                        selectedMfg = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = {
                    Text(
                        if (selectedMfg != null) "Производитель (выбран #${selectedMfg!!.id})"
                        else "Производитель"
                    )
                },
                trailingIcon = {
                    Row {
                        if (selectedMfg == null && mfgQuery.trim().isNotBlank()) {
                            IconButton(onClick = { resolveOrCreateMfg(mfgQuery) }) {
                                Icon(Icons.Default.Check, contentDescription = "Подтвердить производителя")
                            }
                        }
                        if (mfgQuery.isNotEmpty()) {
                            IconButton(onClick = {
                                mfgQuery = ""
                                selectedMfg = null
                                mfgSuggestions = emptyList()
                            }) {
                                Icon(Icons.Default.Clear, contentDescription = "Очистить")
                            }
                        }
                    }
                }
            )

            if (selectedMfg == null && mfgQuery.trim().isNotBlank()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        mfgSuggestions.forEach { m ->
                            Text(
                                text = m.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedMfg = m
                                        mfgQuery = m.name
                                        mfgSuggestions = emptyList()
                                    }
                                    .padding(8.dp)
                            )
                        }
                        if (mfgSuggestions.none { it.name.equals(mfgQuery.trim(), ignoreCase = true) }) {
                            TextButton(onClick = { resolveOrCreateMfg(mfgQuery) }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Text(
                                    text = "Создать «${mfgQuery.trim()}»",
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = sku,
                onValueChange = { sku = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Артикул (SKU)") }
            )

            ScanTextField(
                value = barcode,
                onValueChange = { barcode = it },
                label = "Штрихкод",
                onScanClick = onOpenScanner
            )
            Text(
                text = "Теги",
                style = MaterialTheme.typography.titleSmall
            )

            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tags.forEach { tag ->
                        InputChip(
                            selected = true,
                            onClick = { tags = tags.filterNot { it == tag } },
                            label = { Text(tag) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Удалить тег",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(tagBringIntoView),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isTagFocused = it.isFocused },
                    singleLine = true,
                    label = { Text("Добавить тег") },
                    placeholder = { Text("Например: хрупкое, крепеж") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addTag(tagInput) }),
                    trailingIcon = {
                        if (tagInput.trim().isNotBlank()) {
                            IconButton(onClick = { addTag(tagInput) }) {
                                Icon(Icons.Default.Add, contentDescription = "Добавить тег")
                            }
                        }
                    }
                )

                if (tagSuggestions.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        FlowRow(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            tagSuggestions.forEach { sug ->
                                AssistChip(
                                    onClick = { addTag(sug) },
                                    label = { Text("#$sug") }
                                )
                            }
                        }
                    }
                }
            }

            infoMessage?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            Spacer(modifier = Modifier.height(16.dp))

            AppButton(
                onClick = {
                    scope.launch {
                        isSaving = true
                        error = null
                        runCatching {
                            val finalMfgId = if (selectedMfg != null) {
                                selectedMfg!!.id
                            } else if (mfgQuery.trim().isNotBlank()) {
                                container.api.resolveManufacturer(
                                    ResolveManufacturerRequestDto(name = mfgQuery.trim())
                                ).data.manufacturer.id
                            } else {
                                null
                            }

                            if (baseItemId != null && isEdit) {
                                // Прямое обновление существующего товара (PATCH)
                                container.api.updateItem(
                                    baseItemId,
                                    UpdateItemRequestDto(
                                        name = name.trim(),
                                        manufacturerId = finalMfgId,
                                        sku = sku.trim().ifBlank { null },
                                        barcode = barcode.trim().ifBlank { null },
                                        tags = tags
                                    )
                                ).data.id
                            } else {
                                // Создание нового или клонирование товара (POST resolve)
                                container.api.resolveItem(
                                    ResolveItemRequestDto(
                                        baseId = resolvedBaseId,
                                        name = name.trim(),
                                        manufacturerId = finalMfgId,
                                        sku = sku.trim().ifBlank { null },
                                        barcode = barcode.trim().ifBlank { null },
                                        tags = tags
                                    )
                                ).data.item.id
                            }
                        }.onSuccess { savedItemId ->
                            onSaved(savedItemId)
                        }.onFailure {
                            error = it.message ?: "Ошибка сохранения"
                        }
                        isSaving = false
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = name.isNotBlank() && !isSaving
            ) {
                Text(
                    when {
                        isSaving -> "Сохранение..."
                        isEdit -> "Сохранить"
                        else -> "К товару"
                    }
                )
            }

        }
    }
}