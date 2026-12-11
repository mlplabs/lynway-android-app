package org.lynway.wms.feature.details.container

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
import org.lynway.wms.core.network.ContainerDetailsDto
import org.lynway.wms.core.network.DispatchContainerRequestDto
import org.lynway.wms.core.network.LocationDto
import org.lynway.wms.core.network.MoveContainerRequestDto
import org.lynway.wms.core.network.PlaceContainerRequestDto
import org.lynway.wms.core.network.UnnestContainerRequestDto
import java.util.UUID

// 1. Снимок состояния экрана
data class ContainerUiState(
    val containerId: Int,
    val details: ContainerDetailsDto? = null,
    val pickingAction: String? = null,
    val isLoading: Boolean = false
)

// 2. Действия пользователя
sealed interface ContainerEvent {
    data class StartPicking(val action: String) : ContainerEvent
    data object DismissPicking : ContainerEvent
    data class ConfirmLocation(val targetLoc: LocationDto) : ContainerEvent
    data object DispatchContainer : ContainerEvent
}

// 3. ViewModel
class ContainerViewModel(
    private val containerId: Int,
    private val container: AppContainer
) : ViewModel() {

    var uiState by mutableStateOf(ContainerUiState(containerId = containerId))
        private set

    // Одноразовое сообщение для Snackbar
    var snackbarMessage by mutableStateOf<String?>(null)
        private set

    init {
        reload()
    }

    fun consumeSnackbar() {
        snackbarMessage = null
    }

    fun onEvent(event: ContainerEvent) {
        when (event) {
            is ContainerEvent.StartPicking -> {
                uiState = uiState.copy(pickingAction = event.action)
            }
            ContainerEvent.DismissPicking -> {
                uiState = uiState.copy(pickingAction = null)
            }
            is ContainerEvent.ConfirmLocation -> {
                val action = uiState.pickingAction ?: return
                uiState = uiState.copy(pickingAction = null)
                executeLocationAction(action, event.targetLoc)
            }
            ContainerEvent.DispatchContainer -> dispatchContainer()
        }
    }

    private fun reload() {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true)
            runCatching { container.api.getContainerById(containerId).data }
                .onSuccess { data ->
                    uiState = uiState.copy(details = data)
                }
                .onFailure { e ->
                    snackbarMessage = e.message ?: "Ошибка загрузки"
                }
            uiState = uiState.copy(isLoading = false)
        }
    }

    private fun dispatchContainer() {
        val loc = uiState.details?.location ?: return
        viewModelScope.launch {
            val from = LocationDto(loc.whsId, loc.zoneId, loc.cellId)
            runCatching {
                container.api.dispatchContainer(
                    UUID.randomUUID().toString(),
                    DispatchContainerRequestDto(
                        containerId = containerId,
                        from = from
                    )
                )
            }.onSuccess {
                snackbarMessage = "Тара списана в отгрузку"
                reload()
            }.onFailure { e ->
                snackbarMessage = e.message ?: "Ошибка списания"
            }
        }
    }

    private fun executeLocationAction(action: String, targetLoc: LocationDto) {
        val loc = uiState.details?.location
        viewModelScope.launch {
            runCatching {
                val key = UUID.randomUUID().toString()
                when (action) {
                    "place" -> container.api.placeContainer(
                        key,
                        PlaceContainerRequestDto(containerId, targetLoc)
                    )
                    "unnest" -> container.api.unnestContainer(
                        key,
                        UnnestContainerRequestDto(containerId, targetLoc)
                    )
                    else -> {
                        val from = LocationDto(loc!!.whsId, loc.zoneId, loc.cellId)
                        container.api.moveContainer(
                            key,
                            MoveContainerRequestDto(containerId, from, targetLoc)
                        )
                    }
                }
            }.onSuccess {
                snackbarMessage = "Выполнено"
                reload()
            }.onFailure { e ->
                snackbarMessage = e.message ?: "Ошибка операции"
            }
        }
    }

    companion object {
        fun provideFactory(
            containerId: Int,
            container: AppContainer
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ContainerViewModel(containerId = containerId, container = container)
            }
        }
    }
}
