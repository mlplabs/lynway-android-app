package org.lynway.wms.feature.auth

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.launch
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.LoginRequestDto
import org.lynway.wms.core.network.SystemInfoDto
import org.lynway.wms.core.storage.ConnectionConfig
import org.lynway.wms.core.storage.ServerProfile
import androidx.core.net.toUri
import org.lynway.wms.core.FeatureFlags

// 1. Снимок состояния экрана
data class AuthUiState(
    val profiles: List<ServerProfile> = emptyList(),
    val connection: ConnectionConfig? = null,
    val systemInfo: SystemInfoDto? = null,
    val loginInput: String = "",
    val passwordInput: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

// 2. Все действия пользователя на экране
sealed interface AuthEvent {
    data class SelectProfile(val profileId: String) : AuthEvent
    data class LoginChanged(val value: String) : AuthEvent
    data class PasswordChanged(val value: String) : AuthEvent
    data object LoginAnonymous : AuthEvent
    data object SubmitLogin : AuthEvent
}

// 3. ViewModel
class AuthViewModel(
    private val container: AppContainer
) : ViewModel() {

    var uiState by mutableStateOf(AuthUiState())
        private set

    // Одноразовый флаг успешного входа для навигации
    var isLoginSuccess by mutableStateOf(false)
        private set

    init {
        // Подписываемся на список профилей
        viewModelScope.launch {
            container.preferences.profilesFlow.collect { list ->
                uiState = uiState.copy(profiles = list)
            }
        }

        // Подписываемся на текущее подключение и при смене URL грузим инфо о сервере
        viewModelScope.launch {
            container.preferences.connectionFlow
                .distinctUntilChangedBy { it.activeProfileId to it.serverUrl }
                .collect { conn ->
                    uiState = uiState.copy(connection = conn)
                    if (conn.serverUrl.isNotBlank()) {
                        loadServerInfo()
                    } else {
                        uiState = uiState.copy(systemInfo = null)
                    }
                }
        }
    }

    fun onEvent(event: AuthEvent) {
        when (event) {
            is AuthEvent.SelectProfile -> {
                viewModelScope.launch {
                    container.preferences.selectProfile(event.profileId)
                }
            }
            is AuthEvent.LoginChanged -> {
                uiState = uiState.copy(loginInput = event.value)
            }
            is AuthEvent.PasswordChanged -> {
                uiState = uiState.copy(passwordInput = event.value)
            }
            AuthEvent.LoginAnonymous -> {
                viewModelScope.launch {
                    container.preferences.saveSession("anonymous", "Оператор")
                    isLoginSuccess = true
                }
            }
            AuthEvent.SubmitLogin -> submitLogin()
        }
    }

    fun onBarcodeScanned(scannedCode: String) {
        if (scannedCode.isBlank()) return

        if (scannedCode.startsWith("wms://connect")) {
            val uri = scannedCode.toUri()
            val url = uri.getQueryParameter("url").orEmpty()
            val name = uri.getQueryParameter("name").orEmpty()
            val aud = uri.getQueryParameter("aud").orEmpty()
            if (url.isNotBlank()) {
                viewModelScope.launch {
                    if (!container.preferences.saveServerConfig(url, name, aud)) {
                        uiState = uiState.copy(
                            errorMessage = "Достигнут лимит профилей (${FeatureFlags.COUNT_PROFILES_LIMIT})"
                        )
                    } else {
                        loadServerInfo()
                    }
                }
            }
        } else {
            uiState = uiState.copy(loginInput = scannedCode)
        }
    }

    private suspend fun loadServerInfo() {
        uiState = uiState.copy(isLoading = true, errorMessage = null)
        runCatching { container.api.getSystemInfo().data }
            .onSuccess { info ->
                uiState = uiState.copy(systemInfo = info)
                if (info.instanceName.isNotBlank()) {
                    val currentUrl = container.preferences.getConnectionSync().serverUrl
                    container.preferences.updateActiveProfileInfo(info.instanceName, info.audience)
                }
            }
            .onFailure { e ->
                uiState = uiState.copy(
                    systemInfo = null,
                    errorMessage = e.message ?: "Ошибка подключения к серверу"
                )
            }
        uiState = uiState.copy(isLoading = false)
    }

    private fun submitLogin() {
        val info = uiState.systemInfo ?: return
        viewModelScope.launch {
            uiState = uiState.copy(isLoading = true, errorMessage = null)
            runCatching {
                container.api.login(
                    LoginRequestDto(
                        login = uiState.loginInput.trim(),
                        password = uiState.passwordInput.takeIf { info.requirePassword }
                    )
                ).data
            }.onSuccess { resp ->
                container.preferences.saveSession(
                    resp.token,
                    resp.userName.ifBlank { uiState.loginInput.trim() }
                )
                isLoginSuccess = true
            }.onFailure { e ->
                uiState = uiState.copy(errorMessage = e.message ?: "Ошибка входа")
            }
            uiState = uiState.copy(isLoading = false)
        }
    }

    companion object {
        fun provideFactory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AuthViewModel(container = container)
            }
        }
    }
}
