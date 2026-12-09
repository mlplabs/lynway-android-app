package org.lynway.wms.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.CreateContainerRequestDto
import org.lynway.wms.core.network.ItemSuggestDto
import org.lynway.wms.core.ui.components.AppButton
import org.lynway.wms.core.ui.components.ScanTextField
import org.lynway.wms.domain.home.EntityType
import org.lynway.wms.domain.home.FeedEntry
import retrofit2.HttpException
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.graphics.Color

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEntity: (EntityType, Int) -> Unit,
    onCreateNewItemFromCode: (String) -> Unit,
    onQuickReceive: () -> Unit,
    onContainerCreated: (containerId: Int) -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val connection by container.preferences.connectionFlow.collectAsState(initial = null)
    val feedEntries by container.homeFeed.feedFlow.collectAsState(initial = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<ItemSuggestDto>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var isScanningApi by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }

    var showCreateContainerDialog by remember { mutableStateOf(false) }
    var scanningForNewContainer by remember { mutableStateOf(false) }
    var newContainerName by remember { mutableStateOf("") }
    var isCreatingContainer by remember { mutableStateOf(false) }

    LaunchedEffect(searchQuery) {
        val q = searchQuery.trim()
        if (q.length < 2) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        isSearching = true
        runCatching { container.api.suggestItems(q).data }
            .onSuccess { searchResults = it }
            .onFailure { snackbarHostState.showSnackbar("Ошибка поиска: ${it.message}") }
        isSearching = false
    }

    suspend fun handleCodeScan(code: String) {
        isScanningApi = true
        runCatching { container.api.scanCode(code).data }
            .onSuccess { res ->
                when (res.type.uppercase()) {
                    "ITEM" -> {
                        val found = res.item ?: res.items.firstOrNull()
                        if (found != null) {
                            container.homeFeed.recordEntry(
                                FeedEntry(
                                    "ITEM:${found.id}",
                                    EntityType.ITEM,
                                    found.id,
                                    found.name,
                                    listOfNotNull(found.sku, found.barcode).joinToString(" • ")
                                )
                            )
                            onOpenEntity(EntityType.ITEM, found.id)
                        } else {
                            onCreateNewItemFromCode(code)
                        }
                    }
                    "CONTAINER" -> {
                        val cnt = res.container
                        if (cnt != null) {
                            container.homeFeed.recordEntry(
                                FeedEntry(
                                    "CONTAINER:${cnt.id}",
                                    EntityType.CONTAINER,
                                    cnt.id,
                                    cnt.name.ifBlank { "Тара #${cnt.id}" },
                                    cnt.location?.zoneName.orEmpty()
                                )
                            )
                            onOpenEntity(EntityType.CONTAINER, cnt.id)
                        } else {
                            onCreateNewItemFromCode(code)
                        }
                    }
                    "CELL" -> {
                        val cell = res.cell
                        if (cell != null) {
                            container.homeFeed.recordEntry(
                                FeedEntry(
                                    "CELL:${cell.id}",
                                    EntityType.CELL,
                                    cell.id,
                                    cell.name.ifBlank { "Ячейка #${cell.id}" },
                                    "${cell.whsName} → ${cell.zoneName}".trim(' ', '→')
                                )
                            )
                            onOpenEntity(EntityType.CELL, cell.id)
                        } else {
                            onCreateNewItemFromCode(code)
                        }
                    }
                    else -> onCreateNewItemFromCode(code)
                }
            }
            .onFailure { e ->
                if (e is HttpException && e.code() == 404) {
                    onCreateNewItemFromCode(code)
                } else {
                    snackbarHostState.showSnackbar("Ошибка сканирования: ${e.message}")
                }
            }
        isScanningApi = false
    }

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            val code = scannedCode
            onConsumeScannedCode()
            if (scanningForNewContainer) {
                scanningForNewContainer = false
                newContainerName = code
                showCreateContainerDialog = true
            } else {
                scope.launch {
                    handleCodeScan(code)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(connection?.instanceName?.ifBlank { "Lynway WMS" } ?: "Lynway WMS")
                },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Настройки")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            Column(
                modifier = Modifier.navigationBarsPadding(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (fabExpanded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = "Новый контейнер",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier
                                    .clickable {
                                        fabExpanded = false
                                        newContainerName = ""
                                        showCreateContainerDialog = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        SmallFloatingActionButton(onClick = {
                            fabExpanded = false
                            newContainerName = ""
                            showCreateContainerDialog = true
                        }) {
                            Icon(Icons.Default.Inventory2, contentDescription = null)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = "Приемка товара",
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier
                                    .clickable {
                                        fabExpanded = false
                                        onQuickReceive()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        SmallFloatingActionButton(onClick = {
                            fabExpanded = false
                            onQuickReceive()
                        }) {
                            Icon(Icons.Default.MoveToInbox, contentDescription = null)
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SmallFloatingActionButton(onClick = { fabExpanded = !fabExpanded }) {
                        Icon(
                            if (fabExpanded) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = "Действия"
                        )
                     }
                    FloatingActionButton(onClick = {
                        scanningForNewContainer = false
                        onOpenScanner()
                    }) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Сканировать")
                    }
                }
            }
        }

    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {ScanTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = "Поиск товара или скан ШК",
            placeholder = "Название, SKU, штрихкод или тег",
            onScanClick = {
                scanningForNewContainer = false
                onOpenScanner()
            },
            onSubmit = { submitted ->
                if (submitted.isNotBlank()) {
                    scope.launch { handleCodeScan(submitted) }
                }
            }
        )
            if (isSearching || isScanningApi) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            if (searchQuery.trim().length >= 2) {
                Text("Результаты поиска", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(searchResults, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        container.homeFeed.recordEntry(
                                            FeedEntry(
                                                "ITEM:${item.id}",
                                                EntityType.ITEM,
                                                item.id,
                                                item.name,
                                                listOfNotNull(item.sku, item.barcode).joinToString(" • ")
                                            )
                                        )
                                        onOpenEntity(EntityType.ITEM, item.id)
                                    }
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(item.name, style = MaterialTheme.typography.titleMedium)

                                val sub = listOfNotNull(item.manufacturerName, item.sku, item.barcode)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                if (sub.isNotBlank()) {
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (item.tags.isNotEmpty()) {
                                    val qNorm = searchQuery.trim().removePrefix("#").lowercase().replace('ё', 'е')
                                    val orderedTags = if (qNorm.isNotEmpty()) {
                                        item.tags.sortedByDescending { tag ->
                                            tag.lowercase().replace('ё', 'е').contains(qNorm)
                                        }
                                    } else {
                                        item.tags
                                    }
                                    Text(
                                        text = orderedTags.joinToString("  ") { "#$it" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text("Недавние", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                if (feedEntries.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Отсканируйте товар, тару или ячейку",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 88.dp)
                    ) {
                        items(feedEntries, key = { it.id }) { entry ->
                            FeedEntryCard(
                                entry = entry,
                                onClick = { onOpenEntity(entry.entityType, entry.entityId) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateContainerDialog) {
        AlertDialog(
            onDismissRequest = { if (!isCreatingContainer) showCreateContainerDialog = false },
            title = { Text("Новый контейнер") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Укажите название или отсканируйте этикетку (можно оставить пустым для автоимени).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    ScanTextField(
                        value = newContainerName,
                        onValueChange = { newContainerName = it },
                        label = "Название / ШК тары",
                        onScanClick = {
                            showCreateContainerDialog = false
                            scanningForNewContainer = true
                            onOpenScanner()
                        }
                    )
                }
            },
            confirmButton = {
                AppButton(
                    enabled = !isCreatingContainer,
                    onClick = {
                        scope.launch {
                            isCreatingContainer = true
                            runCatching {
                                container.api.createContainer(
                                    CreateContainerRequestDto(name = newContainerName.trim())
                                ).data
                            }.onSuccess { created ->
                                isCreatingContainer = false
                                showCreateContainerDialog = false
                                container.homeFeed.recordEntry(
                                    FeedEntry(
                                        "CONTAINER:${created.id}",
                                        EntityType.CONTAINER,
                                        created.id,
                                        created.name.ifBlank { "Тара #${created.id}" },
                                        created.qrCode
                                    )
                                )
                                snackbarHostState.showSnackbar(
                                    "Создан контейнер: ${created.name.ifBlank { "#${created.id}" }}"
                                )
                                onContainerCreated(created.id)
                            }.onFailure { e ->
                                isCreatingContainer = false
                                showCreateContainerDialog = false
                                snackbarHostState.showSnackbar(
                                    "Не удалось создать контейнер: ${e.message ?: "ошибка сервера"}"
                                )
                            }
                        }
                    }
                ) {
                    Text(if (isCreatingContainer) "Создание..." else "Создать")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isCreatingContainer,
                    onClick = { showCreateContainerDialog = false }
                ) {
                    Text("Отмена")
                }
            }
        )
    }
}@Composable
private fun FeedEntryCard(entry: FeedEntry, onClick: () -> Unit) {
    val icon = when (entry.entityType) {
        EntityType.ITEM -> Icons.Default.Widgets
        EntityType.CONTAINER -> Icons.Default.Inventory2
        EntityType.CELL -> Icons.Default.GridView
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                if (entry.subtitle.isNotBlank()) {
                    Text(
                        text = entry.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}