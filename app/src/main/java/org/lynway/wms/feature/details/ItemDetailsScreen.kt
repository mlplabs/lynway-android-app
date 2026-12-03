package org.lynway.wms.feature.details

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.network.DispatchItemRequestDto
import org.lynway.wms.core.network.ItemDetailsDto
import org.lynway.wms.core.network.ItemImageDto
import org.lynway.wms.core.network.ItemStockLocationDto
import org.lynway.wms.core.network.LocationDto
import org.lynway.wms.core.network.MoveItemRequestDto
import org.lynway.wms.core.network.ReceiveItemRequestDto
import org.lynway.wms.core.ui.ImageUtils
import org.lynway.wms.feature.operation.LocationPickerSheet
import java.io.ByteArrayOutputStream
import java.util.UUID
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.SuggestionChip
import androidx.compose.ui.input.pointer.pointerInput
import org.lynway.wms.core.ui.components.AppButton


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ItemDetailsScreen(
    itemId: Int,
    container: AppContainer,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onEditItem: (Int) -> Unit,
    onCloneItem: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var item by remember { mutableStateOf<ItemDetailsDto?>(null) }
    var activeBalanceForMove by remember { mutableStateOf<ItemStockLocationDto?>(null) }
    var activeBalanceForDispatch by remember { mutableStateOf<ItemStockLocationDto?>(null) }
    var isReceiving by remember { mutableStateOf(false) }

    var isUploadingImage by remember { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<ItemImageDto?>(null) }

    fun reload() {
        scope.launch {
            runCatching { container.api.getItemDetails(itemId).data }
                .onSuccess { item = it }
                .onFailure { snackbar.showSnackbar(it.message ?: "Ошибка загрузки") }
        }
    }

    LaunchedEffect(itemId) { reload() }

    fun uploadPart(part: MultipartBody.Part) {
        scope.launch {
            isUploadingImage = true
            runCatching { container.api.uploadItemImage(itemId, part).data }
                .onSuccess {
                    snackbar.showSnackbar("Фото загружено")
                    reload()
                }
                .onFailure { e ->
                    snackbar.showSnackbar("Ошибка загрузки фото: ${e.message}")
                }
            isUploadingImage = false
        }
    }

    // Выбор фото из галереи
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isUploadingImage = true
                val part = withContext(Dispatchers.IO) {
                    ImageUtils.uriToCompressedMultipart(context, uri)
                }
                if (part != null) {
                    uploadPart(part)
                } else {
                    isUploadingImage = false
                    snackbar.showSnackbar("Не удалось прочитать изображение")
                }
            }
        }
    }

    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Съёмка фото камерой
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val uri = tempCameraUri
        if (success && uri != null) {
            scope.launch {
                isUploadingImage = true
                val part = withContext(Dispatchers.IO) {
                    ImageUtils.uriToCompressedMultipart(context, uri)
                }
                if (part != null) {
                    uploadPart(part)
                } else {
                    isUploadingImage = false
                    snackbar.showSnackbar("Не удалось обработать фото с камеры")
                }
            }
        }
    }

    suspend fun resolveWhsId(bal: ItemStockLocationDto): Int {
        if (bal.whsId > 0) return bal.whsId
        return runCatching { container.api.listWarehouses().data.firstOrNull()?.id ?: 1 }
            .getOrDefault(1)
    }

    // Строим полный URL картинки (относительный путь + базовый адрес сервера)
    fun buildImageUrl(rawUrl: String): String {
        if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) return rawUrl
        return "http://localhost/${rawUrl.trimStart('/')}"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.name ?: "Товар #$itemId") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = { onEditItem(itemId) }) {
                        Icon(Icons.Default.Edit, contentDescription = "Редактировать")
                    }
                    IconButton(onClick = { onCloneItem(itemId) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Клонировать (FCC)")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item?.let { itm ->
                Text(
                    text = listOfNotNull(itm.manufacturerName, itm.sku, itm.barcode)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (itm.tags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itm.tags.forEach { tag ->
                            SuggestionChip(
                                onClick = { /* при желании можно прокинуть коллбэк поиска по тегу */ },
                                label = { Text("#$tag", style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
                // Галерея изображений товара (до 5 шт.)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Фотографии (${itm.images.size}/5)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    if (itm.images.size < 5) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                enabled = !isUploadingImage,
                                onClick = {
                                    val file = java.io.File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
                                    val uri = androidx.core.content.FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        file
                                    )
                                    tempCameraUri = uri
                                    cameraLauncher.launch(uri)
                                }
                            ) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = "Сделать фото")
                            }
                            IconButton(
                                enabled = !isUploadingImage,
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = "Выбрать из галереи")
                            }
                        }
                    }
                }
                if (isUploadingImage) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp))
                }

                if (itm.images.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(itm.images, key = { it.id }) { img ->
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(buildImageUrl(img.url))
                                    .crossfade(true)
                                    .build(),
                                imageLoader = container.imageLoader,
                                contentDescription = "Фото товара",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { previewImage = img }
                            )
                        }
                    }
                }
                AppButton(onClick = { isReceiving = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Принять товар на склад")
                }
                Text(
                    text = "Остатки на складе (всего: ${itm.totalAvailable})",
                    style = MaterialTheme.typography.titleMedium
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(itm.locations) { bal ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val locLabel = listOfNotNull(
                                    bal.whsName.ifBlank { null },
                                    bal.zoneName.ifBlank { null },
                                    bal.cellName,
                                    bal.containerName
                                ).joinToString(" → ")
                                Text(locLabel, style = MaterialTheme.typography.titleSmall)
                                Text("Количество: ${bal.quantity}", style = MaterialTheme.typography.bodyLarge)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AppButton(onClick = { activeBalanceForMove = bal }) {
                                        Text("Переместить")
                                    }
                                    AppButton(onClick = { activeBalanceForDispatch = bal }) {
                                        Text("Списать")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }// Просмотр фото на весь экран + удаление
//    previewImage?.let { img ->
//        Dialog(
//            onDismissRequest = { previewImage = null },
//            properties = DialogProperties(usePlatformDefaultWidth = false)
//        ) {
//            Box(
//                modifier = Modifier
//                    .fillMaxSize()
//                    .background(Color.Black.copy(alpha = 0.92f))
//                    .padding(16.dp)
//            ) {
//                AsyncImage(
//                    model = ImageRequest.Builder(context)
//                        .data(buildImageUrl(img.url))
//                        .build(),
//                    imageLoader = container.imageLoader,
//                    contentDescription = "Полноэкранное фото",
//                    contentScale = ContentScale.Fit,
//                    modifier = Modifier.fillMaxSize()
//                )
//                Row(
//                    modifier = Modifier
//                        .align(Alignment.TopEnd)
//                        .padding(top = 16.dp),
//                    horizontalArrangement = Arrangement.spacedBy(8.dp)
//                ) {
//                    IconButton(onClick = {
//                        previewImage = null
//                        scope.launch {
//                            runCatching { container.api.deleteItemImage(itemId, img.id) }
//                                .onSuccess {
//                                    snackbar.showSnackbar("Фото удалено")
//                                    reload()
//                                }
//                                .onFailure { e ->
//                                    snackbar.showSnackbar("Ошибка удаления: ${e.message}")
//                                }
//                        }
//                    }) {
//                        Icon(Icons.Default.Delete, contentDescription = "Удалить фото", tint = Color.White)
//                    }
//                    IconButton(onClick = { previewImage = null }) {
//                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = Color.White)
//                    }
//                }
//            }
//        }
//    }

    // Просмотр фото на весь экран с зумом и свободным перемещением
    previewImage?.let { img ->
        var scale by remember(img.id) { mutableFloatStateOf(1f) }
        var offsetX by remember(img.id) { mutableFloatStateOf(0f) }
        var offsetY by remember(img.id) { mutableFloatStateOf(0f) }

        // Сброс смещения при возврате к 1x
        LaunchedEffect(scale) {
            if (scale <= 1f) {
                offsetX = 0f
                offsetY = 0f
            }
        }

        Dialog(
            onDismissRequest = { previewImage = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
            ) {
                val containerWidth = constraints.maxWidth.toFloat()
                val containerHeight = constraints.maxHeight.toFloat()

                // Ограничиваем сдвиг, чтобы картинка не уезжала за край экрана
                fun clampOffset(rawX: Float, rawY: Float, currentScale: Float): Pair<Float, Float> {
                    val maxX = (containerWidth * (currentScale - 1f)) / 2f
                    val maxY = (containerHeight * (currentScale - 1f)) / 2f
                    return rawX.coerceIn(-maxX, maxX) to rawY.coerceIn(-maxY, maxY)
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(img.id) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 4f)
                                val (clampedX, clampedY) = clampOffset(
                                    offsetX + pan.x,
                                    offsetY + pan.y,
                                    newScale
                                )
                                scale = newScale
                                offsetX = clampedX
                                offsetY = clampedY
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(buildImageUrl(img.url))
                            .build(),
                        imageLoader = container.imageLoader,
                        contentDescription = "Полноэкранное фото",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offsetX
                                translationY = offsetY
                            }
                    )
                }

                // Верхняя панель: удалить и закрыть
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = {
                        previewImage = null
                        scope.launch {
                            runCatching { container.api.deleteItemImage(itemId, img.id) }
                                .onSuccess {
                                    snackbar.showSnackbar("Фото удалено")
                                    reload()
                                }
                                .onFailure { e ->
                                    snackbar.showSnackbar("Ошибка удаления: ${e.message}")
                                }
                        }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Удалить фото", tint = Color.White)
                    }
                    IconButton(onClick = { previewImage = null }) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = Color.White)
                    }
                }

                // Нижняя панель: кнопки - / 1x / +
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 96.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        enabled = scale > 1f,
                        onClick = {
                            val newScale = (scale - 0.5f).coerceAtLeast(1f)
                            val (cx, cy) = clampOffset(offsetX, offsetY, newScale)
                            scale = newScale
                            offsetX = cx
                            offsetY = cy
                        }
                    ) {
                        Icon(Icons.Default.ZoomOut, contentDescription = "Уменьшить", tint = Color.White)
                    }

                    TextButton(onClick = {
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                    }) {
                        Text("${String.format("%.1f", scale)}x", color = Color.White)
                    }

                    IconButton(
                        enabled = scale < 4f,
                        onClick = {
                            val newScale = (scale + 0.5f).coerceAtMost(4f)
                            val (cx, cy) = clampOffset(offsetX, offsetY, newScale)
                            scale = newScale
                            offsetX = cx
                            offsetY = cy
                        }
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Увеличить", tint = Color.White)
                    }
                }
            }
        }
    }



    if (isReceiving) {
        LocationPickerSheet(
            title = "Приемка товара",
            container = container,
            showQuantity = true,
            preferredZoneType = "RECEIVING",
            scannedCode = scannedCode,
            onConsumeScannedCode = onConsumeScannedCode,
            onOpenScanner = onOpenScanner,
            onDismiss = { isReceiving = false },
            onConfirm = { targetLoc, qty ->
                isReceiving = false
                scope.launch {
                    runCatching {
                        container.api.receiveItem(
                            UUID.randomUUID().toString(),
                            ReceiveItemRequestDto(itemId = itemId, quantity = qty, to = targetLoc)
                        )
                    }.onSuccess {
                        snackbar.showSnackbar("Принято: $qty шт.")
                        reload()
                    }.onFailure { snackbar.showSnackbar(it.message ?: "Ошибка приемки") }
                }
            }
        )
    }
    activeBalanceForMove?.let { fromBal ->
        LocationPickerSheet(
            title = "Перемещение товара",
            container = container,
            showQuantity = true,
            maxQuantity = fromBal.quantity,
            scannedCode = scannedCode,
            onConsumeScannedCode = onConsumeScannedCode,
            onOpenScanner = onOpenScanner,
            onDismiss = { activeBalanceForMove = null },
            onConfirm = { targetLoc, qty ->
                activeBalanceForMove = null
                scope.launch {
                    val whsId = resolveWhsId(fromBal)
                    val from = LocationDto(whsId, fromBal.zoneId, fromBal.cellId, fromBal.containerId)
                    runCatching {
                        container.api.moveItem(
                            UUID.randomUUID().toString(),
                            MoveItemRequestDto(itemId = itemId, quantity = qty, from = from, to = targetLoc)
                        )
                    }.onSuccess {
                        snackbar.showSnackbar("Перемещено: $qty шт.")
                        reload()
                    }.onFailure { snackbar.showSnackbar(it.message ?: "Ошибка перемещения") }
                }
            }
        )
    }

    activeBalanceForDispatch?.let { fromBal ->
        var dispatchQtyInput by remember(fromBal) { mutableStateOf("1") }
        val parsedQty = dispatchQtyInput.toIntOrNull() ?: 0
        val isQtyValid = parsedQty in 1..fromBal.quantity
        AlertDialog(
            onDismissRequest = { activeBalanceForDispatch = null },
            title = { Text("Списание в отгрузку") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Доступно на месте: ${fromBal.quantity} шт.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = dispatchQtyInput,
                        onValueChange = { dispatchQtyInput = it.filter(Char::isDigit) },
                        singleLine = true,
                        label = { Text("Количество к списанию") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        trailingIcon = {
                            TextButton(onClick = { dispatchQtyInput = fromBal.quantity.toString() }) {
                                Text("Всё")
                            }
                        }
                    )
                }
            },
            confirmButton = {
                AppButton(
                    enabled = isQtyValid,
                    onClick = {
                        activeBalanceForDispatch = null
                        scope.launch {
                            val whsId = resolveWhsId(fromBal)
                            val from = LocationDto(whsId, fromBal.zoneId, fromBal.cellId, fromBal.containerId)
                            runCatching {
                                container.api.dispatchItem(
                                    UUID.randomUUID().toString(),
                                    DispatchItemRequestDto(itemId, parsedQty, from)
                                )
                            }.onSuccess {
                                snackbar.showSnackbar("Списано в отгрузку: $parsedQty шт.")
                                reload()
                            }.onFailure { e ->
                                snackbar.showSnackbar(e.message ?: "Ошибка списания")
                            }
                        }
                    }
                ) {
                    Text("Списать")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeBalanceForDispatch = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}