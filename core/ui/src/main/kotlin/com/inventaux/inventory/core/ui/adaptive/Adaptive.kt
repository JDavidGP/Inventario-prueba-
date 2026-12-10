package com.inventaux.inventory.core.ui.adaptive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Ancho a partir del cual se usa el diseño de tablet (riel lateral y columnas). */
const val COMPACT_WIDTH_DP = 600

/** Verdadero en teléfonos y en cualquier ventana angosta: menú abajo y contenido en una sola columna. */
@Composable
fun isCompactWidth(): Boolean = LocalConfiguration.current.screenWidthDp < COMPACT_WIDTH_DP

/**
 * Reparte [items] en una fila en pantallas anchas. En pantallas angostas los apila en filas de
 * [compactColumns] elementos. Cada elemento recibe el modificador que le corresponde.
 */
@Composable
fun AdaptiveRow(
    items: List<@Composable (Modifier) -> Unit>,
    modifier: Modifier = Modifier,
    spacing: Dp = 16.dp,
    compactColumns: Int = 1,
) {
    if (isCompactWidth()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing)) {
            items.chunked(compactColumns).forEach { chunk ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    chunk.forEach { it(Modifier.weight(1f)) }
                }
            }
        }
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
            items.forEach { it(Modifier.weight(1f)) }
        }
    }
}
