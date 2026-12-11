package org.lynway.wms.feature.home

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
import org.lynway.wms.core.network.CreateContainerRequestDto
import org.lynway.wms.core.network.ItemSuggestDto
import org.lynway.wms.domain.home.EntityType
import org.lynway.wms.domain.home.FeedEntry
import retrofit2.HttpException

// 1. Снимок состояния главного экрана
data class HomeUiState(
    val instanceName: String = "",
    val userName: String = "",
    val isLoggedIn: Boolean = false,
    val menuExpanded: Boolean = false,
    val feedEntries: List<FeedEntry> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<ItemSuggestDto> = emptyList(),
    val isSearching: Boolean = false,
    val isScanningApi: Boolean = false,
    val fabExpanded: Boolean = false,
    val showCreateContainerDialog: Boolean = false,
    val newContainerName: String = "",
    val isCreatingContainer: Boolean = false
)

// 2. Действия пользователя
sealed interface HomeEvent {
    data class SearchQueryChanged(val value: String) : HomeEvent
    data class SubmitSearch(val query: String) : HomeEvent
    data class SelectSearchResult(val item: ItemSuggestDto) : HomeEvent
    data object ToggleFab : HomeEvent
    data object CollapseFab : HomeEvent
    data object OpenScannerForSearch : HomeEvent
    data object OpenCreateContainerDialog : HomeEvent
    data object DismissCreateContainerDialog : HomeEvent
    data class NewContainerNameChanged(val value: String) : HomeEvent
    data object ScanForNewContainer : HomeEvent
    data object ConfirmCreateContainer : HomeEvent

    data object ToggleMenu : HomeEvent
    data object DismissMenu : HomeEvent
    data object OpenAbout : HomeEvent
    data object Logout : HomeEvent
}

// 3. Одноразовые события навигации и уведомлений
sealed interface HomeEffect {
    data class ShowSnackbar(val message: String) : HomeEffect
    data class OpenEntity(val type: EntityType, val id: Int) : HomeEffect
    data class CreateNewItemFromCode(val code: String) : HomeEffect
    data class ContainerCreated(val containerId: Int) : HomeEffect
    data object OpenScanner : HomeEffect
    data object OpenAbout : HomeEffect
    data object LoggedOut : HomeEffect
}

// 4. ViewModel
class HomeViewModel(
    private val container: AppContainer
) : ViewModel() {

    var uiState by mutableStateOf(HomeUiState())
        private set

    var effect by mutableStateOf<HomeEffect?>(null)
        private set

    private var searchJob: Job? = null
    private var scanningForNewContainer = false

    init {
        viewModelScope.launch {
            container.preferences.connectionFlow.collect { conn ->
                uiState = uiState.copy(
                    instanceName = conn.instanceName,
                    userName = conn.userName,
                    isLoggedIn = !conn.token.isNullOrBlank()
                )
            }
        }

        viewModelScope.launch {
            container.preferences.connectionFlow.collect { conn ->
                uiState = uiState.copy(instanceName = conn.instanceName)
            }
        }
        viewModelScope.launch {
            container.homeFeed.feedFlow.collect { entries ->
                uiState = uiState.copy(feedEntries = entries)
            }
        }
    }

    fun consumeEffect() {
        effect = null
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            is HomeEvent.SearchQueryChanged -> onSearchQueryChanged(event.value)
            is HomeEvent.SubmitSearch -> {
                if (event.query.isNotBlank()) {
                    viewModelScope.launch { handleCodeScan(event.query) }
                }
            }
            is HomeEvent.SelectSearchResult -> {
                val item = event.item
                viewModelScope.launch {
                    container.homeFeed.recordEntry(
                        FeedEntry(
                            "ITEM:${item.id}",
                            EntityType.ITEM,
                            item.id,
                            item.name,
                            listOfNotNull(item.sku, item.barcode).joinToString(" • ")
                        )
                    )
                    effect = HomeEffect.OpenEntity(EntityType.ITEM, item.id)
                }
            }
            HomeEvent.ToggleFab -> {
                uiState = uiState.copy(fabExpanded = !uiState.fabExpanded)
            }
            HomeEvent.CollapseFab -> {
                uiState = uiState.copy(fabExpanded = false)
            }
            HomeEvent.OpenScannerForSearch -> {
                scanningForNewContainer = false
                effect = HomeEffect.OpenScanner
            }
            HomeEvent.OpenCreateContainerDialog -> {
                uiState = uiState.copy(
                    fabExpanded = false,
                    newContainerName = "",
                    showCreateContainerDialog = true
                )
            }
            HomeEvent.DismissCreateContainerDialog -> {
                if (!uiState.isCreatingContainer) {
                    uiState = uiState.copy(showCreateContainerDialog = false)
                }
            }
            is HomeEvent.NewContainerNameChanged -> {
                uiState = uiState.copy(newContainerName = event.value)
            }
            HomeEvent.ScanForNewContainer -> {
                uiState = uiState.copy(showCreateContainerDialog = false)
                scanningForNewContainer = true
                effect = HomeEffect.OpenScanner
            }
            HomeEvent.ConfirmCreateContainer -> createContainer()
            HomeEvent.ToggleMenu -> {
                uiState = uiState.copy(menuExpanded = !uiState.menuExpanded)
            }
            HomeEvent.DismissMenu -> {
                uiState = uiState.copy(menuExpanded = false)
            }
            HomeEvent.OpenAbout -> {
                uiState = uiState.copy(menuExpanded = false)
                effect = HomeEffect.OpenAbout
            }
            HomeEvent.Logout -> {
                uiState = uiState.copy(menuExpanded = false)
                viewModelScope.launch {
                    container.preferences.clearSession()
                    effect = HomeEffect.LoggedOut
                }
            }
        }
    }

    fun onBarcodeScanned(code: String) {
        if (code.isBlank()) return

        if (scanningForNewContainer) {
            scanningForNewContainer = false
            uiState = uiState.copy(
                newContainerName = code,
                showCreateContainerDialog = true
            )
        } else {
            viewModelScope.launch {
                handleCodeScan(code)
            }
        }
    }

    private fun onSearchQueryChanged(value: String) {
        uiState = uiState.copy(searchQuery = value)
        searchJob?.cancel()

        val q = value.trim()
        if (q.length < 2) {
            uiState = uiState.copy(searchResults = emptyList(), isSearching = false)
            return
        }

        searchJob = viewModelScope.launch {
            delay(300)
            uiState = uiState.copy(isSearching = true)
            runCatching { container.api.suggestItems(q).data }
                .onSuccess { uiState = uiState.copy(searchResults = it) }
                .onFailure { effect = HomeEffect.ShowSnackbar("Ошибка поиска: ${it.message}") }
            uiState = uiState.copy(isSearching = false)
        }
    }

    private suspend fun handleCodeScan(code: String) {
        uiState = uiState.copy(isScanningApi = true)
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
                            effect = HomeEffect.OpenEntity(EntityType.ITEM, found.id)
                        } else {
                            effect = HomeEffect.CreateNewItemFromCode(code)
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
                            effect = HomeEffect.OpenEntity(EntityType.CONTAINER, cnt.id)
                        } else {
                            effect = HomeEffect.CreateNewItemFromCode(code)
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
                            effect = HomeEffect.OpenEntity(EntityType.CELL, cell.id)
                        } else {
                            effect = HomeEffect.CreateNewItemFromCode(code)
                        }
                    }
                    else -> effect = HomeEffect.CreateNewItemFromCode(code)
                }
            }
            .onFailure { e ->
                if (e is HttpException && e.code() == 404) {
                    effect = HomeEffect.CreateNewItemFromCode(code)
                } else {
                    effect = HomeEffect.ShowSnackbar("Ошибка сканирования: ${e.message}")
                }
            }
        uiState = uiState.copy(isScanningApi = false)
    }

    private fun createContainer() {
        viewModelScope.launch {
            uiState = uiState.copy(isCreatingContainer = true)
            runCatching {
                container.api.createContainer(
                    CreateContainerRequestDto(name = uiState.newContainerName.trim())
                ).data
            }.onSuccess { created ->
                uiState = uiState.copy(
                    isCreatingContainer = false,
                    showCreateContainerDialog = false
                )
                container.homeFeed.recordEntry(
                    FeedEntry(
                        "CONTAINER:${created.id}",
                        EntityType.CONTAINER,
                        created.id,
                        created.name.ifBlank { "Тара #${created.id}" },
                        created.qrCode
                    )
                )
                effect = HomeEffect.ContainerCreated(created.id)
            }.onFailure { e ->
                uiState = uiState.copy(
                    isCreatingContainer = false,
                    showCreateContainerDialog = false
                )
                effect = HomeEffect.ShowSnackbar(
                    "Не удалось создать контейнер: ${e.message ?: "ошибка сервера"}"
                )
            }
        }
    }
    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HomeViewModel(container = container)
            }
        }
    }
}