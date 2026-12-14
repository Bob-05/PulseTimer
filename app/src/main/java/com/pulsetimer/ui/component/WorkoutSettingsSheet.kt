package com.pulsetimer.ui.component

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulsetimer.data.entity.TemplateEntity
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.theme.resolveIconKey
import com.pulsetimer.ui.util.areSegmentsTwoRows
import com.pulsetimer.util.releasePersistedUri
import com.pulsetimer.util.takePersistedUri
import kotlinx.coroutines.delay

/** Секции листа: карточка 18 с отступом 16 и зазором 12. */
private val WORKOUT_SECTION_PADDING = 16.dp

/** Сегменты вибрации: трек 48, сам сегмент 40. */
private val WORKOUT_SEGMENT_HEIGHT = 40.dp

/**
 * Профили вибрации тренировки: значение — `vibrationPatternId` в сущности.
 * Подписи короткие, как в макете `128:1344`: они должны влезать в сегмент.
 */
private val VIBRATION_PROFILES = listOf(
    0 to "Выкл",
    1 to "Стандарт",
    2 to "Интенсив",
    3 to "Нарастающая"
)

/**
 * Настройки тренировки по макетам `128:1189` / `128:1366`: сетка значков,
 * название и описание, оформление строками «Заменить/Сбросить» и вибро-рисунок
 * сегментами. Блока «Порядок карточек» здесь больше нет — порядок задаётся
 * перетаскиванием карточек на главном экране.
 *
 * @param autoSave применять правки сразу, без «Сохранить». Текстовые поля
 *   пишутся с паузой [SHEET_AUTOSAVE_DEBOUNCE_MILLIS], чтобы набор названия не
 *   давал UPDATE на каждую букву; закрытие листа дописывает отложенное. При
 *   выключенном флаге правки копятся в черновике: «Отмена» и закрытие окна в
 *   базу не пишут.
 *
 * Файлы получают persistable-доступ сразу, поэтому при отмене разрешение на
 * новый файл освобождается, а сохранённое остаётся.
 */
@Composable
fun WorkoutSettingsSheet(
    template: TemplateEntity,
    autoSave: Boolean,
    onSave: (TemplateEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val templateId = template.id
    // Последнее сохранённое состояние — база для черновика и освобождения URI.
    var saved by remember(templateId) { mutableStateOf(template) }
    var draft by remember(templateId) { mutableStateOf(template) }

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

    /** Черновик, готовый к записи: пустое название не затирает сохранённое. */
    fun cleaned(entity: TemplateEntity): TemplateEntity = entity.copy(
        name = entity.name.trim().ifEmpty { saved.name },
        description = entity.description.trim()
    )

    /** Записывает чистовик в базу и освобождает заменённые файлы. */
    fun persist(entity: TemplateEntity) {
        val cleaned = cleaned(entity)
        if (cleaned == saved) return
        // Исходные файлы, которые заменили или сбросили, больше не нужны.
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
        persist(draft)
        onDismiss()
    }

    LaunchedEffect(draft, autoSave) {
        if (!autoSave) return@LaunchedEffect
        delay(SHEET_AUTOSAVE_DEBOUNCE_MILLIS)
        persist(draft)
    }

    PulseTimerModal(
        title = "Настройки тренировки",
        onDismiss = ::close,
        footer = {
            if (autoSave) {
                ModalFooter(
                    onCancel = null,
                    onSave = ::close,
                    saveLabel = "Готово"
                )
            } else {
                ModalFooter(onCancel = ::close, onSave = ::saveDraft)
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
                title = "Значок",
                contentPadding = PaddingValues(WORKOUT_SECTION_PADDING)
            ) {
                WorkoutIconGrid(
                    selectedKey = resolveIconKey(draft.iconKey, draft.iconEmoji),
                    onSelect = { key -> draft = draft.copy(iconKey = key) }
                )
            }

            PulseTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                label = "Название",
                placeholder = "Например, «Круговая»"
            )

            PulseTextField(
                value = draft.description,
                onValueChange = { draft = draft.copy(description = it) },
                label = "Описание",
                placeholder = "Что это за тренировка",
                singleLine = false,
                minLines = 2,
                maxLines = 4
            )

            PulseSection(
                title = "Оформление",
                contentPadding = PaddingValues(WORKOUT_SECTION_PADDING)
            ) {
                PulseMediaRow(
                    title = "Изображение",
                    value = if (draft.backgroundType == "CUSTOM_IMAGE") {
                        "Выбрано"
                    } else {
                        "Не выбрано"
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
                            if (previous != template.backgroundValue) {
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
                            if (previous != template.backgroundValue) {
                                releasePersistedUri(context, previous, keep = null)
                            }
                            draft = draft.copy(backgroundType = "COLOR", backgroundValue = "")
                        }
                    } else {
                        null
                    }
                )
            }

            PulseSection(
                title = "Музыка тренировки",
                contentPadding = PaddingValues(WORKOUT_SECTION_PADDING)
            ) {
                PulseMediaRow(
                    title = "Мелодия",
                    value = if (draft.audioUri == null) "Не выбрана" else "Выбрана",
                    actionLabel = if (draft.audioUri == null) "Выбрать" else "Заменить",
                    onAction = { audioPicker.launch(arrayOf("audio/*")) },
                    onReset = if (draft.audioUri != null) {
                        {
                            val previous = draft.audioUri
                            if (previous != template.audioUri) {
                                releasePersistedUri(context, previous, keep = null)
                            }
                            draft = draft.copy(audioUri = null)
                        }
                    } else {
                        null
                    }
                )
            }

            PulseSection(
                title = "Вибро-рисунок тренировки",
                contentPadding = PaddingValues(WORKOUT_SECTION_PADDING)
            ) {
                VibrationSegments(
                    selected = draft.vibrationPatternId,
                    onSelect = { patternId ->
                        draft = draft.copy(vibrationPatternId = patternId)
                    }
                )
            }
        }
    }
}

/**
 * Сегменты вибрации: трек на `inset`, активный сегмент — заливка `accent`
 * с текстом `onAccent`, как в макете `128:1344`.
 *
 * На узком листе четыре подписи не помещаются в ряд: «Нарастающая» усекалась
 * до «Нарастаю…», поэтому трек раскладывается двумя рядами по два.
 */
@Composable
private fun VibrationSegments(
    selected: Int,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.pulseColors
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val twoRows = areSegmentsTwoRows(maxWidth.value)
        if (twoRows) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(colors.inset)
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VIBRATION_PROFILES.chunked(2).forEach { rowProfiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowProfiles.forEach { (patternId, label) ->
                            VibrationSegment(
                                label = label,
                                active = patternId == selected,
                                onClick = { onSelect(patternId) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(colors.inset)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VIBRATION_PROFILES.forEach { (patternId, label) ->
                    VibrationSegment(
                        label = label,
                        active = patternId == selected,
                        onClick = { onSelect(patternId) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** Сегмент трека: 40 dp, радиус 12, подпись в одну строку. */
@Composable
private fun VibrationSegment(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Box(
        modifier = modifier
            .height(WORKOUT_SEGMENT_HEIGHT)
            .clip(MaterialTheme.shapes.small)
            .background(if (active) colors.accent else colors.inset)
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = if (active) {
                MaterialTheme.typography.labelLarge
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = if (active) colors.onAccent else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
