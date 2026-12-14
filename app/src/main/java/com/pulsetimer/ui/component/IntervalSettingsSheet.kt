package com.pulsetimer.ui.component

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.ui.theme.AppIcons
import com.pulsetimer.ui.theme.INTERVAL_COLOR_BERRY
import com.pulsetimer.ui.theme.INTERVAL_COLOR_GOLD
import com.pulsetimer.ui.theme.INTERVAL_COLOR_MINT
import com.pulsetimer.ui.theme.intervalColor
import com.pulsetimer.ui.theme.intervalColorOptions
import com.pulsetimer.ui.theme.intervalTone
import com.pulsetimer.ui.theme.normalizeIntervalColorHex
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.util.releasePersistedUri
import com.pulsetimer.util.takePersistedUri
import kotlinx.coroutines.delay

/** Высота сегмента внутри трека и пресетов длительности — из макета. */
private val INTERVAL_SEGMENT_HEIGHT = 44.dp
private val INTERVAL_PRESET_HEIGHT = 40.dp

/** Свотч цвета: 52 dp, как в макете `128:1590`. */
private val INTERVAL_SWATCH_SIZE = 52.dp

/** Секции листа: карточка 18 с отступом 16 и зазором 12. */
private val INTERVAL_SECTION_PADDING = 16.dp

/**
 * Тип интервала — производная от цвета, отдельного поля в базе нет.
 *
 * Схему не меняем: выбор сегмента просто выставляет цвет семейства, поэтому
 * старые записи и миграции остаются как были.
 */
private enum class IntervalKind(
    val label: String,
    val colorHex: String
) {
    WORK("Работа", INTERVAL_COLOR_BERRY),
    REST("Отдых", INTERVAL_COLOR_MINT),
    PREPARE("Подготовка", INTERVAL_COLOR_GOLD)
}

/** Тип по цвету: ягода — работа, мята — отдых, золото — подготовка. */
private fun kindOf(colorHex: String): IntervalKind? =
    IntervalKind.entries.firstOrNull { kind ->
        kind.colorHex.equals(normalizeIntervalColorHex(colorHex), ignoreCase = true)
    }

/**
 * Настройки выбранного интервала по макетам `128:1543` и `128:3791`.
 *
 * @param autoSave применять правки сразу, без «Сохранить». Текстовые поля и
 *   степпер пишутся с паузой [SHEET_AUTOSAVE_DEBOUNCE_MILLIS], а закрытие листа
 *   дописывает отложенное. При выключенном флаге правки копятся в черновике:
 *   «Отмена» и закрытие окна в базу не пишут.
 *
 * Название и длительность проверяются: пустое название или значение вне
 * 1…3600 секунд не сохраняются — в черновике кнопка «Сохранить» неактивна, а
 * поле получает рамку 2 dp и подпись 12 Bold; при автосохранении невалидный
 * ввод просто не затирает последнее сохранённое значение.
 *
 * Медиа-файлы получают persistable-доступ сразу, поэтому при отмене разрешение
 * на новый файл освобождается, а сохранённое остаётся.
 */
@Composable
fun IntervalSettingsSheet(
    interval: IntervalEntity,
    autoSave: Boolean,
    onSave: (IntervalEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.pulseColors
    val intervalId = interval.id
    // Последнее сохранённое состояние — база для черновика и освобождения URI.
    val initial = remember(intervalId) {
        // Старый яркий цвет приводим к палитре эталона сразу: иначе ни один
        // свотч в выборе цвета не выглядел бы выбранным.
        interval.copy(
            name = interval.name.trim(),
            colorHex = normalizeIntervalColorHex(interval.colorHex)
        )
    }
    var saved by remember(intervalId) { mutableStateOf(initial) }
    var draft by remember(intervalId) { mutableStateOf(initial) }
    var durationText by remember(intervalId) {
        mutableStateOf(interval.durationSeconds.toString())
    }
    var nameTouched by remember { mutableStateOf(false) }
    var durationTouched by remember { mutableStateOf(false) }

    val seconds = durationText.toIntOrNull()
    val durationValid = seconds != null && seconds in 1..3600
    val nameValid = draft.name.trim().isNotEmpty()
    val canSave = nameValid && durationValid

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!takePersistedUri(context, uri)) {
            Toast.makeText(context, "Не удалось сохранить доступ к изображению", Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        val previous = draft.backgroundValue
        if (previous != saved.backgroundValue) {
            releasePersistedUri(context, previous, keep = uri.toString())
        }
        draft = draft.copy(backgroundType = "CUSTOM_IMAGE", backgroundValue = uri.toString())
    }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!takePersistedUri(context, uri)) {
            Toast.makeText(context, "Не удалось сохранить доступ к видео", Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        val previous = draft.backgroundValue
        if (previous != saved.backgroundValue) {
            releasePersistedUri(context, previous, keep = uri.toString())
        }
        draft = draft.copy(backgroundType = "VIDEO", backgroundValue = uri.toString())
    }
    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!takePersistedUri(context, uri)) {
            Toast.makeText(context, "Не удалось сохранить доступ к аудиофайлу", Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        val previous = draft.audioUri
        if (previous != saved.audioUri) {
            releasePersistedUri(context, previous, keep = uri.toString())
        }
        draft = draft.copy(audioUri = uri.toString())
    }

    /**
     * Черновик, готовый к записи: невалидные название или длительность не
     * затирают последнее сохранённое значение.
     */
    fun cleaned(entity: IntervalEntity): IntervalEntity {
        val parsed = durationText.toIntOrNull()
        val duration = if (parsed != null && parsed in 1..3600) {
            parsed
        } else {
            saved.durationSeconds
        }
        return entity.copy(
            name = entity.name.trim().ifEmpty { saved.name },
            durationSeconds = duration
        )
    }

    /** Записывает чистовик в базу и освобождает заменённые файлы. */
    fun persist(entity: IntervalEntity) {
        val cleaned = cleaned(entity)
        if (cleaned == saved) return
        if (saved.backgroundValue != cleaned.backgroundValue) {
            releasePersistedUri(context, saved.backgroundValue, keep = cleaned.backgroundValue)
        }
        if (saved.audioUri != cleaned.audioUri) {
            releasePersistedUri(context, saved.audioUri, keep = cleaned.audioUri)
        }
        saved = cleaned
        onSave(cleaned)
    }

    /** Возврат к сохранённым URI: выбранный в черновике файл больше не нужен. */
    fun discardDraftUris() {
        if (draft.backgroundValue != saved.backgroundValue) {
            releasePersistedUri(context, draft.backgroundValue, keep = saved.backgroundValue)
        }
        if (draft.audioUri != saved.audioUri) {
            releasePersistedUri(context, draft.audioUri, keep = saved.audioUri)
        }
    }

    /** Закрытие: в автосохранении дописывает отложенную правку, в черновике — отменяет. */
    fun close() {
        if (autoSave) {
            persist(draft)
        } else {
            discardDraftUris()
        }
        onDismiss()
    }

    fun saveDraft() {
        val parsedSeconds = durationText.toIntOrNull()
        if (!nameValid || parsedSeconds == null || parsedSeconds !in 1..3600) return
        persist(draft)
        onDismiss()
    }

    LaunchedEffect(draft, durationText, autoSave) {
        if (!autoSave) return@LaunchedEffect
        delay(SHEET_AUTOSAVE_DEBOUNCE_MILLIS)
        persist(draft)
    }

    PulseTimerModal(
        title = "Настройки интервала",
        onDismiss = ::close,
        footer = {
            if (autoSave) {
                ModalFooter(
                    onCancel = null,
                    onSave = ::close,
                    saveLabel = "Готово"
                )
            } else {
                ModalFooter(
                    onCancel = ::close,
                    onSave = ::saveDraft,
                    saveEnabled = canSave
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PulseSection(
                title = "Тип интервала",
                contentPadding = PaddingValues(INTERVAL_SECTION_PADDING)
            ) {
                TypeSegments(
                    selected = kindOf(draft.colorHex),
                    onSelect = { kind -> draft = draft.copy(colorHex = kind.colorHex) }
                )
            }

            PulseTextField(
                value = draft.name,
                onValueChange = {
                    draft = draft.copy(name = it)
                    nameTouched = true
                },
                label = "Название",
                placeholder = "Например, «Работа»",
                isError = nameTouched && !nameValid,
                errorText = "Укажите название интервала"
            )

            PulseSection(
                title = "Длительность",
                contentPadding = PaddingValues(INTERVAL_SECTION_PADDING)
            ) {
                DurationStepper(
                    value = durationText,
                    isError = durationTouched && !durationValid,
                    onDecrease = {
                        val next = (durationText.toIntOrNull() ?: 10).coerceIn(1, 3600) - 1
                        durationText = next.coerceIn(1, 3600).toString()
                        durationTouched = true
                    },
                    onIncrease = {
                        val next = (durationText.toIntOrNull() ?: 10).coerceIn(1, 3599) + 1
                        durationText = next.coerceIn(1, 3600).toString()
                        durationTouched = true
                    },
                    onValueChange = { raw ->
                        durationText = raw.filter(Char::isDigit).take(4)
                        durationTouched = true
                    }
                )
                if (durationTouched && !durationValid) {
                    Text(
                        text = "Укажите от 1 до 3600 секунд",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                DurationPresets(
                    onSelect = { preset ->
                        durationText = preset.toString()
                        durationTouched = true
                    }
                )
            }

            PulseSection(
                title = "Цвет интервала",
                contentPadding = PaddingValues(INTERVAL_SECTION_PADDING)
            ) {
                ColorSwatches(
                    selectedHex = draft.colorHex,
                    onSelect = { hex -> draft = draft.copy(colorHex = hex) }
                )
            }

            PulseSection(
                title = "Фон и мелодия",
                contentPadding = PaddingValues(INTERVAL_SECTION_PADDING)
            ) {
                PulseMediaRow(
                    title = "Изображение",
                    value = if (draft.backgroundType == "CUSTOM_IMAGE") {
                        "Выбрано"
                    } else {
                        "Из цвета интервала"
                    },
                    actionLabel = if (draft.backgroundType == "CUSTOM_IMAGE") {
                        "Заменить"
                    } else {
                        "Выбрать"
                    },
                    onAction = { imagePicker.launch(arrayOf("image/*")) },
                    onReset = if (draft.backgroundType == "CUSTOM_IMAGE") {
                        {
                            val previous = draft.backgroundValue
                            if (previous != interval.backgroundValue) {
                                releasePersistedUri(context, previous, keep = null)
                            }
                            draft = draft.copy(backgroundType = "COLOR", backgroundValue = "")
                        }
                    } else {
                        null
                    }
                )
                PulseMediaRow(
                    title = "Видеофон",
                    value = if (draft.backgroundType == "VIDEO") "Выбрано" else "Не выбран",
                    actionLabel = if (draft.backgroundType == "VIDEO") "Заменить" else "Выбрать",
                    onAction = { videoPicker.launch(arrayOf("video/*")) },
                    onReset = if (draft.backgroundType == "VIDEO") {
                        {
                            val previous = draft.backgroundValue
                            if (previous != interval.backgroundValue) {
                                releasePersistedUri(context, previous, keep = null)
                            }
                            draft = draft.copy(backgroundType = "COLOR", backgroundValue = "")
                        }
                    } else {
                        null
                    }
                )
                PulseMediaRow(
                    title = "Мелодия",
                    value = if (draft.audioUri == null) "Не выбрана" else "Выбрана",
                    actionLabel = if (draft.audioUri == null) "Выбрать" else "Заменить",
                    onAction = { audioPicker.launch(arrayOf("audio/*")) },
                    onReset = if (draft.audioUri != null) {
                        {
                            val previous = draft.audioUri
                            if (previous != interval.audioUri) {
                                releasePersistedUri(context, previous, keep = null)
                            }
                            draft = draft.copy(audioUri = null)
                        }
                    } else {
                        null
                    }
                )
            }
        }
    }
}

/**
 * Сегменты типа: трек 52 на `inset`, сам сегмент 44 с радиусом 12.
 * Активный сегмент — тинт семейства и рамка 1 dp цветом семейства.
 */
@Composable
private fun TypeSegments(
    selected: IntervalKind?,
    onSelect: (IntervalKind) -> Unit
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(colors.inset)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IntervalKind.entries.forEach { kind ->
            val isActive = kind == selected
            val tone = colors.intervalTone(kind.colorHex)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = INTERVAL_SEGMENT_HEIGHT)
                    .clip(MaterialTheme.shapes.small)
                    .background(if (isActive) tone.container else colors.inset)
                    .border(
                        width = 1.dp,
                        color = if (isActive) tone.content else colors.inset,
                        shape = MaterialTheme.shapes.small
                    )
                    .clickable(role = Role.RadioButton) { onSelect(kind) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = kind.label,
                    style = if (isActive) {
                        MaterialTheme.typography.labelLarge
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = if (isActive) tone.content else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Степпер длительности: «−» 48, поле 56, «+» 48. */
@Composable
private fun DurationStepper(
    value: String,
    isError: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onValueChange: (String) -> Unit
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepperButton(
            icon = AppIcons.Remove,
            description = "Уменьшить на секунду",
            onClick = onDecrease
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .clip(MaterialTheme.shapes.small)
                .background(colors.inset)
                .then(
                    if (isError) {
                        Modifier.border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.error,
                            shape = MaterialTheme.shapes.small
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }
        StepperButton(
            icon = Icons.Default.Add,
            description = "Увеличить на секунду",
            onClick = onIncrease
        )
    }
}

/** Квадратная кнопка степпера 48 с глифом 24. */
@Composable
private fun StepperButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(colors.inset)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = colors.textPrimary,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** Пресеты длительности 40 dp: 10, 20, 30, 45, 60 секунд. */
@Composable
private fun DurationPresets(onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf(10, 20, 30, 45, 60).forEach { preset ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(INTERVAL_PRESET_HEIGHT)
                    .clip(MaterialTheme.shapes.small)
                    .background(colors.inset)
                    .clickable(role = Role.Button) { onSelect(preset) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = preset.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary
                )
            }
        }
    }
}

/**
 * Палитра из четырёх свотчей 52 с подписями 12.
 * Выбранный — рамка 2 dp и галочка в цвете, контрастном семейству.
 */
@Composable
private fun ColorSwatches(
    selectedHex: String,
    onSelect: (String) -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val normalized = normalizeIntervalColorHex(selectedHex)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        intervalColorOptions.forEach { (hex, label) ->
            val isSelected = hex.equals(normalized, ignoreCase = true)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(INTERVAL_SWATCH_SIZE)
                        .clip(CircleShape)
                        .background(colors.intervalColor(hex))
                        .then(
                            if (isSelected) {
                                Modifier.border(
                                    width = 2.dp,
                                    color = colors.textPrimary,
                                    shape = CircleShape
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(role = Role.RadioButton) { onSelect(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Выбран цвет «$label»",
                            tint = colors.onAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) colors.textPrimary else colors.textSecondary
                )
            }
        }
    }
}

/**
 * Строка медиа: название и состояние слева, действия «Заменить/Выбрать» и
 * «Сбросить» текстом справа. Три кнопки во всю ширину больше не нужны.
 */
