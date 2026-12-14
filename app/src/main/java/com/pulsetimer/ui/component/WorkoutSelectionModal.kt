package com.pulsetimer.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.theme.WorkoutIcons
import com.pulsetimer.ui.theme.familyColor
import com.pulsetimer.ui.theme.familyContainer
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.theme.resolveIconKey
import com.pulsetimer.ui.theme.workoutIconLabel

/** Размер плитки значка в строке выбора тренировки. */
private val WORKOUT_ROW_ICON_TILE_SIZE = 40.dp

/** Размер глифа внутри плитки. */
private val WORKOUT_ROW_ICON_SIZE = 20.dp

/** Минимальная высота строки выбора — тап-зона не меньше 48 dp. */
private val WORKOUT_ROW_MIN_HEIGHT = 56.dp

/** Диаметр индикатора выбора. */
private val SELECTION_DOT_SIZE = 24.dp

/**
 * Строка выбора тренировки: заголовок, подпись и значок.
 *
 * @property iconKey ключ значка из набора тренировок; неизвестный переводится
 *   в ближайший через `resolveIconKey`.
 * @property iconEmoji эмодзи для старых записей, где ключ ещё не заполнен.
 */
data class WorkoutSelectionItem(
    val title: String,
    val subtitle: String,
    val iconKey: String? = null,
    val iconEmoji: String? = null
)

/**
 * Модальное окно выборочного экспорта и импорта тренировок.
 *
 * Список с отмеченными строками: по умолчанию отмечено всё, «Снять все» и
 * «Выбрать все» снимают выбор одним тапом, а основная кнопка неактивна, пока
 * ничего не выбрано. Выбор живёт внутри окна: экран получает готовый набор
 * индексов только по подтверждению, поэтому случайное закрытие не меняет
 * ничего.
 *
 * @param title заголовок окна.
 * @param items строки для выбора в порядке показа.
 * @param confirmLabel подпись основной кнопки — «Экспортировать» или
 *   «Импортировать».
 * @param onConfirm индексы отмеченных строк в [items].
 * @param onDismiss закрытие без действия: крестик, затемнение, системный «Назад».
 * @param notice дополнительная подсказка над списком (например, о медиафайлах).
 */
@Composable
fun WorkoutSelectionModal(
    title: String,
    items: List<WorkoutSelectionItem>,
    confirmLabel: String,
    onConfirm: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
    notice: String? = null
) {
    val colors = MaterialTheme.pulseColors
    var selected by remember { mutableStateOf(items.indices.toSet()) }
    // Индексы за пределами списка отбрасываем: пока окно открыто, список
    // может прийти заново из базы и стать короче.
    val selectedValid = selected.filterTo(mutableSetOf()) { index -> index in items.indices }
    val allSelected = items.isNotEmpty() && selectedValid.size == items.size

    PulseTimerModal(
        title = title,
        onDismiss = onDismiss,
        footer = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PulseTextButton(text = "Отмена", onClick = onDismiss)
                PulsePrimaryButton(
                    text = confirmLabel,
                    onClick = { onConfirm(selectedValid.toSet()) },
                    enabled = selectedValid.isNotEmpty(),
                    height = 52.dp
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Выбрано ${selectedValid.size} из ${items.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                SelectionAction(
                    text = if (allSelected) "Снять все" else "Выбрать все",
                    onClick = {
                        selected = if (allSelected) emptySet() else items.indices.toSet()
                    }
                )
            }

            notice?.let { text ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(colors.inset)
                        .padding(16.dp)
                ) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(items = items, key = { index, _ -> index }) { index, item ->
                    WorkoutSelectionRow(
                        item = item,
                        selected = index in selectedValid,
                        onCheckedChange = { checked ->
                            selected = if (checked) {
                                selectedValid + index
                            } else {
                                selectedValid - index
                            }
                        }
                    )
                }
            }
        }
    }
}

/** Строка списка: плитка значка, название с подписью и индикатор выбора. */
@Composable
private fun WorkoutSelectionRow(
    item: WorkoutSelectionItem,
    selected: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val iconKey = resolveIconKey(item.iconKey, item.iconEmoji)
    val family = WorkoutIcons.familyOf(iconKey)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = WORKOUT_ROW_MIN_HEIGHT)
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) colors.card else colors.inset)
            .toggleable(
                value = selected,
                role = Role.Checkbox,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(WORKOUT_ROW_ICON_TILE_SIZE)
                .clip(MaterialTheme.shapes.small)
                .background(colors.familyContainer(family)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = WorkoutIcons.vector(iconKey),
                contentDescription = workoutIconLabel(iconKey),
                tint = colors.familyColor(family),
                modifier = Modifier.size(WORKOUT_ROW_ICON_SIZE)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        SelectionIndicator(selected = selected)
    }
}

/** Круглый индикатор: заливка акцентом с галочкой или пустая обводка. */
@Composable
private fun SelectionIndicator(selected: Boolean) {
    val colors = MaterialTheme.pulseColors
    Box(
        modifier = Modifier
            .size(SELECTION_DOT_SIZE)
            .clip(CircleShape)
            .background(if (selected) colors.accent else Color.Transparent)
            .border(
                width = if (selected) 0.dp else 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Текстовая кнопка «Выбрать все / Снять все» с тап-зоной 48 dp. */
@Composable
private fun SelectionAction(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.pulseColors.accent
        )
    }
}
