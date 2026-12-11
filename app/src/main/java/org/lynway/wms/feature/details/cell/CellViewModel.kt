package org.lynway.wms.feature.details.cell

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
import org.lynway.wms.core.network.CellDetailsDto

data class CellUiState(
    val cellId: Int,
    val cell: CellDetailsDto? = null,
    val isLoading: Boolean = false
)

class CellViewModel(
    private val cellId: Int,
    private val container: AppContainer
) : ViewModel() {

    var uiState by mutableStateOf(CellUiState(cellId = cellId))
        private set

    init {
        loadCell()
    }

    private fun loadCell() {
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true)
            runCatching { container.api.getCellById(cellId).data }
                .onSuccess { data ->
                    uiState = uiState.copy(cell = data)
                }
            uiState = uiState.copy(isLoading = false)
        }
    }

    companion object {
        fun provideFactory(
            cellId: Int,
            container: AppContainer
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                CellViewModel(cellId = cellId, container = container)
            }
        }
    }
}
