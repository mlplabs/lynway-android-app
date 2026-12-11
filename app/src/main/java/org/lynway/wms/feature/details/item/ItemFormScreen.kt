package org.lynway.wms.feature.details.item

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.ManufacturerDto
import org.lynway.wms.core.ui.components.AppButton
import org.lynway.wms.core.ui.components.ScanTextField

// 1. Связка с ViewModel (вызов в NavHost остается без изменений)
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
    onBack: () -> Unit,
    viewModel: ItemFormViewModel = viewModel(
        key = "item_form_${baseItemId}_${isEdit}_$initialBarcode",
        factory = ItemFormViewModel.provideFactory(container, baseItemId, isEdit, initialBarcode)
    )
) {
    LaunchedEffect(scannedCode) {
        val code = scannedCode?.trim()
        if (!code.isNullOrEmpty()) {
            onConsumeScannedCode()
            viewModel.onBarcodeScanned(code)
        }
    }

    val savedId = viewModel.savedItemId
    LaunchedEffect(savedId) {
        if (savedId != null) {
            onSaved(savedId)
        }
    }

    ItemFormContent(
        state = viewModel.uiState,
        onEvent = viewModel::onEvent,
        onOpenScanner = onOpenScanner,
        onBack = onBack
    )
}

// 2. Чистый UI (Stateless)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ItemFormContent(
    state: ItemFormUiState,
    onEvent: (ItemFormEvent) -> Unit,
    onOpenScanner: () -> Unit,
    onBack: () -> Unit
) {
    var isTagFocused by remember { mutableStateOf(false) }
    val tagBringIntoView = remember { BringIntoViewRequester() }

    LaunchedEffect(state.tagSuggestions, isTagFocused) {
        if (isTagFocused || state.tagSuggestions.isNotEmpty()) {
            delay(150) // ждём открытия клавиатуры
            tagBringIntoView.bringIntoView()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            state.baseItemId != null && state.isEdit -> "Редактировать товар"
                            state.baseItemId != null -> "Клонировать товар (FCC)"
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
                value = state.name,
                onValueChange = { onEvent(ItemFormEvent.NameChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                label = {
                    Text(
                        if (state.resolvedBaseId != null && !state.isEdit) "Наименование * (база #${state.resolvedBaseId})"
                        else "Наименование *"
                    )
                },
                trailingIcon = {
                    if (state.resolvedBaseId != null && !state.isEdit) {
                        IconButton(onClick = { onEvent(ItemFormEvent.ClearBaseItem) }) {
                            Icon(Icons.Default.Clear, contentDescription = "Отвязать от базового товара")
                        }
                    }
                }
            )

            if (!state.isEdit && state.nameSuggestions.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text(
                            text = "Похожие товары в базе:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        state.nameSuggestions.forEach { sug ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEvent(ItemFormEvent.SelectNameSuggestion(sug)) }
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
                value = state.mfgQuery,
                onValueChange = { onEvent(ItemFormEvent.MfgQueryChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = {
                    Text(
                        if (state.selectedMfg != null) "Производитель (выбран #${state.selectedMfg.id})"
                        else "Производитель"
                    )
                },
                trailingIcon = {
                    Row {
                        if (state.selectedMfg == null && state.mfgQuery.trim().isNotBlank()) {
                            IconButton(onClick = { onEvent(ItemFormEvent.ResolveOrCreateMfg) }) {
                                Icon(Icons.Default.Check, contentDescription = "Подтвердить производителя")
                            }
                        }
                        if (state.mfgQuery.isNotEmpty()) {
                            IconButton(onClick = { onEvent(ItemFormEvent.ClearMfg) }) {
                                Icon(Icons.Default.Clear, contentDescription = "Очистить")
                            }
                        }
                    }
                }
            )

            if (state.selectedMfg == null && state.mfgQuery.trim().isNotBlank()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        state.mfgSuggestions.forEach { m ->
                            Text(
                                text = m.name,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEvent(ItemFormEvent.SelectMfg(m)) }
                                    .padding(8.dp)
                            )
                        }
                        if (state.mfgSuggestions.none { it.name.equals(state.mfgQuery.trim(), ignoreCase = true) }) {
                            TextButton(onClick = { onEvent(ItemFormEvent.ResolveOrCreateMfg) }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Text(
                                    text = "Создать «${state.mfgQuery.trim()}»",
                                    modifier = Modifier.padding(start = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.sku,
                onValueChange = { onEvent(ItemFormEvent.SkuChanged(it)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Артикул (SKU)") }
            )

            ScanTextField(
                value = state.barcode,
                onValueChange = { onEvent(ItemFormEvent.BarcodeChanged(it)) },
                label = "Штрихкод",
                onScanClick = onOpenScanner
            )

            Text(text = "Теги",
                style = MaterialTheme.typography.titleSmall
            )
            if (state.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    state.tags.forEach { tag ->
                        InputChip(
                            selected = true,
                            onClick = { onEvent(ItemFormEvent.RemoveTag(tag)) },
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
                    value = state.tagInput,
                    onValueChange = { onEvent(ItemFormEvent.TagInputChanged(it)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isTagFocused = it.isFocused },
                    singleLine = true,
                    label = { Text("Добавить тег") },
                    placeholder = { Text("Например: хрупкое, крепеж") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onEvent(ItemFormEvent.AddTag(state.tagInput)) }),
                    trailingIcon = {
                        if (state.tagInput.trim().isNotBlank()) {
                            IconButton(onClick = { onEvent(ItemFormEvent.AddTag(state.tagInput)) }) {
                                Icon(Icons.Default.Add, contentDescription = "Добавить тег")
                            }
                        }
                    }
                )
                if (state.tagSuggestions.isNotEmpty()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        FlowRow(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            state.tagSuggestions.forEach { sug ->
                                AssistChip(
                                    onClick = { onEvent(ItemFormEvent.AddTag(sug)) },
                                    label = { Text("#$sug") },
                                    border = AssistChipDefaults.assistChipBorder(enabled = true)
                                )
                            }
                        }
                    }
                }
            }
            state.infoMessage?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.height(16.dp))
            AppButton(
                onClick = { onEvent(ItemFormEvent.Submit) },
                modifier = Modifier.fillMaxWidth(),
                enabled = state.name.isNotBlank() && !state.isSaving
            ) {
                Text(
                    when {
                        state.isSaving -> "Сохранение..."
                        state.isEdit -> "Сохранить"
                        else -> "К товару"
                    }
                )
            }
        }
    }
}
// 3. Превью (с тестовыми данными и подсказками)
@Preview(showBackground = true)
@Composable
private fun ItemFormPreview() {
    ItemFormContent(
        state = ItemFormUiState(
            name = "Саморез по дереву 4.2x75",
            mfgQuery = "KrepMaster",
            selectedMfg = ManufacturerDto(1, "KrepMaster"),
            sku = "SM-4275",
            barcode = "4601234567890",
            tags = listOf("крепеж", "стройка"),
            tagSuggestions = listOf("саморезы", "металл"),
            infoMessage = "Пример информационного сообщения"
        ),
        onEvent = {},
        onOpenScanner = {},
        onBack = {}
    )
}