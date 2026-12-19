package com.pulsetimer.ui.component

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pulsetimer.data.INTERVAL_CARD_ALIGN_CENTER
import com.pulsetimer.data.INTERVAL_CARD_ALIGN_START
import com.pulsetimer.data.INTERVAL_CARD_LAYOUT_CARD
import com.pulsetimer.data.INTERVAL_CARD_STYLE_DEFAULT
import com.pulsetimer.data.INTERVAL_CARD_LAYOUT_STANDARD
import com.pulsetimer.data.INTERVAL_CARD_PALETTE_LEGACY_FLAT
import com.pulsetimer.data.INTERVAL_CARD_PALETTE_LEGACY_GRADIENT
import com.pulsetimer.data.INTERVAL_CARD_PALETTE_NEUTRAL
import com.pulsetimer.data.INTERVAL_CARD_PALETTE_PHASE
import com.pulsetimer.data.INTERVAL_CARD_PALETTE_SOLID
import com.pulsetimer.data.INTERVAL_CARD_TIMER_COMPACT
import com.pulsetimer.data.INTERVAL_CARD_TIMER_LARGE
import com.pulsetimer.data.INTERVAL_CARD_TIMER_MEDIUM
import com.pulsetimer.data.INTERVAL_CARD_TINT_NONE
import com.pulsetimer.data.INTERVAL_CARD_TINT_STRONG
import com.pulsetimer.data.INTERVAL_CARD_TINT_SUBTLE
import com.pulsetimer.data.IntervalCardStyle
import com.pulsetimer.data.IntervalCardStyles
import com.pulsetimer.ui.theme.AppIcons
import com.pulsetimer.ui.theme.INTERVAL_COLOR_BERRY
import com.pulsetimer.ui.theme.INTERVAL_COLOR_GOLD
import com.pulsetimer.ui.theme.INTERVAL_COLOR_MINT
import com.pulsetimer.ui.theme.pulseColors

/**
 * Модальное окно выбора и настройки стиля карточек интервала.
 *
 * Сверху — живой предпросмотр на образцовых данных, ниже — готовые стили,
 * редактор элементов и свои стили. Выбор плитки загружает стиль в черновик,
 * а сохраняется черновик явно: «Применить» сохраняет свой стиль на месте (или
 * выбирает встроенный), «Создать новый» делает копию с новым именем.
 * Встроенные стили не изменяются, поэтому пресеты остаются предсказуемыми.
 */
@Composable
fun IntervalCardStyleModal(
    selectedId: String,
    customStyles: List<IntervalCardStyle>,
    onSelect: (String) -> Unit,
    onSaveCustom: (IntervalCardStyle) -> Unit,
    onDeleteCustom: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val applied = remember(selectedId, customStyles) {
        IntervalCardStyles.find(selectedId, customStyles)
    }
    var draft by remember { mutableStateOf(applied) }
    var draftSource by remember { mutableStateOf(applied) }
    var createDialogOpen by remember { mutableStateOf(false) }
    var renameDialogOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<IntervalCardStyle?>(null) }

    // Сохранённая версия основы: после «Применить» список своих стилей
    // обновляется, и черновик считается несохранённым только при реальных
    // отличиях от сохранённого стиля.
    val sourceStyle = remember(draftSource, customStyles) {
        if (draftSource.builtIn) {
            draftSource
        } else {
            customStyles.firstOrNull { style -> style.id == draftSource.id } ?: draftSource
        }
    }
    // Выбор плитки сразу делает стиль активным: «Применить» нужна только для
    // сохранения правок своего стиля и появляется лишь при изменениях.
    val selectDraft: (IntervalCardStyle) -> Unit = { style ->
        draft = style
        draftSource = style
        onSelect(style.id)
    }
    val openRename: () -> Unit = { renameDialogOpen = true }

    PulseTimerModal(
        title = "Стиль карточек",
        onDismiss = onDismiss,
        footer = {
            ModalFooter(onCancel = null, onSave = onDismiss, saveLabel = "Готово")
        }
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 4.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { StylePreviewCard(draft) }
            item { StyleSectionLabel("Готовые стили") }
            item {
                StyleGrid(
                    styles = IntervalCardStyles.builtIn,
                    selectedId = draftSource.id,
                    onSelect = selectDraft
                )
            }
            item { StyleSectionLabel("Настройка") }
            item { StyleEditor(draft) { updated -> draft = updated } }
            item {
                StyleActions(
                    draft = draft,
                    source = sourceStyle,
                    canCreate = customStyles.size < IntervalCardStyles.MAX_CUSTOM_STYLES,
                    onApply = {
                        if (draft.builtIn) {
                            onSelect(draft.id)
                        } else {
                            onSaveCustom(draft)
                            Toast.makeText(
                                context,
                                "Стиль сохранён",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onCreate = { createDialogOpen = true },
                    onRename = if (draft.builtIn) null else openRename,
                    onReset = { draft = sourceStyle }
                )
            }
            if (customStyles.isNotEmpty()) {
                item { StyleSectionLabel("Мои стили") }
                items(customStyles, key = { style -> style.id }) { style ->
                    CustomStyleRow(
                        style = style,
                        selected = style.id == draftSource.id,
                        onSelect = { selectDraft(style) },
                        onDelete = { pendingDelete = style }
                    )
                }
            }
        }
    }

    if (createDialogOpen) {
        StyleNameDialog(
            title = "Новый стиль",
            message = "Стиль сохранится в настройках и появится в списке.",
            confirmLabel = "Создать",
            initialName = if (draft.builtIn) "Мой стиль" else draft.name,
            onConfirm = { name ->
                val saved = IntervalCardStyles.duplicate(draft, name, customStyles)
                createDialogOpen = false
                onSaveCustom(saved)
                draft = saved
                draftSource = saved
                Toast.makeText(context, "Стиль создан", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { createDialogOpen = false }
        )
    }

    if (renameDialogOpen && !draft.builtIn) {
        StyleNameDialog(
            title = "Переименовать стиль",
            message = "Новое имя применится после нажатия «Применить».",
            confirmLabel = "Переименовать",
            initialName = draft.name,
            onConfirm = { name ->
                renameDialogOpen = false
                draft = draft.copy(name = IntervalCardStyles.sanitizeName(name))
            },
            onDismiss = { renameDialogOpen = false }
        )
    }

    pendingDelete?.let { style ->
        PulseDialog(
            title = "Удалить стиль?",
            message = "«${style.name}» исчезнет из списка. Если он выбран, " +
                "приложение вернётся к «Классике».",
            confirmLabel = "Удалить",
            destructive = true,
            onConfirm = {
                pendingDelete = null
                if (draftSource.id == style.id) {
                    val fallback = IntervalCardStyles.find(
                        INTERVAL_CARD_STYLE_DEFAULT,
                        customStyles
                    )
                    draft = fallback
                    draftSource = fallback
                }
                onDeleteCustom(style.id)
            },
            onDismissRequest = { pendingDelete = null }
        )
    }
}

/** Мини-экран тренировки: шапка, тело карточки, кнопки и подсказка. */
@Composable
private fun StylePreviewCard(style: IntervalCardStyle) {
    val colors = MaterialTheme.pulseColors
    val palette = intervalCardPalette(style, INTERVAL_COLOR_BERRY)
    val sampleIntervals = remember {
        listOf(
            IntervalPreview("Подготовка", 10, INTERVAL_COLOR_GOLD),
            IntervalPreview("Работа", 20, INTERVAL_COLOR_BERRY),
            IntervalPreview("Отдых", 10, INTERVAL_COLOR_MINT),
            IntervalPreview("Работа", 20, INTERVAL_COLOR_BERRY),
            IntervalPreview("Отдых", 10, INTERVAL_COLOR_MINT)
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(MaterialTheme.shapes.large)
            .border(1.dp, colors.border, MaterialTheme.shapes.large)
    ) {
        IntervalCardPaletteBackground(
            style = style,
            phaseColorHex = INTERVAL_COLOR_BERRY,
            animatedBackgrounds = true,
            modifier = Modifier.fillMaxSize()
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PreviewIconButton(
                    icon = Icons.Default.Close,
                    content = palette.topBarIcon
                )
                Text(
                    text = "Табата",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.topBarTitle
                )
                Spacer(Modifier.size(24.dp))
            }
            IntervalCardBody(
                style = style,
                phaseName = "Работа",
                phaseColorHex = INTERVAL_COLOR_BERRY,
                index = 1,
                totalIntervals = 5,
                timeText = "00:20",
                nextIntervalName = "Отдых",
                intervals = sampleIntervals,
                palette = palette,
                mode = IntervalCardRenderMode.PREVIEW,
                compact = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PreviewControl(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    size = 24.dp,
                    container = palette.controlContainer,
                    content = palette.controlContent
                )
                PreviewControl(
                    icon = AppIcons.Pause,
                    size = 32.dp,
                    container = palette.pauseContainer,
                    content = palette.pauseContent
                )
                PreviewControl(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    size = 24.dp,
                    container = palette.controlContainer,
                    content = palette.controlContent
                )
            }
            if (style.showSwipeHint) {
                Text(
                    text = "Свайп влево или вправо — перелистывание",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.hintContent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** Кнопка закрытия в мини-шапке предпросмотра: только крестик, без фона. */
@Composable
private fun PreviewIconButton(
    icon: ImageVector,
    content: Color
) {
    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(14.dp)
        )
    }
}

/** Кнопка управления в мини-предпросмотре: только форма, без действия. */
@Composable
private fun PreviewControl(
    icon: ImageVector,
    size: Dp,
    container: Color,
    content: Color
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

/** Подпись раздела внутри модального окна. */
@Composable
private fun StyleSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.pulseColors.textSecondary
    )
}

/** Сетка готовых стилей по две плитки в ряд. */
@Composable
private fun StyleGrid(
    styles: List<IntervalCardStyle>,
    selectedId: String,
    onSelect: (IntervalCardStyle) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        styles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { style ->
                    StyleTile(
                        style = style,
                        selected = style.id == selectedId,
                        onClick = { onSelect(style) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Плитка стиля: схема элементов, название и галочка выбранного. */
@Composable
private fun StyleTile(
    style: IntervalCardStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val shape = MaterialTheme.shapes.small
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.card)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = shape
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StyleSchematic(style)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = style.name,
                style = if (selected) {
                    MaterialTheme.typography.labelMedium
                } else {
                    MaterialTheme.typography.labelSmall
                },
                color = if (selected) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Схема стиля: полоски и точки вместо полноценного превью. */
@Composable
private fun StyleSchematic(style: IntervalCardStyle) {
    val colors = MaterialTheme.pulseColors
    val shape = MaterialTheme.shapes.small
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .background(colors.inset)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = if (style.alignment == INTERVAL_CARD_ALIGN_START) {
            Alignment.Start
        } else {
            Alignment.CenterHorizontally
        }
    ) {
        if (style.showPhaseName) {
            Box(
                modifier = Modifier
                    .size(width = 24.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.berry)
            )
        }
        if (style.showCounter) {
            Box(
                modifier = Modifier
                    .size(width = 18.dp, height = 3.dp)
                    .clip(CircleShape)
                    .background(colors.border)
            )
        }
        Box(
            modifier = Modifier
                .size(width = 32.dp, height = 8.dp)
                .clip(CircleShape)
                .background(colors.textPrimary)
        )
        if (style.showProgress) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(colors.border)
            )
        }
        if (style.showIntervalList) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(colors.border)
                )
            }
        }
    }
}

/** Редактор элементов выбранного стиля: флаги, размер, выравнивание, фон. */
@Composable
private fun StyleEditor(style: IntervalCardStyle, onChange: (IntervalCardStyle) -> Unit) {
    val colors = MaterialTheme.pulseColors
    PulseSection {
        StyleToggleRow("Название интервала", style.showPhaseName) {
            onChange(style.copy(showPhaseName = it))
        }
        StyleToggleRow("Счётчик интервалов", style.showCounter) {
            onChange(style.copy(showCounter = it))
        }
        StyleToggleRow("Полоса прогресса", style.showProgress) {
            onChange(style.copy(showProgress = it))
        }
        StyleToggleRow("Следующий интервал", style.showNextInterval) {
            onChange(style.copy(showNextInterval = it))
        }
        StyleToggleRow("Список интервалов", style.showIntervalList) {
            onChange(style.copy(showIntervalList = it))
        }
        StyleToggleRow("Подсказка о свайпе", style.showSwipeHint) {
            onChange(style.copy(showSwipeHint = it))
        }
        StyleDivider()
        StyleOptionLabel("Размер таймера")
        PulseSegmented(
            options = listOf(
                INTERVAL_CARD_TIMER_LARGE to "Крупный",
                INTERVAL_CARD_TIMER_MEDIUM to "Средний",
                INTERVAL_CARD_TIMER_COMPACT to "Компактный"
            ),
            selected = style.timerSize,
            onSelect = { onChange(style.copy(timerSize = it)) },
            height = 40.dp,
            activeContainer = colors.accent,
            activeContent = colors.onAccent
        )
        StyleOptionLabel("Выравнивание")
        PulseSegmented(
            options = listOf(
                INTERVAL_CARD_ALIGN_CENTER to "По центру",
                INTERVAL_CARD_ALIGN_START to "Слева"
            ),
            selected = style.alignment,
            onSelect = { onChange(style.copy(alignment = it)) },
            height = 40.dp,
            activeContainer = colors.accent,
            activeContent = colors.onAccent
        )
        StyleOptionLabel("Палитра карточки")
        PaletteGrid(
            selected = style.palette,
            onSelect = { onChange(style.copy(palette = it)) }
        )
        StyleOptionLabel("Сила тинта (палитра «Фаза»)")
        PulseSegmented(
            options = listOf(
                INTERVAL_CARD_TINT_NONE to "Без оттенка",
                INTERVAL_CARD_TINT_SUBTLE to "Мягкий",
                INTERVAL_CARD_TINT_STRONG to "Яркий"
            ),
            selected = style.phaseTint,
            onSelect = { onChange(style.copy(phaseTint = it)) },
            height = 40.dp,
            activeContainer = colors.accent,
            activeContent = colors.onAccent
        )
        StyleDivider()
        StyleToggleRow("Карточка под таймером", style.layout == INTERVAL_CARD_LAYOUT_CARD) {
            onChange(
                style.copy(
                    layout = if (it) INTERVAL_CARD_LAYOUT_CARD else INTERVAL_CARD_LAYOUT_STANDARD
                )
            )
        }
    }
}

/** Строка-переключатель элемента стиля. */
@Composable
private fun StyleToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    PulseRow(
        title = title,
        trailing = {
            PulseSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
    )
}

/** Подпись сегментированного выбора. */
@Composable
private fun StyleOptionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.pulseColors.textSecondary
    )
}

/** Разделитель 1 dp вместо тени. */
@Composable
private fun StyleDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.pulseColors.border)
    )
}

/** Варианты палитры карточки: id и название. */
private val PALETTE_OPTIONS = listOf(
    INTERVAL_CARD_PALETTE_PHASE to "Фаза",
    INTERVAL_CARD_PALETTE_LEGACY_GRADIENT to "Ретро-градиент",
    INTERVAL_CARD_PALETTE_LEGACY_FLAT to "Ретро-плоский",
    INTERVAL_CARD_PALETTE_NEUTRAL to "Нейтральная",
    INTERVAL_CARD_PALETTE_SOLID to "Контрастная"
)

/** Сетка палитр по две плитки в ряд. */
@Composable
private fun PaletteGrid(
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PALETTE_OPTIONS.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (id, label) ->
                    PaletteTile(
                        id = id,
                        label = label,
                        selected = id == selected,
                        onClick = { onSelect(id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (row.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Плитка палитры: цветной свотч, название и галочка выбранной. */
@Composable
private fun PaletteTile(
    id: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val shape = MaterialTheme.shapes.small
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.card)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = shape
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PaletteSwatch(id)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = if (selected) {
                    MaterialTheme.typography.labelMedium
                } else {
                    MaterialTheme.typography.labelSmall
                },
                color = if (selected) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Свотч палитры на образцовом цвете фазы. */
@Composable
private fun PaletteSwatch(id: String) {
    val colors = MaterialTheme.pulseColors
    val shape = MaterialTheme.shapes.small
    val phase = colors.berry
    when (id) {
        INTERVAL_CARD_PALETTE_LEGACY_GRADIENT -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        0f to phase,
                        0.18f to phase,
                        0.52f to colors.screenBackground,
                        1f to colors.screenBackground
                    )
                )
        )
        INTERVAL_CARD_PALETTE_LEGACY_FLAT -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(shape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.55f)
                    .background(phase)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.45f)
                    .background(colors.screenBackground)
            )
        }
        INTERVAL_CARD_PALETTE_NEUTRAL -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(shape)
                .background(colors.screenBackground)
        )
        INTERVAL_CARD_PALETTE_SOLID -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(shape)
                .background(phase)
        )
        else -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(shape)
                .background(colors.screenBackground)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(phase.copy(alpha = 0.12f))
            )
        }
    }
}

/**
 * Кнопки конструктора: «Применить» появляется только при изменениях своего
 * стиля и сохраняет его на месте, «Создать новый» делает копию с именем,
 * «Переименовать» меняет имя своего стиля в черновике.
 */
@Composable
private fun StyleActions(
    draft: IntervalCardStyle,
    source: IntervalCardStyle,
    canCreate: Boolean,
    onApply: () -> Unit,
    onCreate: () -> Unit,
    onRename: (() -> Unit)?,
    onReset: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val dirty = draft != source
    // Встроенный стиль менять нельзя: кнопка нужна только для правок своего
    // стиля и исчезает, как только черновик совпал с сохранённой версией.
    val canApply = dirty && !draft.builtIn
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (canApply) {
            PulsePrimaryButton(
                text = "Применить",
                onClick = onApply,
                modifier = Modifier.fillMaxWidth(),
                height = 52.dp
            )
        }
        PulseOutlinedButton(
            text = "Создать новый",
            onClick = onCreate,
            enabled = canCreate,
            modifier = Modifier.fillMaxWidth(),
            height = 52.dp
        )
        if (draft.builtIn && dirty) {
            Text(
                text = "Встроенный стиль изменить нельзя — сохраните копию кнопкой «Создать новый».",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        if (!canCreate) {
            Text(
                text = "Достигнут лимит своих стилей (${IntervalCardStyles.MAX_CUSTOM_STYLES}).",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        if (onRename != null) {
            PulseTextButton(
                text = "Переименовать",
                onClick = onRename,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (dirty) {
            PulseTextButton(
                text = "Сбросить настройки",
                onClick = onReset,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Строка своего стиля: выбор и удаление. */
@Composable
private fun CustomStyleRow(
    style: IntervalCardStyle,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(if (selected) colors.purpleContainer else colors.card)
            .clickable(role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = style.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) colors.purpleOnContainer else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Свой стиль",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button, onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "Удалить стиль",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Диалог имени стиля: создание копии или переименование черновика. */
@Composable
private fun StyleNameDialog(
    title: String,
    message: String,
    confirmLabel: String,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    PulseDialog(
        title = title,
        message = message,
        confirmLabel = confirmLabel,
        onConfirm = { onConfirm(name) },
        onDismissRequest = onDismiss,
        content = {
            PulseTextField(
                value = name,
                onValueChange = { value ->
                    name = value.take(IntervalCardStyles.MAX_NAME_LENGTH)
                },
                label = "Название",
                placeholder = "Например, «Мой фокус»"
            )
        }
    )
}
