package org.lynway.wms.feature.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

@OptIn(ExperimentalMaterial3Api::class)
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

    LaunchedEffect(baseItemId) {
        if (baseItemId != null && baseItemId > 0) {
            runCatching { container.api.getItemDetails(baseItemId).data }
                .onSuccess { orig ->
                    name = orig.name
                    sku = orig.sku.orEmpty()
                    barcode = orig.barcode.orEmpty()
                    if (orig.manufacturerId != null && !orig.manufacturerName.isNullOrBlank()) {
                        selectedMfg = ManufacturerDto(orig.manufacturerId, orig.manufacturerName)
                        mfgQuery = orig.manufacturerName
                    }
                }
        }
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

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            barcode = scannedCode
            onConsumeScannedCode()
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
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Наименование *") }
            )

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
                                        barcode = barcode.trim().ifBlank { null }
                                    )
                                ).data.id
                            } else {
                                // Создание нового или клонирование товара (POST resolve)
                                container.api.resolveItem(
                                    ResolveItemRequestDto(
                                        baseId = baseItemId,
                                        name = name.trim(),
                                        manufacturerId = finalMfgId,
                                        sku = sku.trim().ifBlank { null },
                                        barcode = barcode.trim().ifBlank { null }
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
                Text(if (isSaving) "Сохранение..." else "Сохранить")
            }

        }
    }
}