package com.ventaclara.app.feature.catalog

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.ventaclara.app.R
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import com.ventaclara.core.domain.catalog.PageRect
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Página del catálogo con el recuadro de la foto: se arrastran las esquinas
 * para ajustarlo o el centro para moverlo. También sirve para ver la página
 * original (CAT-08).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogCropScreen(onBack: () -> Unit, viewModel: CatalogCropViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.crop_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.navigate_back)) } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(horizontal = 16.dp).padding(bottom = 16.dp).fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.crop_help), style = MaterialTheme.typography.bodyMedium)
            val catalog = state.catalog
            val crop = state.crop
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    state.failed -> Text(stringResource(R.string.crop_error), style = MaterialTheme.typography.bodyLarge)
                    state.pageImage == null || catalog == null || crop == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.crop_loading), Modifier.padding(top = 8.dp))
                    }
                    else -> CropArea(
                        image = state.pageImage!!, pageWidth = catalog.pageWidth, pageHeight = catalog.pageHeight,
                        crop = crop, onCrop = viewModel::setCrop,
                    )
                }
            }
            Button(
                onClick = { viewModel.save(onBack) },
                enabled = !state.saving && state.pageImage != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.crop_save)) }
        }
    }
}

private enum class Handle { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, MOVE }

@Composable
private fun CropArea(image: String, pageWidth: Float, pageHeight: Float, crop: PageRect, onCrop: (PageRect) -> Unit) {
    val accent = Tone.PLUM.colors().accent
    val current by rememberUpdatedState(crop)
    val handleRadius = with(LocalDensity.current) { 28.dp.toPx() }
    val description = stringResource(R.string.crop_area)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(pageWidth / pageHeight, matchHeightConstraintsFirst = maxWidth / maxHeight > pageWidth / pageHeight)) {
            AsyncImage(
                model = File(image), contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().background(Color.White),
            )
            var handle by remember { mutableStateOf<Handle?>(null) }
            Canvas(
                Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = description }
                    .pointerInput(pageWidth, pageHeight) {
                        detectDragGestures(
                            onDragStart = { start ->
                                val s = size.width / pageWidth
                                val r = current
                                val corners = mapOf(
                                    Handle.TOP_LEFT to Offset(r.x0 * s, r.top * s),
                                    Handle.TOP_RIGHT to Offset(r.x1 * s, r.top * s),
                                    Handle.BOTTOM_LEFT to Offset(r.x0 * s, r.bottom * s),
                                    Handle.BOTTOM_RIGHT to Offset(r.x1 * s, r.bottom * s),
                                )
                                val nearest = corners.minBy { hypot(it.value.x - start.x, it.value.y - start.y) }
                                handle = if (hypot(nearest.value.x - start.x, nearest.value.y - start.y) < handleRadius * 1.5f) nearest.key else Handle.MOVE
                            },
                            onDragEnd = { handle = null },
                            onDrag = { change, drag ->
                                change.consume()
                                val s = size.width / pageWidth
                                val dx = drag.x / s
                                val dy = drag.y / s
                                val r = current
                                val next = when (handle) {
                                    Handle.TOP_LEFT -> r.copy(x0 = r.x0 + dx, top = r.top + dy)
                                    Handle.TOP_RIGHT -> r.copy(x1 = r.x1 + dx, top = r.top + dy)
                                    Handle.BOTTOM_LEFT -> r.copy(x0 = r.x0 + dx, bottom = r.bottom + dy)
                                    Handle.BOTTOM_RIGHT -> r.copy(x1 = r.x1 + dx, bottom = r.bottom + dy)
                                    Handle.MOVE, null -> {
                                        val mx = dx.coerceIn(-r.x0, pageWidth - r.x1)
                                        val my = dy.coerceIn(-r.top, pageHeight - r.bottom)
                                        PageRect(r.x0 + mx, r.top + my, r.x1 + mx, r.bottom + my)
                                    }
                                }
                                if (abs(next.width) >= 8f && abs(next.height) >= 8f) onCrop(next.normalized(pageWidth, pageHeight, 8f))
                            },
                        )
                    },
            ) {
                val s = size.width / pageWidth
                val left = crop.x0 * s
                val top = crop.top * s
                val right = crop.x1 * s
                val bottom = crop.bottom * s
                val shade = Color.Black.copy(alpha = 0.45f)
                // Oscurece fuera del recuadro.
                drawRect(shade, Offset.Zero, Size(size.width, top))
                drawRect(shade, Offset(0f, bottom), Size(size.width, size.height - bottom))
                drawRect(shade, Offset(0f, top), Size(left, bottom - top))
                drawRect(shade, Offset(right, top), Size(size.width - right, bottom - top))
                drawRect(accent, Offset(left, top), Size(right - left, bottom - top), style = Stroke(3.dp.toPx()))
                listOf(Offset(left, top), Offset(right, top), Offset(left, bottom), Offset(right, bottom)).forEach {
                    drawCircle(Color.White, 11.dp.toPx(), it)
                    drawCircle(accent, 8.dp.toPx(), it)
                }
            }
        }
    }
}
