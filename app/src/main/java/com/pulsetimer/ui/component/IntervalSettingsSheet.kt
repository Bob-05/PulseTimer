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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.ui.theme.intervalColor
import com.pulsetimer.ui.theme.intervalColorOptions
import com.pulsetimer.ui.theme.normalizeIntervalColorHex
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.util.releasePersistedUri
import com.pulsetimer.util.takePersistedUri

/**
 * Настройки выбранного интервала.
 *
 * Как и настройки тренировки, всё копится в черновике: «Отмена» и закрытие
 * окна не пишут в базу. Медиа-файлы получают persistable-доступ сразу, поэтому
 * при отмене разрешение на новый файл освобождается.
 *
 * Название, длительность и цвет проверяются до сохранения: пустое название
 * или значение вне 1..3600 секунд не сохраняются, кнопка «Сохранить» неактивна.
 */
@Composable
fun IntervalSettingsSheet(
    interval: IntervalEntity,
    onSave: (IntervalEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.pulseColors
    var draft by remember(interval.id) {
        // Старый яркий цвет приводим к палитре эталона сразу: иначе ни один
        // кружок в выборе цвета не выглядел бы выбранным.
        mutableStateOf(interval.copy(colorHex = normalizeIntervalColorHex(interval.colorHex)))
    }
    var durationText by remember(interval.id) {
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
        if (previous != interval.backgroundValue) {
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
        if (previous != interval.backgroundValue) {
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
        if (previous != interval.audioUri) {
            releasePersistedUri(context, previous, keep = uri.toString())
        }
        draft = draft.copy(audioUri = uri.toString())
    }

    fun discardDraftUris() {
        if (draft.backgroundValue != interval.backgroundValue) {
            releasePersistedUri(context, draft.backgroundValue, keep = interval.backgroundValue)
        }
        if (draft.audioUri != interval.audioUri) {
            releasePersistedUri(context, draft.audioUri, keep = interval.audioUri)
        }
    }

    fun cancel() {
        discardDraftUris()
        onDismiss()
    }

    fun save() {
        val parsedSeconds = durationText.toIntOrNull()
        if (!nameValid || parsedSeconds == null || parsedSeconds !in 1..3600) return
        val cleaned = draft.copy(
            name = draft.name.trim(),
            durationSeconds = parsedSeconds
        )
        if (cleaned.backgroundValue != interval.backgroundValue) {
            releasePersistedUri(context, interval.backgroundValue, keep = cleaned.backgroundValue)
        }
        if (cleaned.audioUri != interval.audioUri) {
            releasePersistedUri(context, interval.audioUri, keep = cleaned.audioUri)
        }
        onSave(cleaned)
    }

    PulseTimerModal(
        title = "Настройки интервала",
        onDismiss = ::cancel,
        footer = {
            ModalFooter(
                onCancel = ::cancel,
                onSave = ::save,
                saveEnabled = canSave
            )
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
            OutlinedTextField(
                value = draft.name,
                onValueChange = {
                    draft = draft.copy(name = it)
                    nameTouched = true
                },
                label = { Text("Название") },
                isError = nameTouched && !nameValid,
                supportingText = if (nameTouched && !nameValid) {
                    { Text("Укажите название интервала") }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )


            SectionLabel("Длительность")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val next = (durationText.toIntOrNull() ?: 10).coerceIn(1, 3600) - 1
                        durationText = next.coerceIn(1, 3600).toString()
                        durationTouched = true
                    },
                    modifier = Modifier.size(48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Уменьшить на секунду")
                }
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { raw ->
                        durationText = raw.filter(Char::isDigit).take(4)
                        durationTouched = true
                    },
                    label = { Text("Секунды") },
                    isError = durationTouched && !durationValid,
                    supportingText = if (durationTouched && !durationValid) {
                        { Text("Укажите от 1 до 3600 секунд") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        val next = (durationText.toIntOrNull() ?: 10).coerceIn(1, 3599) + 1
                        durationText = next.coerceIn(1, 3600).toString()
                        durationTouched = true
                    },
                    modifier = Modifier.size(48.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Увеличить на секунду")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(10, 20, 30, 45, 60).forEach { preset ->
                    OutlinedButton(
                        onClick = {
                            durationText = preset.toString()
                            durationTouched = true
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp)
                    ) {
                        Text(preset.toString())
                    }
                }
            }

            SectionLabel("Цвет")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                intervalColorOptions.forEach { (hex, label) ->
                    val isSelected = draft.colorHex.equals(hex, ignoreCase = true)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { draft = draft.copy(colorHex = hex) }
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.intervalColor(hex))
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 3.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Выбран",
                                    tint = colors.onInterval,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }


            SectionLabel("Фон")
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
                        // Новый файл из черновика при сбросе больше не нужен:
                        // освобождаем разрешение сразу, чтобы оно не утекло
                        // при последующей «Отмене».
                        val previous = draft.backgroundValue
                        if (previous != interval.backgroundValue) {
                            releasePersistedUri(context, previous, keep = null)
                        }
                        draft = draft.copy(backgroundType = "COLOR", backgroundValue = "")
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Сбросить фон")
                }
            }

            SectionLabel("Мелодия")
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
                        if (previous != interval.audioUri) {
                            releasePersistedUri(context, previous, keep = null)
                        }
                        draft = draft.copy(audioUri = null)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Удалить мелодию")
                }
            }
        }
    }
}
