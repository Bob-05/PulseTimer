package com.pulsetimer.ui.component

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pulsetimer.data.entity.TemplateEntity
import com.pulsetimer.ui.screen.WorkoutEmojiPicker
import com.pulsetimer.util.releasePersistedUri
import com.pulsetimer.util.takePersistedUri

/**
 * Настройки выбранной тренировки.
 *
 * Все правки копятся в черновике: «Отмена», тап по затемнению и системный
 * «Назад» закрывают окно без записи в базу. Выбранные файлы получают
 * persistable-доступ сразу (иначе превью не прочитает URI), поэтому при отмене
 * разрешение на новый файл освобождается, а исходное остаётся.
 *
 * @param onMoveUp/onMoveDown необязательны: в редакторе тренировка одна и
 *   двигать её по списку нечего, а на главном экране порядок карточек меняется
 *   именно здесь — стрелки из карточки переехали в это окно.
 */
@Composable
fun WorkoutSettingsSheet(
    template: TemplateEntity,
    onSave: (TemplateEntity) -> Unit,
    onDismiss: () -> Unit,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var draft by remember(template.id) { mutableStateOf(template) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!takePersistedUri(context, uri)) {
            Toast.makeText(context, "Не удалось сохранить доступ к изображению", Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        val previous = draft.backgroundValue
        if (previous != template.backgroundValue) {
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
        if (previous != template.backgroundValue) {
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
        if (previous != template.audioUri) {
            releasePersistedUri(context, previous, keep = uri.toString())
        }
        draft = draft.copy(audioUri = uri.toString())
    }

    /**
     * Возврат к исходным URI: новый файл, выбранный в черновике, больше не
     * нужен. Исходный URI не трогаем — он всё ещё лежит в базе.
     */
    fun discardDraftUris() {
        if (draft.backgroundValue != template.backgroundValue) {
            releasePersistedUri(context, draft.backgroundValue, keep = template.backgroundValue)
        }
        if (draft.audioUri != template.audioUri) {
            releasePersistedUri(context, draft.audioUri, keep = template.audioUri)
        }
    }

    fun cancel() {
        discardDraftUris()
        onDismiss()
    }

    fun save() {
        val cleaned = draft.copy(
            name = draft.name.trim().ifEmpty { template.name },
            description = draft.description.trim()
        )
        // Исходные файлы, которые заменили или сбросили, больше не нужны.
        if (cleaned.backgroundValue != template.backgroundValue) {
            releasePersistedUri(context, template.backgroundValue, keep = cleaned.backgroundValue)
        }
        if (cleaned.audioUri != template.audioUri) {
            releasePersistedUri(context, template.audioUri, keep = cleaned.audioUri)
        }
        onSave(cleaned)
    }

    PulseTimerModal(
        title = "Настройки тренировки",
        onDismiss = ::cancel,
        footer = {
            ModalFooter(onCancel = ::cancel, onSave = ::save)
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionLabel("Значок")
            WorkoutEmojiPicker(
                selected = draft.iconEmoji,
                onSelect = { emoji -> draft = draft.copy(iconEmoji = emoji) },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it) },
                label = { Text("Название тренировки") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.description,
                onValueChange = { draft = draft.copy(description = it) },
                label = { Text("Описание") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )


            SectionLabel("Оформление")
            OutlinedButton(
                onClick = { imagePicker.launch(arrayOf("image/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (draft.backgroundType == "CUSTOM_IMAGE") {
                        "Заменить изображение"
                    } else {
                        "Выбрать изображение"
                    }
                )
            }
            OutlinedButton(
                onClick = { videoPicker.launch(arrayOf("video/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (draft.backgroundType == "VIDEO") {
                        "Заменить видеофон"
                    } else {
                        "Выбрать видеофон"
                    }
                )
            }
            if (draft.backgroundType != "COLOR") {
                TextButton(
                    onClick = {
                        // Новый файл, выбранный в черновике, при сбросе больше
                        // не нужен — возвращаем разрешение сразу, иначе оно
                        // утечёт, если пользователь затем нажмёт «Отмена».
                        val previous = draft.backgroundValue
                        if (previous != template.backgroundValue) {
                            releasePersistedUri(context, previous, keep = null)
                        }
                        draft = draft.copy(backgroundType = "COLOR", backgroundValue = "")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Сбросить фон")
                }
            }

            SectionLabel("Музыка тренировки")
            OutlinedButton(
                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (draft.audioUri == null) "Добавить мелодию" else "Заменить мелодию")
            }
            if (draft.audioUri != null) {
                TextButton(
                    onClick = {
                        val previous = draft.audioUri
                        if (previous != template.audioUri) {
                            releasePersistedUri(context, previous, keep = null)
                        }
                        draft = draft.copy(audioUri = null)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Удалить мелодию")
                }
            }


            SectionLabel("Сигнал")
            VibrationPatternChoices(
                selected = draft.vibrationPatternId,
                onSelect = { patternId -> draft = draft.copy(vibrationPatternId = patternId) }
            )

            if (onMoveUp != null && onMoveDown != null) {
                SectionLabel("Порядок")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onMoveUp,
                        enabled = canMoveUp,
                        modifier = Modifier.weight(1f)
                    ) { Text("Выше") }
                    OutlinedButton(
                        onClick = onMoveDown,
                        enabled = canMoveDown,
                        modifier = Modifier.weight(1f)
                    ) { Text("Ниже") }
                }
            }
        }
    }
}

/** Заголовок раздела внутри модального окна. */
@Composable
internal fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary
    )
}

/**
 * Выбор сигнала вибрации: 0 — выключена, 1 — стандартная, 2 — интенсивная,
 * 3 — нарастающая. Подписи и значения совпадают с `vibrationPatternId`
 * в сущностях, поэтому отдельного маппинга нет.
 */
@Composable
internal fun VibrationPatternChoices(
    selected: Int,
    onSelect: (Int) -> Unit
) {
    listOf(
        0 to "Выключена",
        1 to "Стандартная",
        2 to "Интенсивная",
        3 to "Нарастающая"
    ).forEach { (patternId, label) ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable { onSelect(patternId) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected == patternId,
                onClick = { onSelect(patternId) }
            )
            Text(label, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
