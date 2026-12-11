package org.lynway.wms.feature.details.item.details

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.DispatchItemRequestDto
import org.lynway.wms.core.network.ItemDetailsDto
import org.lynway.wms.core.network.ItemImageDto
import org.lynway.wms.core.network.ItemStockLocationDto
import org.lynway.wms.core.network.LocationDto
import org.lynway.wms.core.network.MoveItemRequestDto
import org.lynway.wms.core.network.ReceiveItemRequestDto
import org.lynway.wms.core.ui.ImageUtils
import java.util.UUID

// 1. Снимок состояния экрана
data class ItemDetailsUiState(
    val itemId: Int,
    val item: ItemDetailsDto? = null,
    val isLoading: Boolean = false,
    val isUploadingImage: Boolean = false,
    val previewImage: ItemImageDto? = null,
    val isReceiving: Boolean = false,
    val activeBalanceForMove: ItemStockLocationDto? = null,
    val activeBalanceForDispatch: ItemStockLocationDto? = null
)

// 2. События от UI
sealed interface ItemDetailsEvent {
    data class OpenImagePreview(val image: ItemImageDto) : ItemDetailsEvent
    data object CloseImagePreview : ItemDetailsEvent
    data class DeleteImage(val imageId: Int) : ItemDetailsEvent

    data object StartReceiving : ItemDetailsEvent
    data object DismissReceiving : ItemDetailsEvent
    data class ConfirmReceive(val targetLoc: LocationDto, val quantity: Int) : ItemDetailsEvent

    data class StartMove(val balance: ItemStockLocationDto) : ItemDetailsEvent
    data object DismissMove : ItemDetailsEvent
    data class ConfirmMove(val targetLoc: LocationDto, val quantity: Int) : ItemDetailsEvent

    data class StartDispatch(val balance: ItemStockLocationDto) : ItemDetailsEvent
    data object DismissDispatch : ItemDetailsEvent
    data class ConfirmDispatch(val quantity: Int) : ItemDetailsEvent
}

// 3. ViewModel
class ItemDetailsViewModel(
    private val itemId: Int,
    private val container: AppContainer
) : ViewModel() {

    var uiState by mutableStateOf(ItemDetailsUiState(itemId = itemId))
        private set

    var snackbarMessage by mutableStateOf<String?>(null)
        private set

    init {
        reload()
    }

    fun consumeSnackbar() {
        snackbarMessage = null
    }

    fun onEvent(event: ItemDetailsEvent) {
        when (event) {
            is ItemDetailsEvent.OpenImagePreview -> {
                uiState = uiState.copy(previewImage = event.image)
            }
            ItemDetailsEvent.CloseImagePreview -> {
                uiState = uiState.copy(previewImage = null)
            }
            is ItemDetailsEvent.DeleteImage -> {
                uiState = uiState.copy(previewImage = null)
                deleteImage(event.imageId)
            }
            ItemDetailsEvent.StartReceiving -> {
                uiState = uiState.copy(isReceiving = true)
            }
            ItemDetailsEvent.DismissReceiving -> {
                uiState = uiState.copy(isReceiving = false)
            }
            is ItemDetailsEvent.ConfirmReceive -> {
                uiState = uiState.copy(isReceiving = false)
                receiveItem(event.targetLoc, event.quantity)
            }
            is ItemDetailsEvent.StartMove -> {
                uiState = uiState.copy(activeBalanceForMove = event.balance)
            }
            ItemDetailsEvent.DismissMove -> {
                uiState = uiState.copy(activeBalanceForMove = null)
            }
            is ItemDetailsEvent.ConfirmMove -> {
                val fromBal = uiState.activeBalanceForMove ?: return
                uiState = uiState.copy(activeBalanceForMove = null)
                moveItem(fromBal, event.targetLoc, event.quantity)
            }
            is ItemDetailsEvent.StartDispatch -> {
                uiState = uiState.copy(activeBalanceForDispatch = event.balance)
            }
            ItemDetailsEvent.DismissDispatch -> {
                uiState = uiState.copy(activeBalanceForDispatch = null)
            }
            is ItemDetailsEvent.ConfirmDispatch -> {
                val fromBal = uiState.activeBalanceForDispatch ?: return
                uiState = uiState.copy(activeBalanceForDispatch = null)
                dispatchItem(fromBal, event.quantity)
            }
        }
    }

    fun processAndUploadImage(context: Context, uri: Uri, errorMsg: String) {
        viewModelScope.launch {
            uiState = uiState.copy(isUploadingImage = true)
            val part = withContext(Dispatchers.IO) {
                ImageUtils.uriToCompressedMultipart(context, uri)
            }
            if (part == null) {
                uiState = uiState.copy(isUploadingImage = false)
                snackbarMessage = errorMsg
                return@launch
            }

            runCatching { container.api.uploadItemImage(itemId, part).data }
                .onSuccess {
                    snackbarMessage = "Фото загружено"
                    reload()
                }
                .onFailure { e ->
                    snackbarMessage = "Ошибка загрузки фото: ${e.message}"
                }
            uiState = uiState.copy(isUploadingImage = false)
        }
    }

    private fun reload() {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true)
            runCatching { container.api.getItemDetails(itemId).data }
                .onSuccess { data ->
                    uiState = uiState.copy(item = data)
                }
                .onFailure { e ->
                    snackbarMessage = e.message ?: "Ошибка загрузки"
                }
            uiState = uiState.copy(isLoading = false)
        }
    }

    private fun deleteImage(imageId: Int) {
        viewModelScope.launch {
            runCatching { container.api.deleteItemImage(itemId, imageId) }
                .onSuccess {
                    snackbarMessage = "Фото удалено"
                    reload()
                }
                .onFailure { e ->
                    snackbarMessage = "Ошибка удаления: ${e.message}"
                }
        }
    }

    private suspend fun resolveWhsId(bal: ItemStockLocationDto): Int {
        if (bal.whsId > 0) return bal.whsId
        return runCatching { container.api.listWarehouses().data.firstOrNull()?.id ?: 1 }
            .getOrDefault(1)
    }

    private fun receiveItem(targetLoc: LocationDto, qty: Int) {
        viewModelScope.launch {
            runCatching {
                container.api.receiveItem(
                    UUID.randomUUID().toString(),
                    ReceiveItemRequestDto(itemId = itemId, quantity = qty, to = targetLoc)
                )
            }.onSuccess {
                snackbarMessage = "Принято: $qty шт."
                reload()
            }.onFailure { e ->
                snackbarMessage = e.message ?: "Ошибка приемки"
            }
        }
    }

    private fun moveItem(fromBal: ItemStockLocationDto, targetLoc: LocationDto, qty: Int) {
        viewModelScope.launch {
            val whsId = resolveWhsId(fromBal)
            val from = LocationDto(whsId, fromBal.zoneId, fromBal.cellId, fromBal.containerId)
            runCatching {
                container.api.moveItem(
                    UUID.randomUUID().toString(),
                    MoveItemRequestDto(itemId = itemId, quantity = qty, from = from, to = targetLoc)
                )
            }.onSuccess {
                snackbarMessage = "Перемещено: $qty шт."
                reload()
            }.onFailure { e ->
                snackbarMessage = e.message ?: "Ошибка перемещения"
            }
        }
    }

    private fun dispatchItem(fromBal: ItemStockLocationDto, qty: Int) {
        viewModelScope.launch {
            val whsId = resolveWhsId(fromBal)
            val from = LocationDto(whsId, fromBal.zoneId, fromBal.cellId, fromBal.containerId)
            runCatching {
                container.api.dispatchItem(
                    UUID.randomUUID().toString(),
                    DispatchItemRequestDto(itemId, qty, from)
                )
            }.onSuccess {
                snackbarMessage = "Списано в отгрузку: $qty шт."
                reload()
            }.onFailure { e ->
                snackbarMessage = e.message ?: "Ошибка списания"
            }
        }
    }

    companion object {
        fun provideFactory(
            itemId: Int,
            container: AppContainer
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ItemDetailsViewModel(itemId = itemId, container = container)
            }
        }
    }
}
