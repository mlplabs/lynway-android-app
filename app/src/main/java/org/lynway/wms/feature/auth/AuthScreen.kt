package org.lynway.wms.feature.auth

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.SystemInfoDto
import org.lynway.wms.core.ui.components.AppButton
import org.lynway.wms.core.ui.components.ScanTextField

// 1. Связка с ViewModel (вызывается из NavHost без изменений)
@Composable
fun AuthScreen(
    container: AppContainer,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: (target: String) -> Unit,
    onOpenSettings: () -> Unit,
    onLoginSuccess: () -> Unit,
    viewModel: AuthViewModel = viewModel(factory = AuthViewModel.provideFactory(container))
) {
    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            viewModel.onBarcodeScanned(scannedCode)
            onConsumeScannedCode()
        }
    }

    LaunchedEffect(viewModel.isLoginSuccess) {
        if (viewModel.isLoginSuccess) {
            onLoginSuccess()
        }
    }

    AuthContent(
        state = viewModel.uiState,
        onEvent = viewModel::onEvent,
        onOpenScanner = onOpenScanner,
        onOpenSettings = onOpenSettings
    )
}

// 2. Чистый UI (Stateless)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthContent(
    state: AuthUiState,
    onEvent: (AuthEvent) -> Unit,
    onOpenScanner: (target: String) -> Unit,
    onOpenSettings: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.connection?.instanceName?.ifBlank { "Подключение" } ?: "Подключение") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Настройки")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.profiles.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.profiles.forEach { profile ->
                        FilterChip(
                            selected = profile.id == state.connection?.activeProfileId,
                            onClick = { onEvent(AuthEvent.SelectProfile(profile.id)) },
                            label = { Text(profile.instanceName.ifBlank { profile.serverUrl }) }
                        )
                    }
                }
            }

            AppButton(
                onClick = { onOpenScanner("connect") },
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                //Text("Сканировать QR настройки", modifier = Modifier.padding(start = 8.dp))
            }

            if (state.connection?.serverUrl.isNullOrBlank()) {
                Text(
                    text = "Отсканируйте QR-код подключения из админки или укажите URL сервера в настройках.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Сервер: ${state.connection.serverUrl}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (state.isLoading) {
                CircularProgressIndicator()
            }

            state.errorMessage?.let {
                Text(text = it, color = MaterialTheme.colorScheme.error)
            }

            state.systemInfo?.let { info ->
                Spacer(modifier = Modifier.height(8.dp))
                when (info.authMode) {
                    "none" -> {
                        AppButton(
                            onClick = { onEvent(AuthEvent.LoginAnonymous) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Войти без авторизации")
                        }
                    }

                    else -> {
                        ScanTextField(
                            value = state.loginInput,
                            onValueChange = { onEvent(AuthEvent.LoginChanged(it)) },
                            label = "Логин или бейдж",
                            onScanClick = { onOpenScanner("login") }
                        )

                        if (info.requirePassword) {
                            OutlinedTextField(
                                value = state.passwordInput,
                                onValueChange = { onEvent(AuthEvent.PasswordChanged(it)) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Пароль") },
                                visualTransformation = PasswordVisualTransformation()
                            )
                        }

                        AppButton(
                            onClick = { onEvent(AuthEvent.SubmitLogin) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = state.loginInput.isNotBlank() && (!info.requirePassword || state.passwordInput.isNotBlank())
                        ) {
                            Text("Войти")
                        }
                    }
                }
            }
        }
    }
}

// 3. Превью 1: Первый запуск (сервер еще не настроен)
@Preview(showBackground = true)
@Composable
private fun AuthInitialPreview() {
    AuthContent(
        state = AuthUiState(),
        onEvent = {},
        onOpenScanner = {},
        onOpenSettings = {}
    )
}

// 4. Превью 2: Сервер подключен, показана форма входа с логином и паролем
@Preview(showBackground = false)
@Composable
private fun AuthLoginFormPreview() {
    AuthContent(
        state = AuthUiState(
            systemInfo = SystemInfoDto(
                instanceName = "Склад №1",
                authMode = "password",
                requirePassword = true,
                audience = ""
            ),
            loginInput = "operator_01",
            passwordInput = "123456"
        ),
        onEvent = {},
        onOpenScanner = {},
        onOpenSettings = {}
    )
}

// 4. Превью 2: Сервер подключен, показана форма входа с логином и паролем
@Preview(showBackground = false)
@Composable
private fun AuthLoginOnlyFormPreview() {
    AuthContent(
        state = AuthUiState(
            systemInfo = SystemInfoDto(
                instanceName = "Склад №1",
                authMode = "password",
                requirePassword = false,
                audience = ""
            ),
            loginInput = "operator_01",
            passwordInput = "123456"
        ),
        onEvent = {},
        onOpenScanner = {},
        onOpenSettings = {}
    )
}
