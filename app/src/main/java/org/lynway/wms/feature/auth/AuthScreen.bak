package org.lynway.wms.feature.auth

import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.LoginRequestDto
import org.lynway.wms.core.network.SystemInfoDto
import org.lynway.wms.core.ui.components.AppButton
import org.lynway.wms.core.ui.components.ScanTextField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    container: AppContainer,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: (target: String) -> Unit,
    onOpenSettings: () -> Unit,
    onLoginSuccess: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val profiles by container.preferences.profilesFlow.collectAsState(initial = emptyList())
    val connection by container.preferences.connectionFlow.collectAsState(initial = null)

    var systemInfo by remember { mutableStateOf<SystemInfoDto?>(null) }
    var loginInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    suspend fun loadServerInfo() {
        isLoading = true
        errorMessage = null
        runCatching { container.api.getSystemInfo().data }
            .onSuccess { info ->
                systemInfo = info
                if (info.instanceName.isNotBlank()) {
                    val currentUrl = container.preferences.getConnectionSync().serverUrl
                    container.preferences.saveServerConfig(currentUrl, info.instanceName, info.audience)
                }
            }
            .onFailure { e ->
                systemInfo = null
                errorMessage = e.message ?: "Ошибка подключения к серверу"
            }
        isLoading = false
    }

    LaunchedEffect(connection?.activeProfileId, connection?.serverUrl) {
        if (!connection?.serverUrl.isNullOrBlank()) {
            loadServerInfo()
        } else {
            systemInfo = null
        }
    }

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            if (scannedCode.startsWith("wms://connect")) {
                val uri = Uri.parse(scannedCode)
                val url = uri.getQueryParameter("url").orEmpty()
                val name = uri.getQueryParameter("name").orEmpty()
                val aud = uri.getQueryParameter("aud").orEmpty()
                if (url.isNotBlank()) {
                    container.preferences.saveServerConfig(url, name, aud)
                    loadServerInfo()
                }
            } else {
                loginInput = scannedCode
            }
            onConsumeScannedCode()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(connection?.instanceName?.ifBlank { "Подключение" } ?: "Подключение") },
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
            // Быстрый переключатель сохранённых инстансов (если их больше одного)
            if (profiles.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    profiles.forEach { profile ->
                        FilterChip(
                            selected = profile.id == connection?.activeProfileId,
                            onClick = {
                                scope.launch {
                                    container.preferences.selectProfile(profile.id)
                                }
                            },
                            label = { Text(profile.instanceName.ifBlank { profile.serverUrl }) }
                        )
                    }
                }
            }

            AppButton(
                onClick = { onOpenScanner("connect") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                Text("Сканировать QR настройки", modifier = Modifier.padding(start = 8.dp))
            }

            if (connection?.serverUrl.isNullOrBlank()) {
                Text(
                    text = "Отсканируйте QR-код подключения из админки или укажите URL сервера в настройках.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "Сервер: ${connection?.serverUrl}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isLoading) {
                CircularProgressIndicator()
            }

            errorMessage?.let {
                Text(text = it, color = MaterialTheme.colorScheme.error)
            }

            systemInfo?.let { info ->
                Spacer(modifier = Modifier.height(8.dp))
                when (info.authMode) {
                    "none" -> {
                        AppButton(
                            onClick = {
                                scope.launch {
                                    container.preferences.saveSession("anonymous", "Оператор")
                                    onLoginSuccess()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Войти без авторизации")
                        }
                    }

                    else -> {
                        ScanTextField(
                            value = loginInput,
                            onValueChange = { loginInput = it },
                            label = "Логин или бейдж",
                            onScanClick = { onOpenScanner("login") }
                        )

                        if (info.requirePassword) {
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                label = { Text("Пароль") },
                                visualTransformation = PasswordVisualTransformation()
                            )
                        }

                        AppButton(
                            onClick = {
                                scope.launch {
                                    isLoading = true
                                    errorMessage = null
                                    runCatching {
                                        container.api.login(
                                            LoginRequestDto(
                                                login = loginInput.trim(),
                                                password = passwordInput.takeIf { info.requirePassword }
                                            )
                                        ).data
                                    }.onSuccess { resp ->
                                        container.preferences.saveSession(
                                            resp.token,resp.userName.ifBlank { loginInput.trim() }
                                        )
                                        onLoginSuccess()
                                    }.onFailure { e ->
                                        errorMessage = e.message ?: "Ошибка входа"
                                    }
                                    isLoading = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = loginInput.isNotBlank() && (!info.requirePassword || passwordInput.isNotBlank())
                        ) {
                            Text("Войти")
                        }
                    }
                }
            }
        }
    }
}