package com.pulsetimer.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.theme.WorkoutIcons
import com.pulsetimer.ui.theme.familyColor
import com.pulsetimer.ui.theme.familyContainer
import com.pulsetimer.ui.theme.familyOnContainer
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.theme.workoutIconLabel

/** Плитка значка: 56 dp, радиус 12; выбранная — рамка 2 dp цвета семейства. */
private val ICON_TILE_SIZE = 56.dp

/** Зазор между плитками — 8 dp, как в макете `128:1202`. */
private val ICON_TILE_GAP = 8.dp

/** Восемь плиток в ряд — из макета `128:1202`. */
private const val ICON_TILES_PER_ROW = 8

/**
 * Сетка значков тренировки: десять плиток 56 dp, восемь в ряд.
 *
 * Заменяет прежнюю ленту эмодзи: значок — цвет семейства на мягком тинте того
 * же семейства, выбранный обведён рамкой 2 dp. Под сеткой — подпись
 * «Выбрано: …», чтобы выбор читался и без цвета.
 */
@Composable
fun WorkoutIconGrid(
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(ICON_TILE_GAP)
        ) {
            WorkoutIcons.keys.chunked(ICON_TILES_PER_ROW).forEach { rowKeys ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ICON_TILE_GAP)
                ) {
                    rowKeys.forEach { key ->
                        WorkoutIconTile(
                            key = key,
                            selected = key == selectedKey,
                            onSelect = onSelect
                        )
                    }
                }
            }
        }
        Text(
            text = "Выбрано: ${workoutIconLabel(selectedKey)}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

/**
 * Плитка значка: 56 dp, тинт семейства, выбранная — рамка 2 dp и глиф
 * `familyColor`. Раскладку задаёт [WorkoutIconGrid] рядами по восемь.
 */
@Composable
private fun WorkoutIconTile(
    key: String,
    selected: Boolean,
    onSelect: (String) -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val family = WorkoutIcons.familyOf(key)
    Box(
        modifier = Modifier
            .size(ICON_TILE_SIZE)
            .clip(MaterialTheme.shapes.small)
            .background(colors.familyContainer(family))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) {
                    colors.familyOnContainer(family)
                } else {
                    colors.familyContainer(family)
                },
                shape = MaterialTheme.shapes.small
            )
            .clickable(role = Role.RadioButton) { onSelect(key) },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = WorkoutIcons.vector(key),
            contentDescription = workoutIconLabel(key),
            tint = colors.familyColor(family),
            modifier = Modifier.size(24.dp)
        )
    }
}

