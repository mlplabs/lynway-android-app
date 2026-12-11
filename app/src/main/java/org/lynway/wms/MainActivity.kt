package org.lynway.wms

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.ui.theme.LynwayTheme
import org.lynway.wms.core.ui.theme.ThemeMode
import org.lynway.wms.feature.about.AboutScreen
import org.lynway.wms.feature.auth.AuthScreen
import org.lynway.wms.feature.details.item.details.ItemDetailsScreen
import org.lynway.wms.feature.scanner.ScannerScreen
import org.lynway.wms.feature.settings.SettingsScreen
import org.lynway.wms.feature.splash.SplashScreen
import org.lynway.wms.feature.home.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = AppContainer(applicationContext)

        setContent {
            val themeMode by container.preferences.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
            val navController = rememberNavController()

            LynwayTheme(themeMode = themeMode) {
                NavHost(navController = navController, startDestination = "splash") {

                    composable("splash") {
                        SplashScreen(
                            preferences = container.preferences,
                            onNavigateToAuth = {
                                navController.navigate("auth") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            },
                            onNavigateToHome = {
                                navController.navigate("home") {
                                    popUpTo("splash") { inclusive = true }
                                }
                            }
                        )
                    }

                    composable("auth") { backStackEntry ->
                        val scannedCode by backStackEntry.savedStateHandle
                            .getStateFlow<String?>("scanned_code", null)
                            .collectAsState()

                        AuthScreen(
                            container = container,
                            scannedCode = scannedCode,
                            onConsumeScannedCode = {
                                backStackEntry.savedStateHandle["scanned_code"] = null
                            },
                            onOpenScanner = { navController.navigate("scanner") },
                            onOpenSettings = { navController.navigate("settings") },
                            onLoginSuccess = {
                                navController.navigate("home") {
                                    popUpTo("auth") { inclusive = true }
                                }
                            }
                        )
                    }

                    composable("settings") { backStackEntry ->
                        val scannedCode by backStackEntry.savedStateHandle
                            .getStateFlow<String?>("scanned_code", null)
                            .collectAsState()

                        SettingsScreen(
                            preferences = container.preferences,
                            scannedCode = scannedCode,
                            onConsumeScannedCode = {
                                backStackEntry.savedStateHandle["scanned_code"] = null
                            },
                            onOpenScanner = { navController.navigate("scanner") },
                            onLoggedOut = {
                                navController.navigate("auth") {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("scanner") {
                        ScannerScreen(
                            onCodeScanned = { code ->
                                navController.previousBackStackEntry
                                    ?.savedStateHandle
                                    ?.set("scanned_code", code)
                                navController.popBackStack()
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("home") { backStackEntry ->
                        val scannedCode by backStackEntry.savedStateHandle
                            .getStateFlow<String?>("scanned_code", null)
                            .collectAsState()
                        val scope = androidx.compose.runtime.rememberCoroutineScope()

                        HomeScreen(
                            container = container,
                            scannedCode = scannedCode,
                            onConsumeScannedCode = {
                                backStackEntry.savedStateHandle["scanned_code"] = null
                            },
                            onOpenScanner = { navController.navigate("scanner") },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenAbout = { navController.navigate("about") },  // <-- Переход на экран About
                            onLoggedOut = {
                                navController.navigate("auth") {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            onOpenEntity = { type, id ->
                                when (type) {
                                    org.lynway.wms.domain.home.EntityType.ITEM -> navController.navigate("item/$id")
                                    org.lynway.wms.domain.home.EntityType.CONTAINER -> navController.navigate("container/$id")
                                    org.lynway.wms.domain.home.EntityType.CELL -> navController.navigate("cell/$id")
                                }
                            },
                            onCreateNewItemFromCode = { code ->
                                val encoded = android.net.Uri.encode(code)
                                navController.navigate("item_form?barcode=$encoded")
                            },
                            onQuickReceive = {
                                navController.navigate("item_form")
                            },
                            onContainerCreated = { createdId ->
                                navController.navigate("container/$createdId")
                            }
                        )
                    }
                    composable("item/{id}") { backStackEntry ->
                        val id = backStackEntry.arguments?.getString("id")?.toIntOrNull() ?: 0
                        val scannedCode by backStackEntry.savedStateHandle
                            .getStateFlow<String?>("scanned_code", null)
                            .collectAsState()

                        ItemDetailsScreen(
                            itemId = id,
                            container = container,
                            scannedCode = scannedCode,
                            onConsumeScannedCode = {
                                backStackEntry.savedStateHandle["scanned_code"] = null
                            },
                            onOpenScanner = { navController.navigate("scanner") },
                            onEditItem = { editId -> navController.navigate("item_form?baseId=$editId&edit=true") },
                            onCloneItem = { baseId -> navController.navigate("item_form?baseId=$baseId&edit=false") },
                            onBack = { navController.popBackStack() }
                        )
                    }


                    composable("container/{id}") { backStackEntry ->
                        val id = backStackEntry.arguments?.getString("id")?.toIntOrNull() ?: 0
                        val scannedCode by backStackEntry.savedStateHandle
                            .getStateFlow<String?>("scanned_code", null)
                            .collectAsState()

                        org.lynway.wms.feature.details.container.ContainerScreen(
                            containerId = id,
                            container = container,
                            scannedCode = scannedCode,
                            onConsumeScannedCode = { backStackEntry.savedStateHandle["scanned_code"] = null },
                            onOpenScanner = { navController.navigate("scanner") },
                            onOpenChildContainer = { childId -> navController.navigate("container/$childId") },
                            onOpenItem = { itemId -> navController.navigate("item/$itemId") },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable("cell/{id}") { backStackEntry ->
                        val id = backStackEntry.arguments?.getString("id")?.toIntOrNull() ?: 0
                        org.lynway.wms.feature.details.cell.CellScreen(
                            cellId = id,
                            container = container,
                            onOpenContainer = { cntId -> navController.navigate("container/$cntId") },
                            onOpenItem = { itemId -> navController.navigate("item/$itemId") },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("item_form?baseId={baseId}&barcode={barcode}&edit={edit}") { backStackEntry ->
                        val baseId = backStackEntry.arguments?.getString("baseId")?.toIntOrNull()
                        val barcode = backStackEntry.arguments?.getString("barcode").orEmpty()
                        val isEdit = backStackEntry.arguments?.getString("edit")?.toBooleanStrictOrNull() ?: false
                        val scannedCode by backStackEntry.savedStateHandle
                            .getStateFlow<String?>("scanned_code", null)
                            .collectAsState()

                        org.lynway.wms.feature.details.item.ItemFormScreen(
                            container = container,
                            baseItemId = baseId,
                            isEdit = isEdit,
                            initialBarcode = barcode,
                            scannedCode = scannedCode,
                            onConsumeScannedCode = { backStackEntry.savedStateHandle["scanned_code"] = null },
                            onOpenScanner = { navController.navigate("scanner") },
                            onSaved = { newId ->
                                navController.navigate("item/$newId") {
                                    popUpTo("home")
                                }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("about") {
                        AboutScreen(
                            appVersion = "v1.1 alpha",
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
