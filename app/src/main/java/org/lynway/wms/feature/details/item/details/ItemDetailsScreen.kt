package org.lynway.wms.feature.details.item.details

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import org.lynway.wms.core.di.AppContainer
import org.lynway.wms.core.ui.components.AppButton
import org.lynway.wms.feature.operation.LocationPickerSheet
import java.io.File
import androidx.compose.material3.SuggestionChip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Output
import org.lynway.wms.core.network.ItemStockLocationDto

// 1. Связка с ViewModel, системными лаунчерами камеры/галереи и LocationPickerSheet
@Composable
fun ItemDetailsScreen(
    itemId: Int,
    container: AppContainer,
    scannedCode: String?,
    onConsumeScannedCode: () -> Unit,
    onOpenScanner: () -> Unit,
    onEditItem: (Int) -> Unit,
    onCloneItem: (Int) -> Unit,
    onBack: () -> Unit,
    viewModel: ItemDetailsViewModel = viewModel(
        key = "item_$itemId",
        factory = ItemDetailsViewModel.provideFactory(itemId, container)
    )
) {
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val state = viewModel.uiState
    val message = viewModel.snackbarMessage

    LaunchedEffect(message) {
        if (message != null) {
            snackbar.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    // Выбор фото из галереи
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.processAndUploadImage(context, uri, "Не удалось прочитать изображение")
        }
    }

    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Съёмка фото камерой
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val uri = tempCameraUri
        if (success && uri != null) {
            viewModel.processAndUploadImage(context, uri, "Не удалось обработать фото с камеры")
        }
    }

    ItemDetailsContent(
        state = state,
        imageLoader = container.imageLoader,
        snackbarHostState = snackbar,
        onEvent = viewModel::onEvent,
        onEditClick = { onEditItem(itemId) },
        onCloneClick = { onCloneItem(itemId) },
        onTakePhotoClick = {
            val file = File(context.cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            tempCameraUri = uri
            cameraLauncher.launch(uri)
        },
        onPickGalleryClick = {
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onBack = onBack
    )

    // Модальное окно приемки
    if (state.isReceiving) {
        LocationPickerSheet(
            title = "Приемка товара",
            container = container,
            showQuantity = true,
            preferredZoneType = "RECEIVING",
            scannedCode = scannedCode,
            onConsumeScannedCode = onConsumeScannedCode,
            onOpenScanner = onOpenScanner,
            onDismiss = { viewModel.onEvent(ItemDetailsEvent.DismissReceiving) },
            onConfirm = { targetLoc, qty ->
                viewModel.onEvent(ItemDetailsEvent.ConfirmReceive(targetLoc, qty))
            }
        )
    }

    // Модальное окно перемещения
    state.activeBalanceForMove?.let { fromBal ->
        LocationPickerSheet(
            title = "Перемещение товара",
            container = container,
            showQuantity = true,
            maxQuantity = fromBal.quantity,
            scannedCode = scannedCode,
            onConsumeScannedCode = onConsumeScannedCode,
            onOpenScanner = onOpenScanner,
            onDismiss = { viewModel.onEvent(ItemDetailsEvent.DismissMove) },
            onConfirm = { targetLoc, qty ->
                viewModel.onEvent(ItemDetailsEvent.ConfirmMove(targetLoc, qty))
            }
        )
    }
}

// 2. Чистый UI (Stateless)
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ItemDetailsContent(
    state: ItemDetailsUiState,
    imageLoader: ImageLoader = LocalContext.current.imageLoader,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onEvent: (ItemDetailsEvent) -> Unit,
    onEditClick: () -> Unit,
    onCloneClick: () -> Unit,
    onTakePhotoClick: () -> Unit,
    onPickGalleryClick: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val item = state.item
    var menuExpanded by remember { mutableStateOf(false) }

    fun buildImageUrl(rawUrl: String): String {
        if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) return rawUrl
        return "http://localhost/${rawUrl.trimStart('/')}"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.name ?: "Товар #${state.itemId}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Действия")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Принять товар на склад") },
                                leadingIcon = { Icon(Icons.Default.Inventory, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEvent(ItemDetailsEvent.StartReceiving)
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Редактировать") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onEditClick()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Клонировать (FCC)") },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onCloneClick()
                                }
                            )

                            val canAddPhoto = (item?.images?.size ?: 0) < 5 && !state.isUploadingImage
                            if (canAddPhoto) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Сделать фото") },
                                    leadingIcon = { Icon(Icons.Default.AddAPhoto, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onTakePhotoClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Выбрать из галереи") },
                                    leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onPickGalleryClick()
                                    }
                                )
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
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
                                onClick = {},
                                label = { Text("#$tag", style = MaterialTheme.typography.labelMedium) },
                                border = SuggestionChipDefaults.suggestionChipBorder(enabled = true)
                            )
                        }
                    }
                }
// Индикатор загрузки фото или галерея превью (если фото есть)
                if (state.isUploadingImage) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Загрузка фото...", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (itm.images.isNotEmpty()) {
                    Text(
                        text = "Фотографии (${itm.images.size}/5)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(itm.images, key = { it.id }) { img ->
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(buildImageUrl(img.url))
                                    .crossfade(true)
                                    .build(),
                                imageLoader = imageLoader,
                                contentDescription = "Фото товара",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onEvent(ItemDetailsEvent.OpenImagePreview(img)) }
                            )
                        }
                    }
                }
                Text(
                    text = "Остатки на складе (всего: ${itm.totalAvailable})",
                    style = MaterialTheme.typography.titleMedium
                )
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(itm.locations) { bal ->
                        StockLocationCard(
                            balance = bal,
                            onMoveClick = { onEvent(ItemDetailsEvent.StartMove(bal)) },
                            onDispatchClick = { onEvent(ItemDetailsEvent.StartDispatch(bal)) }
                        )
                    }
                }
            }
        }
    }
// Полноэкранный просмотр фото с зумом
    state.previewImage?.let { img ->
        FullScreenImageDialog(
            image = img,
            imageUrl = buildImageUrl(img.url),
            imageLoader = imageLoader,
            onDelete = { onEvent(ItemDetailsEvent.DeleteImage(img.id)) },
            onDismiss = { onEvent(ItemDetailsEvent.CloseImagePreview) }
        )
    }
// Диалог списания товара
    state.activeBalanceForDispatch?.let { fromBal ->
        DispatchItemDialog(
            balance = fromBal,
            onDismiss = { onEvent(ItemDetailsEvent.DismissDispatch) },
            onConfirm = { qty -> onEvent(ItemDetailsEvent.ConfirmDispatch(qty)) }
        )
    }
}



@Composable
private fun StockLocationCard(
    balance: ItemStockLocationDto,
    onMoveClick: () -> Unit,
    onDispatchClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val locLabel = listOfNotNull(
        balance.whsName.ifBlank { null },
        balance.zoneName.ifBlank { null },
        balance.cellName,
        balance.containerName
    ).joinToString(" → ")

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Левая часть: адрес хранения и количество
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = locLabel,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Количество: ${balance.quantity} шт.",
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            // Правая часть: кнопка меню «три точки»
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Действия с остатком")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Переместить") },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onMoveClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Списать") },
                        leadingIcon = {
                            Icon(Icons.Default.Output, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onDispatchClick()
                        }
                    )
                }
            }
        }
    }
}


// 3. Превью (заглушка без сети)
@Preview(showBackground = true)
@Composable
private fun ItemDetailsPreview() {
    ItemDetailsContent(
        state = ItemDetailsUiState(itemId = 10),
        onEvent = {},
        onEditClick = {},
        onCloneClick = {},
        onTakePhotoClick = {},
        onPickGalleryClick = {},
        onBack = {}
    )
}