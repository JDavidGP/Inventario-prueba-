package com.inventaux.inventory.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Primary = Color(0xFF1B5E7A)
private val Secondary = Color(0xFF4F7A28)

private val LightColors = lightColorScheme(primary = Primary, secondary = Secondary)
private val DarkColors = darkColorScheme(primary = Color(0xFF8CCDEB), secondary = Color(0xFFB3D88A))

/** Tema Material 3 de la app. Los componentes táctiles para tablet se añaden aquí. */
@Composable
fun InventoryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
