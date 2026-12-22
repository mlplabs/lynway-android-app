package org.lynway.wms.feature.settings

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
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
import kotlinx.coroutines.launch
import org.lynway.wms.core.storage.AppPreferences
import org.lynway.wms.core.ui.components.AppButton
import org.lynway.wms.core.ui.components.ScanTextField
import org.lynway.wms.core.ui.theme.ThemeMode
import org.lynway.wms.feature.details.item.ItemFormEvent
import androidx.core.net.toUri
import org.lynway.wms.core.FeatureFlags
import org.lynway.wms.core.utils.isValidWmsSignature

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onLoggedOut: () -> Unit = {},
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val themeMode by preferences.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
    val profiles by preferences.profilesFlow.collectAsState(initial = emptyList())
    val connection by preferences.connectionFlow.collectAsState(initial = null)

    var newUrlInput by remember { mutableStateOf("") }
    var newInstanceInput by remember { mutableStateOf("") }
    var parsedAud by remember { mutableStateOf("") }
    var scanError by remember { mutableStateOf<String?>(null) }

    val limit = FeatureFlags.COUNT_PROFILES_LIMIT
    val isLimitReached = limit > 0 && profiles.size >= limit

    LaunchedEffect(scannedCode) {
        if (!scannedCode.isNullOrBlank()) {
            if (scannedCode.startsWith("wms://connect")) {
                val uri = scannedCode.toUri()
                val url = uri.getQueryParameter("url").orEmpty().trim()
                val name = uri.getQueryParameter("name").orEmpty().trim()
                val aud = uri.getQueryParameter("aud").orEmpty().trim()
                val sig = uri.getQueryParameter("sig").orEmpty().trim()

                if (isValidWmsSignature(url, name, aud, sig)) {
                    newUrlInput = url
                    newInstanceInput = name
                    parsedAud = aud
                    scanError = null // Сбрасываем старую ошибку при успешном скане
                } else {
                    scanError = "QR-код поврежден"
                }
            } else {
                scanError = "Неверный формат QR-кода. Ожидается код подключения WMS"
            }
            onConsumeScannedCode()
        }
    }


    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Настройки") },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Список сохранённых инстансов
            Text("Подключённые серверы", style = MaterialTheme.typography.titleMedium)

            if (profiles.isEmpty()) {
                Text(
                    text = "Нет сохранённых серверов. Добавьте ниже или отсканируйте QR-код.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    profiles.forEach { profile ->
                        val isActive = profile.id == connection?.activeProfileId
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        preferences.selectProfile(profile.id)
                                        if (profile.token.isBlank()) {
                                            onLoggedOut() // у профиля нет токена — нужен логин
                                        }
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isActive) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.instanceName.ifBlank { profile.serverUrl },
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = profile.serverUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (profile.userName.isNotBlank()) {
                                        Text(
                                            text = "Пользователь: ${profile.userName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                IconButton(onClick = {
                                    scope.launch { preferences.deleteProfile(profile.id) }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Удалить сервер")
                                }
                            }
                        }
                    }
                }
            }

            // 2. Добавление нового сервера
            Text("Добавить сервер", style = MaterialTheme.typography.titleSmall)
            if (!isLimitReached) {
                OutlinedTextField(
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    value = newInstanceInput,
                    onValueChange = { newInstanceInput = it },
                    label = { Text("Наименование") },
                )

                ScanTextField(
                    value = newUrlInput,
                    onValueChange = {
                        newUrlInput = it
                        parsedAud = ""
                        scanError = null
                    },
                    label = "URL нового сервера или QR",
                    placeholder = "http://127.0.0.1:8128",
                    onScanClick = onOpenScanner,
                )

                if (scanError != null) {
                    Text(
                        text = scanError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                    )
                }

                AppButton(
                    onClick = {
                        scope.launch {
                        preferences.saveServerConfig(
                            url = newUrlInput,
                            instanceName = newInstanceInput,
                            audience = parsedAud,
                            forceNew = true
                        )
                        newUrlInput = ""
                        newInstanceInput = "" // заодно очищаем и имя
                        parsedAud = ""
                        onLoggedOut() // перекидываем на AuthScreen для входа в новый профиль
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = newUrlInput.isNotBlank() && newInstanceInput.isNotBlank()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Добавить и выбрать", modifier = Modifier.padding(start = 6.dp))
                }
            }

//            OutlinedTextField(
//                singleLine = true,
//                modifier = Modifier.fillMaxWidth(),
//                value = newInstanceInput,
//                onValueChange = { newInstanceInput = it },
//                label  = { Text("Наименование") },
//            )
//
//            ScanTextField(
//                value = newUrlInput,
//                onValueChange = {
//                    newUrlInput = it
//                    parsedAud = ""
//                },
//                label = "URL нового сервера или QR",
//                placeholder = "http://127.0.0.1:8128",
//                onScanClick = onOpenScanner
//            )
//
//            AppButton(
//                onClick = {
//                    scope.launch {
//                        preferences.saveServerConfig(
//                            url = newUrlInput,
//                            instanceName = newInstanceInput,
//                            audience = parsedAud,
//                            forceNew = true
//                        )
//                        newUrlInput = ""
//                        newInstanceInput = "" // заодно очищаем и имя
//                        parsedAud = ""
//                        onLoggedOut() // перекидываем на AuthScreen для входа в новый профиль
//                    }
//                },
//                modifier = Modifier.fillMaxWidth(),
//                enabled = newUrlInput.isNotBlank() && newInstanceInput.isNotBlank()
//            ) {
//                Icon(Icons.Default.Add, contentDescription = null)
//                Text("Добавить и выбрать", modifier = Modifier.padding(start = 6.dp))
//            }

            HorizontalDivider()

            // 3. Тема оформления
            Text("Тема оформления", style = MaterialTheme.typography.titleMedium)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeOptionChip(
                    label = "Системная",
                    selected = themeMode == ThemeMode.SYSTEM,
                    onClick = { scope.launch { preferences.setThemeMode(ThemeMode.SYSTEM) } }
                )
                ThemeOptionChip(
                    label = "Светлая",
                    selected = themeMode == ThemeMode.LIGHT,
                    onClick = { scope.launch { preferences.setThemeMode(ThemeMode.LIGHT) } }
                )
                ThemeOptionChip(
                    label = "Тёмная",
                    selected = themeMode == ThemeMode.DARK,
                    onClick = { scope.launch { preferences.setThemeMode(ThemeMode.DARK) } }
                )
            }

            // 4. Выход из текущей сессии (если авторизован)
            if (!connection?.token.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                AppButton(
                    onClick = {
                        scope.launch {
                            preferences.clearSession()
                            onLoggedOut()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Выйти из аккаунта (${connection?.userName.orEmpty()})")
                }
            }
        }
    }
}
@Composable
private fun ThemeOptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) })
}