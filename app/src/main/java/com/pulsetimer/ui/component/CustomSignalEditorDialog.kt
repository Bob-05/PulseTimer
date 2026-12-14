package com.pulsetimer.ui.component

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.pulsetimer.ui.theme.pulseColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Та же длительность, что и CUSTOM_SIGNAL_MAX_DURATION_MS в TimerService.
 * Дублирование осознанное: UI-компонент не должен зависеть от сервиса.
 */
private const val PREVIEW_DURATION_SECONDS = 1

/** Предел высоты диалога: дальше содержимое прокручивается, действия стоят. */
private val SIGNAL_DIALOG_MAX_HEIGHT = 560.dp

/** Доля высоты окна, которую диалог может занять (ландшафт, низкий экран). */
private const val SIGNAL_DIALOG_HEIGHT_FRACTION = 0.9f

/**
 * Высоты полос волны из макета `128:3739`: форма фиксирована, чтобы волна не
 * «прыгала» при каждой рекомпозиции и одинаково выглядела на всех устройствах.
 */
private val WAVE_BAR_HEIGHTS = listOf(
    18, 28, 40, 34, 22, 30, 44, 36, 20, 26,
    38, 46, 30, 22, 34, 40, 26, 18, 30, 42,
    36, 24, 32, 40, 28, 20, 34, 44, 30, 24
)

/**
 * Диалог подтверждения пользовательского сигнала (макет `128:3736`).
 *
 * Геометрия как у [PulseDialog]: 420 dp, радиус 24, padding 24, заголовок 20,
 * кнопки 44. Вместо слайдера — полоса-волна: тап по ней выбирает начало
 * фрагмента, а для экранного диктора у полосы есть действие `setProgress`.
 * Итоговый фрагмент всегда длится [PREVIEW_DURATION_SECONDS] секунду — так же,
 * как воспроизводит сервис таймера.
 *
 * @param signalUri URI выбранного файла.
 * @param initialStartMs начальное смещение (для «изменить фрагмент» без смены файла).
 * @param onSave вызывается с итоговым startMs.
 * @param onDismiss отмена.
 */
@Composable
fun CustomSignalEditorDialog(
    signalUri: Uri,
    initialStartMs: Int,
    onSave: (startMs: Int) -> Unit,
    onDismiss: () -> Unit,
    onPreviewError: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.pulseColors

    var displayName by remember(signalUri) {
        mutableStateOf(signalUri.lastPathSegment ?: signalUri.toString())
    }
    // Имя файла читается через ContentResolver: это диск/IPC, поэтому не в
    // композиции, а в IO-диспетчере. До ответа показываем сегмент пути.
    LaunchedEffect(signalUri) {
        displayName = withContext(Dispatchers.IO) {
            queryDisplayName(context, signalUri)
        } ?: signalUri.lastPathSegment ?: signalUri.toString()
    }

    // Длительность читаем один раз в IO-диспетчере.
    var durationMs by remember(signalUri) { mutableStateOf<Int?>(null) }
    LaunchedEffect(signalUri) {
        durationMs = withContext(Dispatchers.IO) {
            readAudioDurationMs(context, signalUri)
        }
    }

    val maxStartMs = remember(durationMs) {
        val total = durationMs ?: 0
        (total - PREVIEW_DURATION_SECONDS * 1_000).coerceAtLeast(0)
    }

    var startMs by remember(signalUri) {
        mutableIntStateOf(initialStartMs.coerceAtLeast(0))
    }
    // Если сохранившееся значение выходит за границы нового файла — подрезаем.
    LaunchedEffect(maxStartMs) {
        if (startMs > maxStartMs) startMs = maxStartMs
    }

    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    fun reportPreviewError(error: Throwable, message: String) {
        Log.e(TAG, message, error)
        onPreviewError(message)
    }

    fun stopPreview() {
        val current = player
        player = null
        if (current == null) return
        current.setOnPreparedListener(null)
        current.setOnSeekCompleteListener(null)
        current.setOnCompletionListener(null)
        current.setOnErrorListener(null)
        runCatching { if (current.isPlaying) current.stop() }
        runCatching { current.reset() }
        runCatching { current.release() }
    }

    fun startPreview() {
        stopPreview()
        val previewStartMs = startMs.coerceAtLeast(0)
        val newPlayer = MediaPlayer()
        player = newPlayer
        try {
            newPlayer.setDataSource(context, signalUri)
            newPlayer.setVolume(1f, 1f)
            newPlayer.setOnPreparedListener { prepared ->
                if (player !== prepared) return@setOnPreparedListener
                if (previewStartMs > 0) {
                    prepared.setOnSeekCompleteListener { seeked ->
                        seeked.setOnSeekCompleteListener(null)
                        if (player !== seeked) return@setOnSeekCompleteListener
                        runCatching { seeked.start() }.onFailure { error ->
                            stopPreview()
                            reportPreviewError(error, "Не удалось прослушать сигнал")
                        }
                    }
                    runCatching {
                        prepared.seekTo(
                            previewStartMs.toLong(),
                            MediaPlayer.SEEK_CLOSEST
                        )
                    }.onFailure { error ->
                        Log.w(TAG, "Unable to seek to selected preview fragment; playing from start", error)
                        prepared.setOnSeekCompleteListener(null)
                        onPreviewError("Не удалось перейти к выбранному фрагменту; воспроизводим с начала")
                        runCatching { prepared.start() }.onFailure { startError ->
                            stopPreview()
                            reportPreviewError(startError, "Не удалось прослушать сигнал")
                        }
                    }
                } else {
                    runCatching { prepared.start() }.onFailure { error ->
                        stopPreview()
                        reportPreviewError(error, "Не удалось прослушать сигнал")
                    }
                }
            }
            newPlayer.setOnCompletionListener { stopPreview() }
            newPlayer.setOnErrorListener { _, what, extra ->
                stopPreview()
                onPreviewError("Ошибка воспроизведения сигнала ($what, $extra)")
                true
            }
            newPlayer.prepareAsync()
        } catch (error: Exception) {
            stopPreview()
            reportPreviewError(error, "Не удалось открыть выбранный аудиофайл")
        }
    }

    // Авто-стоп превью через 1 секунду — зеркалит поведение TimerService.
    LaunchedEffect(player) {
        if (player == null) return@LaunchedEffect
        delay(PREVIEW_DURATION_SECONDS * 1_000L)
        stopPreview()
    }

    // Освобождаем плеер, если пользователь ушёл с экрана с открытым диалогом.
    DisposableEffect(Unit) { onDispose { stopPreview() } }

    val isPlaying = player != null
    val totalMs = durationMs ?: 0
    val showPicker = totalMs > PREVIEW_DURATION_SECONDS * 1_000
    val progress = if (maxStartMs > 0) startMs.toFloat() / maxStartMs else 0f

    Dialog(onDismissRequest = { stopPreview(); onDismiss() }) {
        // В ландшафте окно ниже 560 dp: предел высоты — доля экрана.
        val maxDialogHeight = (LocalConfiguration.current.screenHeightDp.dp *
            SIGNAL_DIALOG_HEIGHT_FRACTION).coerceAtMost(SIGNAL_DIALOG_MAX_HEIGHT)
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .heightIn(max = maxDialogHeight)
                .clip(MaterialTheme.shapes.extraLarge)
                .background(colors.card)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Выбор фрагмента прокручивается, действия остаются внизу: в
            // ландшафте и при крупном шрифте диалог иначе выше окна.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Свой сигнал",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = signalSubtitle(displayName, durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                SignalWavePicker(
                    progress = progress,
                    enabled = showPicker,
                    onProgressChange = { value ->
                        startMs = (value * maxStartMs).roundToInt().coerceIn(0, maxStartMs)
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Начало фрагмента",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatStart(startMs),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                }

                PulseOutlinedButton(
                    text = if (isPlaying) "Остановить" else "Прослушать",
                    onClick = { if (isPlaying) stopPreview() else startPreview() },
                    modifier = Modifier.fillMaxWidth(),
                    height = 44.dp
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clickable(role = Role.Button) {
                            stopPreview()
                            onDismiss()
                        }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Отмена",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                PulsePrimaryButton(
                    text = "Сохранить",
                    onClick = {
                        stopPreview()
                        onSave(startMs.coerceIn(0, maxStartMs))
                    },
                    height = 44.dp
                )
            }
        }
    }
}

/**
 * Полоса выбора начала фрагмента: волна из макета в тинте `purple`.
 *
 * Полоса — это и индикатор, и контрол: тап задаёт позицию, а у экранного диктора
 * есть действие `setProgress`, поэтому выбор работает и без точного попадания.
 */
@Composable
private fun SignalWavePicker(
    progress: Float,
    enabled: Boolean,
    onProgressChange: (Float) -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val clamped = progress.coerceIn(0f, 1f)
    val activeBars = (clamped * WAVE_BAR_HEIGHTS.size).roundToInt()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(MaterialTheme.shapes.small)
            .background(colors.inset)
            .pointerInput(enabled) {
                if (enabled) {
                    detectTapGestures { offset ->
                        if (size.width > 0) {
                            onProgressChange((offset.x / size.width).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            .semantics {
                contentDescription = "Начало фрагмента"
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
                if (enabled) {
                    setProgress { target ->
                        onProgressChange(target.coerceIn(0f, 1f))
                        true
                    }
                }
            }
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WAVE_BAR_HEIGHTS.forEachIndexed { index, barHeight ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeight.dp)
                    .clip(CircleShape)
                    .background(if (index < activeBars) colors.accent else colors.border)
            )
        }
    }
}

/** Подпись под заголовком: имя файла и его длительность. */
private fun signalSubtitle(displayName: String, durationMs: Int?): String =
    if (durationMs == null) displayName else "$displayName · длина ${durationMs / 1_000} с"

/** Начало фрагмента в формате `03:45`. */
private fun formatStart(ms: Int): String {
    val totalSeconds = ms / 1_000
    return String.format(
        Locale.getDefault(),
        "%02d:%02d",
        totalSeconds / 60,
        totalSeconds % 60
    )
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else null
        }
}.getOrNull()

private fun readAudioDurationMs(context: Context, uri: Uri): Int? = runCatching {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
            ?.coerceAtMost(Int.MAX_VALUE.toLong())
            ?.toInt()
    } finally {
        runCatching { retriever.release() }
    }
}.getOrNull()

private const val TAG = "CustomSignalEditor"
