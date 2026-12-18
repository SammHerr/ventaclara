package com.ventaclara.app.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import com.ventaclara.core.designsystem.theme.Tone
import com.ventaclara.core.designsystem.theme.colors
import java.io.File

/**
 * Foto del producto guardada en el almacenamiento privado de la app.
 * Sin foto muestra un ícono de joya sobre fondo lavanda.
 */
@Composable
fun ProductPhoto(photoPath: String?, contentDescription: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val file = remember(photoPath) { photoPath?.let { File(context.filesDir, it) } }
    val tone = Tone.LAVENDER.colors()
    Box(
        modifier = modifier.clip(MaterialTheme.shapes.medium).background(tone.container),
        contentAlignment = Alignment.Center,
    ) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                Icons.Outlined.Diamond,
                contentDescription = null,
                tint = tone.accent,
                modifier = Modifier.fillMaxSize(0.42f),
            )
        }
    }
}

