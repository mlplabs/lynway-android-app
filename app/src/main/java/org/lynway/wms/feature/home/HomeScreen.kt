package org.lynway.wms.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.ui.components.AppButton
import org.lynway.wms.core.ui.components.ScanTextField
import org.lynway.wms.domain.home.EntityType
import org.lynway.wms.domain.home.FeedEntry
import org.lynway.wms.feature.details.container.CreateContainerDialog

// 1. Связка с ViewModel (вызов в NavHost остается без изменений)
@Composable
fun HomeScreen(
    container: AppContainer,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onLoggedOut: () -> Unit = {},
    onOpenEntity: (EntityType, Int) -> Unit,
    onCreateNewItemFromCode: (String) -> Unit,
    onQuickReceive: () -> Unit,
    onContainerCreated: (containerId: Int) -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.provideFactory(container))
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val currentEffect = viewModel.effect

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            onConsumeScannedCode()
            viewModel.onBarcodeScanned(scannedCode)
        }
    }

    LaunchedEffect(currentEffect) {
        val eff = currentEffect ?: return@LaunchedEffect
        viewModel.consumeEffect()
        when (eff) {
            is HomeEffect.ShowSnackbar -> snackbarHostState.showSnackbar(eff.message)
            is HomeEffect.OpenEntity -> onOpenEntity(eff.type, eff.id)
            is HomeEffect.CreateNewItemFromCode -> onCreateNewItemFromCode(eff.code)
            is HomeEffect.ContainerCreated -> onContainerCreated(eff.containerId)
            HomeEffect.OpenScanner -> onOpenScanner()
            HomeEffect.OpenAbout -> onOpenAbout()
            HomeEffect.LoggedOut -> onLoggedOut()
        }
    }

    HomeContent(
        state = viewModel.uiState,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
        onOpenSettings = onOpenSettings,
        onOpenEntity = onOpenEntity,
        onQuickReceive = onQuickReceive
    )
}

// 2. Чистый UI (Stateless)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeContent(
    state: HomeUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onEvent: (HomeEvent) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEntity: (EntityType, Int) -> Unit,
    onQuickReceive: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Lynway WMS: ${state.instanceName}",
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis)
                },
                actions = {
                    HomeOverflowMenu(
                        expanded = state.menuExpanded,
                        isLoggedIn = state.isLoggedIn,
                        userName = state.userName,
                        onToggle = { onEvent(HomeEvent.ToggleMenu) },
                        onDismiss = { onEvent(HomeEvent.DismissMenu) },
                        onOpenSettings = onOpenSettings,
                        onOpenAbout = { onEvent(HomeEvent.OpenAbout) },
                        onLogout = { onEvent(HomeEvent.Logout) }
                    )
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
                if (state.fabExpanded) {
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
                                    .clickable { onEvent(HomeEvent.OpenCreateContainerDialog) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        SmallFloatingActionButton(onClick = { onEvent(HomeEvent.OpenCreateContainerDialog) }) {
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
                                        onEvent(HomeEvent.CollapseFab)
                                        onQuickReceive()
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        SmallFloatingActionButton(onClick = {
                            onEvent(HomeEvent.CollapseFab)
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
                    SmallFloatingActionButton(onClick = { onEvent(HomeEvent.ToggleFab) }) {
                        Icon(
                            if (state.fabExpanded) Icons.Default.Close else Icons.Default.Add,
                            contentDescription = "Действия"
                        )
                    }
                    FloatingActionButton(onClick = { onEvent(HomeEvent.OpenScannerForSearch) }) {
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
        ) {
            ScanTextField(
                value = state.searchQuery,
                onValueChange = { onEvent(HomeEvent.SearchQueryChanged(it)) },
                label = "Поиск товара или скан ШК",
                placeholder = "Название, SKU, штрихкод или тег",
                onScanClick = { onEvent(HomeEvent.OpenScannerForSearch) },
                onSubmit = { onEvent(HomeEvent.SubmitSearch(it)) }
            )

            if (state.isSearching || state.isScanningApi) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (state.searchQuery.trim().length >= 2) {
                Text("Результаты поиска", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(state.searchResults, key = { it.id }) { item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEvent(HomeEvent.SelectSearchResult(item)) }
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

                                if (item.tags.isNotEmpty()) {val qNorm = state.searchQuery.trim().removePrefix("#").lowercase().replace('ё', 'е')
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
                if (state.feedEntries.isEmpty()) {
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
                        items(state.feedEntries, key = { it.id }) { entry ->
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
    if (state.showCreateContainerDialog) {
        CreateContainerDialog(
            name = state.newContainerName,
            isCreating = state.isCreatingContainer,
            onNameChange = { onEvent(HomeEvent.NewContainerNameChanged(it)) },
            onScanClick = { onEvent(HomeEvent.ScanForNewContainer) },
            onConfirm = { onEvent(HomeEvent.ConfirmCreateContainer) },
            onDismiss = { onEvent(HomeEvent.DismissCreateContainerDialog) }
        )
    }
}

@Composable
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


@Composable
private fun HomeOverflowMenu(
    expanded: Boolean,
    isLoggedIn: Boolean,
    userName: String,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onLogout: () -> Unit
) {
    Box {
        IconButton(onClick = onToggle) {
            Icon(Icons.Default.MoreVert, contentDescription = "Меню")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss
        ) {
            DropdownMenuItem(
                text = { Text("Настройки") },
                leadingIcon = {
                    Icon(Icons.Default.Settings, contentDescription = null)
                },
                onClick = {
                    onDismiss()
                    onOpenSettings()
                }
            )
            DropdownMenuItem(
                text = { Text("О приложении") },
                leadingIcon = {
                    Icon(Icons.Default.Info, contentDescription = null)
                },
                onClick = onOpenAbout
            )
            if (isLoggedIn) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = {
                        val suffix = if (userName.isNotBlank()) " ($userName)" else ""
                        Text("Выйти из аккаунта$suffix")
                    },
                    leadingIcon = {
                        Icon(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = onLogout
                )
            }
        }
    }
}



// 3. Превью с лентой недавних записей и раскрытым FAB-меню
@Preview(showBackground = true)
@Composable
private fun HomePreview() {
    HomeContent(
        state = HomeUiState(
            instanceName = "Склад №1",
            fabExpanded = true,
            feedEntries = listOf(
                FeedEntry("ITEM:1", EntityType.ITEM, 1, "Саморез 4.2x75", "SM-4275 • 4601234567890"),
                FeedEntry("CONTAINER:5", EntityType.CONTAINER, 5, "Паллета #5", "Зона приемки"),
                FeedEntry("CELL:12", EntityType.CELL, 12, "A-01-02", "Основной склад → Зона хранения")
            )
        ),
        onEvent = {},
        onOpenSettings = {},
        onOpenEntity = { _, _ -> },
        onQuickReceive = {}
    )
}