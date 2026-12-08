package de.dh.daps.ui.screens.foodlibrary

import android.content.res.Configuration
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.dh.daps.ui.R
import de.dh.daps.ui.common.theme.AppPreview
import de.dh.daps.ui.common.util.OrientedImage
import de.dh.daps.ui.common.util.loadOrientedAndroidBitmap
import de.dh.daps.ui.common.util.loadOrientedBitmap
import java.io.File
import java.io.FileOutputStream
import de.dh.daps.common.R as CommonR

@Composable
fun FoodPhotosDetailScreen(
    viewModel: FoodPhotosDetailViewModel,
    onNavigateUp: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showCropDialog by remember { mutableStateOf(false) }

    val currentPath = uiState.imagePaths.getOrNull(uiState.currentIndex)

    if (showCropDialog && !currentPath.isNullOrEmpty()) {
        FoodPhotoCropDialog(
            imagePath = currentPath,
            onDismissRequest = { showCropDialog = false },
            onCropSaved = { croppedBitmap ->
                val tempPair = viewModel.createTempCropPhotoUri()
                if (tempPair != null) {
                    val targetFile = File(tempPair.second)
                    try {
                        FileOutputStream(targetFile).use { out ->
                            croppedBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                        }
                        viewModel.onPhotoCropped(targetFile.absolutePath)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
                showCropDialog = false
            }
        )
    }
    val successMessage = stringResource(R.string.food_photo_export_success)
    val failureMessage = stringResource(R.string.food_photo_export_failed)

    FoodPhotosDetailScreenContent(
        title = uiState.title,
        subTitle = uiState.subTitle,
        imagePaths = uiState.imagePaths,
        currentIndex = uiState.currentIndex,
        isEditable = uiState.isEditable,
        onNavigateUp = onNavigateUp,
        onSelectPhoto = viewModel::onSelectPhoto,
        onNextPhoto = viewModel::onNextPhoto,
        onPreviousPhoto = viewModel::onPreviousPhoto,
        onMoveLeft = viewModel::onMovePhotoLeft,
        onMoveRight = viewModel::onMovePhotoRight,
        onExportPhoto = {
            val success = viewModel.exportCurrentPhotoToGallery()
            Toast.makeText(context, if (success) successMessage else failureMessage, Toast.LENGTH_SHORT).show()
        },
        onCropPhoto = {
            showCropDialog = true
        },
        onDeletePhoto = { viewModel.onDeletePhoto(onAllPhotosDeleted = onNavigateUp) }
    )
}

@Composable
fun FoodPhotosDetailScreen(
    title: String,
    subTitle: String = "",
    imagePaths: List<String>,
    initialIndex: Int = 0,
    isEditable: Boolean = false,
    onNavigateUp: () -> Unit
) {
    var currentIndex by remember(imagePaths, initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, (imagePaths.size - 1).coerceAtLeast(0)))
    }

    FoodPhotosDetailScreenContent(
        title = title,
        subTitle = subTitle,
        imagePaths = imagePaths,
        currentIndex = currentIndex,
        isEditable = isEditable,
        onNavigateUp = onNavigateUp,
        onSelectPhoto = { currentIndex = it },
        onNextPhoto = { if (currentIndex < imagePaths.size - 1) currentIndex++ },
        onPreviousPhoto = { if (currentIndex > 0) currentIndex-- },
        onMoveLeft = {},
        onMoveRight = {},
        onExportPhoto = {},
        onCropPhoto = {},
        onDeletePhoto = {}
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodPhotosDetailScreenContent(
    title: String,
    subTitle: String,
    imagePaths: List<String>,
    currentIndex: Int,
    isEditable: Boolean,
    onNavigateUp: () -> Unit,
    onSelectPhoto: (Int) -> Unit,
    onNextPhoto: () -> Unit,
    onPreviousPhoto: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onExportPhoto: () -> Unit,
    onCropPhoto: () -> Unit,
    onDeletePhoto: () -> Unit
) {
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title.ifBlank { stringResource(id = CommonR.string.cd_close) },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subTitle.isNotBlank()) {
                            Text(
                                text = subTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (imagePaths.size > 1) {
                            Text(
                                text = stringResource(id = R.string.food_photo_detail_page_format, currentIndex + 1, imagePaths.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(id = CommonR.string.cd_navigate_up)
                        )
                    }
                },
                actions = {
                    if (imagePaths.isNotEmpty()) {
                        if (isEditable) {
                            IconButton(
                                onClick = onMoveLeft,
                                enabled = currentIndex > 0
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateBefore,
                                    contentDescription = stringResource(id = R.string.cd_food_photo_move_left)
                                )
                            }
                            IconButton(
                                onClick = onMoveRight,
                                enabled = currentIndex < imagePaths.size - 1
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = stringResource(id = R.string.cd_food_photo_move_right)
                                )
                            }
                        }

                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(id = CommonR.string.cd_more_options)
                                )
                            }

                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(text = stringResource(id = R.string.food_photo_action_export_gallery)) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onExportPhoto()
                                    }
                                )
                                if (isEditable) {
                                    DropdownMenuItem(
                                        text = { Text(text = stringResource(id = R.string.food_photo_action_crop)) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Crop,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onCropPhoto()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(id = CommonR.string.action_delete),
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            showDeleteConfirmation = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        if (imagePaths.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.BrokenImage,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(0.3f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val safeIndex = currentIndex.coerceIn(0, imagePaths.size - 1)
            val currentPath = imagePaths[safeIndex]

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                ZoomableImageItem(
                    imagePath = currentPath,
                    contentDescription = title
                )

                // Floating navigation buttons over the image
                if (imagePaths.size > 1) {
                    if (safeIndex > 0) {
                        Surface(
                            onClick = onPreviousPhoto,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            tonalElevation = 6.dp,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 16.dp)
                                .size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateBefore,
                                    contentDescription = stringResource(id = CommonR.string.action_back),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    if (safeIndex < imagePaths.size - 1) {
                        Surface(
                            onClick = onNextPhoto,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            tonalElevation = 6.dp,
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 16.dp)
                                .size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = stringResource(id = CommonR.string.action_next),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }

                    // Bottom Thumbnail Strip
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shadowElevation = 6.dp
                    ) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(imagePaths, key = { _, path -> path }) { idx, path ->
                                val isSelected = idx == safeIndex

                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary),
                                                    RoundedCornerShape(8.dp)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { onSelectPhoto(idx) }
                                ) {
                                    OrientedImage(
                                        imagePath = path,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                        placeholder = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.BrokenImage,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Delete Confirmation Dialog
        if (showDeleteConfirmation) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirmation = false },
                title = { Text(text = stringResource(id = R.string.food_photo_delete_dialog_title)) },
                text = { Text(text = stringResource(id = R.string.food_photo_delete_dialog_message)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirmation = false
                            onDeletePhoto()
                        }
                    ) {
                        Text(
                            text = stringResource(id = CommonR.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirmation = false }) {
                        Text(text = stringResource(id = CommonR.string.cd_cancel))
                    }
                }
            )
        }
    }
}

@Composable
private fun ZoomableImageItem(
    imagePath: String,
    contentDescription: String
) {
    var scale by remember(imagePath) { mutableFloatStateOf(1f) }
    var offset by remember(imagePath) { mutableStateOf(Offset.Zero) }

    val bitmap = remember(imagePath) {
        try {
            loadOrientedBitmap(imagePath)
        } catch (_: Exception) {
            null
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds(),
        contentAlignment = Alignment.Center
    ) {
        val containerWidth = constraints.maxWidth.toFloat()
        val containerHeight = constraints.maxHeight.toFloat()

        val (fittedWidth, fittedHeight) = remember(bitmap, containerWidth, containerHeight) {
            if (bitmap != null && containerWidth > 0f && containerHeight > 0f) {
                val bmpW = bitmap.width.toFloat()
                val bmpH = bitmap.height.toFloat()
                val containerRatio = containerWidth / containerHeight
                val bmpRatio = bmpW / bmpH

                if (bmpRatio > containerRatio) {
                    containerWidth to (containerWidth / bmpRatio)
                } else {
                    (containerHeight * bmpRatio) to containerHeight
                }
            } else {
                containerWidth to containerHeight
            }
        }

        fun clampOffset(newScale: Float, candidateOffset: Offset): Offset {
            val maxX = ((fittedWidth * newScale - containerWidth) / 2f).coerceAtLeast(0f)
            val maxY = ((fittedHeight * newScale - containerHeight) / 2f).coerceAtLeast(0f)
            return Offset(
                x = candidateOffset.x.coerceIn(-maxX, maxX),
                y = candidateOffset.y.coerceIn(-maxY, maxY)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(imagePath) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                                offset = clampOffset(2.5f, Offset.Zero)
                            }
                        }
                    )
                }
                .pointerInput(imagePath) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = newScale
                        offset = clampOffset(newScale, offset + pan)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            } else {
                Icon(
                    imageVector = Icons.Default.BrokenImage,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(0.3f),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FoodPhotoCropDialog(
    imagePath: String,
    onDismissRequest: () -> Unit,
    onCropSaved: (Bitmap) -> Unit
) {
    val initialBitmap = remember(imagePath) { loadOrientedAndroidBitmap(imagePath) }
    if (initialBitmap == null) {
        onDismissRequest()
        return
    }

    var rotationDegrees by remember { mutableFloatStateOf(0f) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val currentBitmap = remember(initialBitmap, rotationDegrees) {
        if (rotationDegrees % 360f != 0f) {
            val matrix = android.graphics.Matrix().apply { postRotate(rotationDegrees) }
            Bitmap.createBitmap(
                initialBitmap, 0, 0, initialBitmap.width, initialBitmap.height, matrix, true
            )
        } else {
            initialBitmap
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize()
            ) {
                val density = LocalDensity.current
                val screenWidth = constraints.maxWidth.toFloat()
                val screenHeight = constraints.maxHeight.toFloat()

                val cropMargin = with(density) { 32.dp.toPx() }
                val bottomReserved = with(density) { 200.dp.toPx() }
                val topOffset = with(density) { 40.dp.toPx() }
                val borderStrokePx = with(density) { 2.dp.toPx() }
                val gridStrokePx = with(density) { 1.dp.toPx() }

                val cropSize = minOf(screenWidth - cropMargin * 2, screenHeight - bottomReserved).coerceAtLeast(200f)
                val cropLeft = (screenWidth - cropSize) / 2f
                val cropTop = (screenHeight - cropSize) / 2f - topOffset
                val cropRight = cropLeft + cropSize
                val cropBottom = cropTop + cropSize

                val imageBitmap = remember(currentBitmap) { currentBitmap.asImageBitmap() }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(0.5f, 5f)
                                offset += pan
                            }
                        }
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val path = Path().apply {
                            addRect(androidx.compose.ui.geometry.Rect(0f, 0f, screenWidth, screenHeight))
                            addRect(androidx.compose.ui.geometry.Rect(cropLeft, cropTop, cropRight, cropBottom))
                        }
                        drawPath(
                            path = path,
                            color = Color.Black.copy(alpha = 0.65f)
                        )
                        drawRect(
                            color = Color.White,
                            topLeft = Offset(cropLeft, cropTop),
                            size = Size(cropSize, cropSize),
                            style = Stroke(width = borderStrokePx)
                        )
                        val third = cropSize / 3f
                        drawLine(Color.White.copy(alpha = 0.4f), Offset(cropLeft + third, cropTop), Offset(cropLeft + third, cropBottom), strokeWidth = gridStrokePx)
                        drawLine(Color.White.copy(alpha = 0.4f), Offset(cropLeft + third * 2, cropTop), Offset(cropLeft + third * 2, cropBottom), strokeWidth = gridStrokePx)
                        drawLine(Color.White.copy(alpha = 0.4f), Offset(cropLeft, cropTop + third), Offset(cropRight, cropTop + third), strokeWidth = gridStrokePx)
                        drawLine(Color.White.copy(alpha = 0.4f), Offset(cropLeft, cropTop + third * 2), Offset(cropRight, cropTop + third * 2), strokeWidth = gridStrokePx)
                    }
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismissRequest) {
                        Icon(Icons.Default.Close, contentDescription = "Abbrechen", tint = Color.White)
                    }

                    IconButton(onClick = {
                        rotationDegrees = (rotationDegrees + 90f) % 360f
                        scale = 1f
                        offset = Offset.Zero
                    }) {
                        Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Drehen", tint = Color.White)
                    }

                    IconButton(onClick = {
                        val cropped = performBitmapCrop(
                            bitmap = currentBitmap,
                            scale = scale,
                            offset = offset,
                            screenWidth = screenWidth,
                            screenHeight = screenHeight,
                            cropLeft = cropLeft,
                            cropTop = cropTop,
                            cropSize = cropSize
                        )
                        onCropSaved(cropped)
                    }) {
                        Icon(Icons.Default.Check, contentDescription = "Speichern", tint = Color.Green)
                    }
                }
            }
        }
    }
}

private fun performBitmapCrop(
    bitmap: Bitmap,
    scale: Float,
    offset: Offset,
    screenWidth: Float,
    screenHeight: Float,
    cropLeft: Float,
    cropTop: Float,
    cropSize: Float
): Bitmap {
    val bw = bitmap.width.toFloat()
    val bh = bitmap.height.toFloat()

    val fitScale = minOf(screenWidth / bw, screenHeight / bh)
    val displayedW = bw * fitScale
    val displayedH = bh * fitScale

    val displayedLeft = (screenWidth - displayedW) / 2f
    val displayedTop = (screenHeight - displayedH) / 2f

    val transformedLeft = displayedLeft + offset.x - (displayedW * (scale - 1f) / 2f)
    val transformedTop = displayedTop + offset.y - (displayedH * (scale - 1f) / 2f)
    val currentW = displayedW * scale
    val currentH = displayedH * scale

    val normX = ((cropLeft - transformedLeft) / currentW).coerceIn(0f, 0.99f)
    val normY = ((cropTop - transformedTop) / currentH).coerceIn(0f, 0.99f)
    val normW = (cropSize / currentW).coerceIn(0.01f, 1f - normX)
    val normH = (cropSize / currentH).coerceIn(0.01f, 1f - normY)

    val px = (normX * bw).toInt().coerceIn(0, bitmap.width - 1)
    val py = (normY * bh).toInt().coerceIn(0, bitmap.height - 1)
    val pw = (normW * bw).toInt().coerceIn(1, bitmap.width - px)
    val ph = (normH * bh).toInt().coerceIn(1, bitmap.height - py)

    return Bitmap.createBitmap(bitmap, px, py, pw, ph)
}

@Preview(showBackground = true, name = "Photo Detail - Light")
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Photo Detail - Dark")
@Composable
fun FoodPhotosDetailPreview() {
    AppPreview {
        FoodPhotosDetailScreen(
            title = "Müsli",
            subTitle = "1 volle Schale",
            imagePaths = emptyList(),
            isEditable = true,
            onNavigateUp = {}
        )
    }
}