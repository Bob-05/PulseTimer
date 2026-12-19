package com.pulsetimer.ui.screen

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pulsetimer.data.AppSettings
import com.pulsetimer.data.AppSettingsStore
import com.pulsetimer.data.INTERVAL_ANIMATION_FADE
import com.pulsetimer.data.INTERVAL_ANIMATION_SLIDE
import com.pulsetimer.data.INTERVAL_ANIMATION_ZOOM
import com.pulsetimer.data.INTERVAL_CARD_STYLE_DEFAULT
import com.pulsetimer.data.IntervalCardStyles
import com.pulsetimer.data.THEME_DARK
import com.pulsetimer.data.THEME_LIGHT
import com.pulsetimer.data.THEME_SYSTEM
import com.pulsetimer.data.backup.pluralRu
import com.pulsetimer.data.entity.SessionLogEntity
import com.pulsetimer.ui.component.CustomSignalEditorDialog
import com.pulsetimer.ui.component.IntervalCardStyleModal
import com.pulsetimer.ui.component.PulseDialog
import com.pulsetimer.ui.component.PulseMediaRow
import com.pulsetimer.ui.component.PulsePrimaryButton
import com.pulsetimer.ui.component.PulseRow
import com.pulsetimer.ui.component.PulseSection
import com.pulsetimer.ui.component.PulseSegmented
import com.pulsetimer.ui.component.PulseSwitch
import com.pulsetimer.ui.component.SignalPreviewPlayer
import com.pulsetimer.ui.component.WorkoutSelectionItem
import com.pulsetimer.ui.component.WorkoutSelectionModal
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.tutorial.SETTINGS_START_DELAY_MILLIS
import com.pulsetimer.ui.tutorial.TutorialController
import com.pulsetimer.ui.tutorial.TutorialScreenTargets
import com.pulsetimer.ui.tutorial.TutorialSteps
import com.pulsetimer.ui.tutorial.TutorialTargets
import com.pulsetimer.ui.tutorial.TutorialTrigger
import com.pulsetimer.ui.tutorial.lazyListScrollPlan
import com.pulsetimer.ui.tutorial.tutorialTarget
import com.pulsetimer.ui.util.SUPPORT_PULSE_BEATS
import com.pulsetimer.ui.util.SUPPORT_PULSE_BEAT_MILLIS
import com.pulsetimer.ui.util.isSupportPulseEnabled
import com.pulsetimer.ui.util.readAnimatorDurationScale
import com.pulsetimer.ui.util.supportHeartScale
import com.pulsetimer.ui.util.supportPulseRingAlpha
import com.pulsetimer.ui.util.supportPulseRingScale
import com.pulsetimer.util.openDeveloperChannel
import com.pulsetimer.util.openSupportPage
import com.pulsetimer.util.releasePersistedUri
import com.pulsetimer.util.takePersistedUri
import com.pulsetimer.viewmodel.BackupUiState
import com.pulsetimer.viewmodel.TimerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Состояние выбранного, но ещё не подтверждённого сигнала.
 *
 * @param uri URI файла.
 * @param initialStartMs начальное смещение (при редактировании существующего).
 * @param isReplacement true — пользователь выбрал новый файл в пикере.
 *   Тогда при отмене нужно вернуть persistable-доступ, а при сохранении —
 *   освободить доступ к прежнему URI.
 */
private data class PendingSignal(
    val uri: Uri,
    val initialStartMs: Int,
    val isReplacement: Boolean
)

/** Высота шапки экрана: `padding` 24 сверху и 12 снизу плюс кнопка 44. */
private val SETTINGS_HEADER_HEIGHT = 80.dp

/**
 * Позиции элементов ленты настроек.
 *
 * Обучение прокручивает ленту к нужной цели, поэтому индексы живут рядом с
 * разметкой: новый элемент в начале списка сдвинул бы подсказки на соседние
 * блоки, и заметить это можно было бы только на устройстве.
 */
private const val ITEM_NOTIFICATIONS = 0
private const val ITEM_THEME_TILES = 2
private const val ITEM_SOUND = 3
private const val ITEM_HISTORY = 6
private const val ITEM_HELP = 7

/**
 * MIME-типы для выбора JSON-файла.
 *
 * `OpenDocument` фильтрует по MIME, а часть файловых менеджеров определяет
 * `.json` как `text/plain` или `application/octet-stream` — без этих типов
 * файл просто нельзя было бы выбрать.
 */
private val BACKUP_MIME_TYPES = arrayOf(
    "application/json",
    "text/plain",
    "application/octet-stream"
)

/** Имя файла резервной копии: `pulsetimer-workouts-2026-12-05.json`. */
private fun backupFileName(kind: String): String {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    return "pulsetimer-$kind-$date.json"
}

/** Значение тона, при котором играет пользовательский файл. */
private const val TONE_CUSTOM = "CUSTOM"

/** Подписи встроенных сигналов: те же значения, что понимает сервис таймера. */
private val TONE_OPTIONS = listOf(
    "CLASSIC" to "Зуммер",
    "WHISTLE" to "Свисток",
    "GONG" to "Гонг",
    "DOUBLE" to "Двойной импульс",
    "DIGITAL" to "Цифровой сигнал",
    "CHIME" to "Колокольчик"
)

/** Профили вибрации: значения из [com.pulsetimer.data.AppSettings]. */
private val VIBRATION_OPTIONS = listOf(
    "SOFT" to "Мягкий",
    "SPORT" to "Спортивный",
    "EXTREME" to "Экстремальный"
)

/**
 * Три перехода между интервалами: сдвиг по направлению свайпа, спокойное
 * затухание и мягкий масштаб. Остальные прежние типы дублировали эти три или
 * были декоративными пружинами, которые тормозили смену фазы.
 */
private val INTERVAL_ANIMATION_OPTIONS = listOf(
    INTERVAL_ANIMATION_SLIDE to "Слайд",
    INTERVAL_ANIMATION_FADE to "Затухание",
    INTERVAL_ANIMATION_ZOOM to "Масштаб"
)

/** Подпись строки сигнала: выбранный тон и наличие своего файла. */
private fun toneSummary(toneType: String, customSignalUri: String?): String {
    val tone = TONE_OPTIONS.firstOrNull { option -> option.first == toneType }?.second
        ?: "Свой сигнал"
    return if (customSignalUri == null) "$tone · свой файл не выбран" else "$tone · свой файл"
}

/** Подпись строки «Смена интервала»: текущее название перехода. */
private fun animationLabel(value: String): String =
    INTERVAL_ANIMATION_OPTIONS.firstOrNull { option -> option.first == value }?.second
        ?: INTERVAL_ANIMATION_OPTIONS.first().second

/** Подпись строки истории: сколько записей и когда была последняя. */
private fun historySubtitle(logs: List<SessionLogEntity>): String {
    if (logs.isEmpty()) return "Записей пока нет"
    val last = DateFormat.format("dd.MM", Date(logs.first().startedAt))
    return "${logs.size} ${pluralRu(logs.size, "запись", "записи", "записей")} · последняя $last"
}

/**
 * «Настройки приложения» (макеты `128:1719` / `128:1832`).
 *
 * Экран, а не модалка: отсюда уходят в историю, онбординг и документы, поэтому
 * нужны системный «Назад» и глубокая навигация. При включённом автосохранении
 * каждая правка сразу уходит в настройки, а «Готово» только закрывает экран.
 * При выключенном — правки копятся в черновике и попадают в настройки только
 * по «Сохранить»; «Отмена», системный «Назад» и уход по ссылкам освобождают
 * выбранные файлы.
 */
@Composable
fun SettingsScreen(
    tutorial: TutorialController,
    onBack: () -> Unit,
    onShowOnboarding: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.pulseColors

    // Последнее сохранённое состояние — база для черновика и освобождения URI.
    // Отдельное состояние, а не AppSettingsStore.settings: при выключенном
    // автосохранении правки не должны попадать в стор до «Сохранить».
    var savedSettings by remember { mutableStateOf(AppSettingsStore.settings.value) }
    var settings by remember { mutableStateOf(savedSettings) }
    // Флаг читается из сохранённого состояния: переключатель «Автосохранение»
    // срабатывает сразу, а его выключение начинает копить черновик.
    val autoSave = savedSettings.autoSaveEnabled

    /** Пишет настройки в стор и освобождает заменённые файлы. */
    fun persist(before: AppSettings, updated: AppSettings) {
        AppSettingsStore.update { updated }
        if (before.musicUri != updated.musicUri) {
            releasePersistedUri(context, before.musicUri, keep = updated.musicUri)
        }
        if (before.customSignalUri != updated.customSignalUri) {
            releasePersistedUri(
                context,
                before.customSignalUri,
                keep = updated.customSignalUri
            )
        }
        savedSettings = updated
    }

    /**
     * Применяет правку. При автосохранении она сразу уходит в стор, иначе
     * копится в черновике до «Сохранить».
     */
    fun applyChange(updated: AppSettings) {
        val before = settings
        settings = updated
        if (autoSave) {
            persist(before, updated)
        }
    }

    // Обучение по настройкам — один раз, при первом заходе после основного
    // обучения на главном экране.
    TutorialTrigger(
        controller = tutorial,
        steps = TutorialSteps.SETTINGS_SCREEN,
        enabled = !settings.settingsTutorialCompleted && settings.tutorialCompleted,
        prefix = TutorialTargets.PREFIX_SETTINGS,
        onCompleted = {
            AppSettingsStore.update { it.copy(settingsTutorialCompleted = true) }
            // Флаг живёт вне черновика: если его не повторить здесь, «Сохранить»
            // записал бы старое значение и обучение пошло бы по кругу.
            savedSettings = savedSettings.copy(settingsTutorialCompleted = true)
            settings = settings.copy(settingsTutorialCompleted = true)
        },
        // Даём списку разложиться и отработать анимациям появления.
        startDelayMillis = SETTINGS_START_DELAY_MILLIS
    )

    val viewModel: TimerViewModel = viewModel()
    val logs by viewModel.sessionLogs.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val backupState by viewModel.backupState.collectAsStateWithLifecycle()

    // Выбор тренировок для экспорта: окно открывается из раздела «Данные»,
    // а выбор сохраняется до возвращения из системного пикера.
    var workoutExportOpen by remember { mutableStateOf(false) }
    var pendingExportIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    // Сообщение об экспорте/импорте — одноразовое: показали и сбросили.
    LaunchedEffect(backupState) {
        val message = backupState as? BackupUiState.Message ?: return@LaunchedEffect
        Toast.makeText(context, message.text, Toast.LENGTH_LONG).show()
        viewModel.dismissBackupState()
    }

    val workoutsExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.exportWorkouts(uri, pendingExportIds) }

    val workoutsImporter = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.prepareWorkoutsImport(uri) }

    val historyExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.exportHistory(uri) }

    val historyImporter = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.prepareHistoryImport(uri) }

    /**
     * Освобождает URI, выбранные в черновике, если они отличаются от сохранённых.
     * Сохранённые файлы не трогаем — они всё ещё лежат в настройках.
     */
    fun releaseDraftUris() {
        if (settings.musicUri != savedSettings.musicUri) {
            releasePersistedUri(context, settings.musicUri, keep = savedSettings.musicUri)
        }
        if (settings.customSignalUri != savedSettings.customSignalUri) {
            releasePersistedUri(
                context,
                settings.customSignalUri,
                keep = savedSettings.customSignalUri
            )
        }
    }

    /** Закрытие: в автосохранении всё уже записано, в черновике — отпускаем файлы. */
    fun closeOrDiscard() {
        if (!autoSave) releaseDraftUris()
        onBack()
    }

    /** Сохранение черновика и освобождение заменённых исходных файлов. */
    fun save() {
        persist(savedSettings, settings)
        onBack()
    }

    /** Уход по ссылке: черновик не сохраняем, но выбранные файлы отпускаем. */
    fun leaveForNavigation(onNavigate: () -> Unit) {
        releaseDraftUris()
        onNavigate()
    }

    /**
     * Повтор обучения: флаг «пройдено» свой у каждого экрана, поэтому
     * сбрасываем все и возвращаемся на главный, где тур начнётся сразу.
     */
    fun restartTutorial() {
        AppSettingsStore.update {
            it.copy(
                tutorialCompleted = false,
                settingsTutorialCompleted = false,
                editorTutorialCompleted = false,
                executionTutorialCompleted = false,
                tutorialRequested = true
            )
        }
        releaseDraftUris()
        onBack()
    }

    /** Открывает страницу поддержки в браузере; при неудаче подсказывает, что делать. */
    fun openSupport() {
        if (!context.openSupportPage()) {
            Toast.makeText(
                context,
                "Не удалось открыть ссылку. Проверьте, что на устройстве есть браузер.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    /** Открывает канал разработчика в Telegram или браузере; при неудаче подсказывает, что делать. */
    fun openDeveloperChannel() {
        if (!context.openDeveloperChannel()) {
            Toast.makeText(
                context,
                "Не удалось открыть ссылку. Проверьте, что на устройстве есть браузер или Telegram.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Системный «Назад» — это отмена черновика, а не только popBackStack:
    // иначе выбранные в пикере файлы остались бы с разрешением на чтение.
    // При автосохранении отпускать нечего — просто закрываем экран.
    BackHandler { closeOrDiscard() }

    var pendingSignal by remember { mutableStateOf<PendingSignal?>(null) }
    var toneMenuOpen by remember { mutableStateOf(false) }
    var animationMenuOpen by remember { mutableStateOf(false) }
    var cardStyleModalOpen by remember { mutableStateOf(false) }
    var documentsMenuOpen by remember { mutableStateOf(false) }

    // Плеер превью: живёт вместе с экраном, dispose() в onDispose.
    val signalPreview = remember(context) { SignalPreviewPlayer(context) }
    DisposableEffect(signalPreview) {
        onDispose { signalPreview.dispose() }
    }

    fun playSignalPreview() {
        signalPreview.play(
            toneType = settings.toneType,
            customUri = settings.customSignalUri,
            customStartMs = settings.customSignalStartMs,
            volume = settings.soundVolume
        )
    }

    var notificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    // Системное «Удаление анимаций» могло измениться, пока экран был в фоне:
    // тогда пульс у кнопки поддержки должен включаться или гаснуть сразу.
    var supportPulseEnabled by remember {
        mutableStateOf(isSupportPulseEnabled(readAnimatorDurationScale(context)))
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled =
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                supportPulseEnabled =
                    isSupportPulseEnabled(readAnimatorDurationScale(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!takePersistedUri(context, uri)) {
            Toast.makeText(
                context,
                "Не удалось сохранить доступ к аудиофайлу",
                Toast.LENGTH_LONG
            ).show()
            return@rememberLauncherForActivityResult
        }
        val previous = settings.musicUri
        // Промежуточный выбор освобождаем сразу, но сохранённый URI не
        // трогаем: пользователь ещё может нажать «Отмена».
        if (previous != savedSettings.musicUri) {
            releasePersistedUri(context, previous, keep = uri.toString())
        }
        applyChange(settings.copy(musicUri = uri.toString()))
    }

    val signalPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!takePersistedUri(context, uri)) {
            Toast.makeText(
                context,
                "Не удалось сохранить доступ к аудиофайлу",
                Toast.LENGTH_LONG
            ).show()
            return@rememberLauncherForActivityResult
        }
        pendingSignal = PendingSignal(
            uri = uri,
            initialStartMs = 0,
            isReplacement = true
        )
    }

    var localVolume by remember(settings.soundVolume) {
        mutableFloatStateOf(settings.soundVolume)
    }

    val listState = rememberLazyListState()
    // Плоский список: обучение прокручивает к нужной секции по её индексу,
    // раскрывать больше нечего.
    val tutorialPlans = remember(listState) {
        mapOf(
            TutorialTargets.SETTINGS_NOTIFICATIONS to
                lazyListScrollPlan(listState, ITEM_NOTIFICATIONS),
            TutorialTargets.SETTINGS_APP_GROUP to
                lazyListScrollPlan(listState, ITEM_THEME_TILES),
            TutorialTargets.SETTINGS_WORKOUT_GROUP to
                lazyListScrollPlan(listState, ITEM_SOUND),
            TutorialTargets.SETTINGS_HISTORY to
                lazyListScrollPlan(listState, ITEM_HISTORY),
            TutorialTargets.SETTINGS_TUTORIAL to
                lazyListScrollPlan(listState, ITEM_HELP)
        )
    }
    // Действие обучения закрывает экран так же, как стрелка «назад»; ссылка
    // на состояние нужна, чтобы «запомненная» карта видела актуальный режим.
    val closeAction = rememberUpdatedState<() -> Unit>({ closeOrDiscard() })
    TutorialScreenTargets(
        registry = tutorial.targets,
        plans = tutorialPlans,
        // Стрелка «назад»: обучение возвращает пользователя к списку тренировок.
        actions = remember(onBack) {
            mapOf(TutorialTargets.SETTINGS_BACK to { closeAction.value() })
        }
    )

    val customCardStyles = remember(settings.customIntervalCardStyles) {
        IntervalCardStyles.decodeCustom(settings.customIntervalCardStyles)
    }
    val currentCardStyle = remember(settings.intervalCardStyle, customCardStyles) {
        IntervalCardStyles.find(settings.intervalCardStyle, customCardStyles)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
    ) {
        SettingsHeader(
            onBack = ::closeOrDiscard,
            modifier = Modifier.tutorialTarget(
                tutorial.targets,
                TutorialTargets.SETTINGS_BACK
            )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            state = listState,
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 12.dp,
                bottom = 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PulseSection(
                    modifier = Modifier.tutorialTarget(
                        tutorial.targets,
                        TutorialTargets.SETTINGS_NOTIFICATIONS
                    ),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    if (notificationsEnabled) colors.mint else colors.berry
                                )
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (notificationsEnabled) {
                                    "Уведомления разрешены"
                                } else {
                                    "Уведомления заблокированы"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (notificationsEnabled) {
                                    "Прогресс и кнопки — в шторке"
                                } else {
                                    "Разрешите показ, чтобы управлять из шторки"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        SettingsAction(
                            text = "Настроить",
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                runCatching { context.startActivity(intent) }
                            }
                        )
                    }
                }
            }

            item { SectionLabel("Тема приложения") }

            item {
                ThemeTiles(
                    selected = settings.theme,
                    onSelect = { value -> applyChange(settings.copy(theme = value)) },
                    modifier = Modifier.tutorialTarget(
                        tutorial.targets,
                        TutorialTargets.SETTINGS_APP_GROUP
                    )
                )
            }

            item {
                PulseSection(
                    title = "Звук и голос",
                    modifier = Modifier.tutorialTarget(
                        tutorial.targets,
                        TutorialTargets.SETTINGS_WORKOUT_GROUP
                    )
                ) {
                    PulseRow(
                        title = "Звуковые сигналы",
                        subtitle = "Старт и смена фаз",
                        trailing = {
                            PulseSwitch(
                                checked = settings.soundEnabled,
                                onCheckedChange = { enabled ->
                                    applyChange(settings.copy(soundEnabled = enabled))
                                }
                            )
                        }
                    )
                    PulseRow(
                        title = "Голосовой помощник",
                        subtitle = "Проговаривает интервалы",
                        trailing = {
                            PulseSwitch(
                                checked = settings.voiceEnabled,
                                onCheckedChange = { enabled ->
                                    applyChange(settings.copy(voiceEnabled = enabled))
                                }
                            )
                        }
                    )
                    SettingsDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Громкость сигналов",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(localVolume * 100).toInt()}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.accent
                            )
                        }
                        Slider(
                            value = localVolume,
                            onValueChange = { value -> localVolume = value },
                            onValueChangeFinished = {
                                applyChange(settings.copy(soundVolume = localVolume))
                                signalPreview.play(
                                    toneType = settings.toneType,
                                    customUri = settings.customSignalUri,
                                    customStartMs = settings.customSignalStartMs,
                                    volume = localVolume
                                )
                            },
                            valueRange = 0f..1f
                        )
                    }
                    SettingsDivider()
                    Box {
                        PulseRow(
                            title = "Звук сигнала",
                            subtitle = toneSummary(settings.toneType, settings.customSignalUri),
                            onClick = { toneMenuOpen = true },
                            trailing = {
                                SettingsAction(
                                    text = "Прослушать",
                                    onClick = ::playSignalPreview
                                )
                            }
                        )
                        DropdownMenu(
                            expanded = toneMenuOpen,
                            onDismissRequest = { toneMenuOpen = false }
                        ) {
                            TONE_OPTIONS.forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (value == settings.toneType) {
                                                colors.accent
                                            } else {
                                                colors.textPrimary
                                            }
                                        )
                                    },
                                    onClick = {
                                        toneMenuOpen = false
                                        applyChange(settings.copy(toneType = value))
                                        signalPreview.play(
                                            toneType = value,
                                            customUri = settings.customSignalUri,
                                            customStartMs = settings.customSignalStartMs,
                                            volume = settings.soundVolume
                                        )
                                    }
                                )
                            }
                            if (settings.customSignalUri == null) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Выбрать свой файл…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary
                                        )
                                    },
                                    onClick = {
                                        toneMenuOpen = false
                                        signalPicker.launch(arrayOf("audio/*"))
                                    }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Изменить фрагмент",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary
                                        )
                                    },
                                    onClick = {
                                        toneMenuOpen = false
                                        val parsed = settings.customSignalUri
                                            ?.let { raw -> runCatching { Uri.parse(raw) }.getOrNull() }
                                        if (parsed != null) {
                                            pendingSignal = PendingSignal(
                                                uri = parsed,
                                                initialStartMs = settings.customSignalStartMs,
                                                isReplacement = false
                                            )
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Удалить свой сигнал",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary
                                        )
                                    },
                                    onClick = {
                                        toneMenuOpen = false
                                        val previous = settings.customSignalUri
                                        if (previous != null &&
                                            previous != savedSettings.customSignalUri
                                        ) {
                                            releasePersistedUri(context, previous, keep = null)
                                        }
                                        applyChange(
                                            settings.copy(
                                                customSignalUri = null,
                                                customSignalStartMs = 0,
                                                toneType = if (settings.toneType == TONE_CUSTOM) {
                                                    "CLASSIC"
                                                } else {
                                                    settings.toneType
                                                }
                                            )
                                        )
                                    }
                                )
                            }
                        }
                    }
                    SettingsDivider()
                    PulseMediaRow(
                        title = "Музыка тренировки",
                        value = if (settings.musicUri == null) "Файл не выбран" else "Файл выбран",
                        actionLabel = if (settings.musicUri == null) "Выбрать" else "Заменить",
                        onAction = { audioPicker.launch(arrayOf("audio/*")) },
                        onReset = if (settings.musicUri == null) {
                            null
                        } else {
                            {
                                val previous = settings.musicUri
                                if (previous != savedSettings.musicUri) {
                                    releasePersistedUri(context, previous, keep = null)
                                }
                                applyChange(settings.copy(musicUri = null))
                            }
                        }
                    )
                }
            }

            item {
                PulseSection(title = "Вибрация") {
                    PulseRow(
                        title = "Тактильный отклик",
                        subtitle = "Профиль на всю тренировку",
                        trailing = {
                            PulseSwitch(
                                checked = settings.vibrationEnabled,
                                onCheckedChange = { enabled ->
                                    applyChange(settings.copy(vibrationEnabled = enabled))
                                }
                            )
                        }
                    )
                    PulseSegmented(
                        options = VIBRATION_OPTIONS,
                        selected = settings.vibrationProfile,
                        onSelect = { value ->
                            applyChange(settings.copy(vibrationProfile = value))
                        },
                        height = 40.dp,
                        activeContainer = colors.accent,
                        activeContent = colors.onAccent
                    )
                }
            }

            item {
                PulseSection(title = "Интерфейс") {
                    PulseRow(
                        title = "Автосохранение",
                        subtitle = "Применять изменения сразу, без «Сохранить»",
                        trailing = {
                            PulseSwitch(
                                checked = settings.autoSaveEnabled,
                                onCheckedChange = { enabled ->
                                    applyChange(settings.copy(autoSaveEnabled = enabled))
                                }
                            )
                        }
                    )
                    SettingsDivider()
                    PulseRow(
                        title = "Анимированные фоны",
                        subtitle = "Отключите для экономии батареи",
                        trailing = {
                            PulseSwitch(
                                checked = settings.animatedBackgrounds,
                                onCheckedChange = { enabled ->
                                    applyChange(settings.copy(animatedBackgrounds = enabled))
                                }
                            )
                        }
                    )
                    SettingsDivider()
                    Box {
                        PulseRow(
                            title = "Смена интервала",
                            subtitle = animationLabel(settings.intervalAnimation) +
                                " · ${INTERVAL_ANIMATION_OPTIONS.size} " +
                                pluralRu(
                                    INTERVAL_ANIMATION_OPTIONS.size,
                                    "вариант",
                                    "варианта",
                                    "вариантов"
                                ),
                            onClick = { animationMenuOpen = true },
                            trailing = {
                                SettingsAction(
                                    text = "Изменить",
                                    onClick = { animationMenuOpen = true }
                                )
                            }
                        )
                        DropdownMenu(
                            expanded = animationMenuOpen,
                            onDismissRequest = { animationMenuOpen = false }
                        ) {
                            INTERVAL_ANIMATION_OPTIONS.forEach { (value, label) ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (value == settings.intervalAnimation) {
                                                colors.accent
                                            } else {
                                                colors.textPrimary
                                            }
                                        )
                                    },
                                    onClick = {
                                        animationMenuOpen = false
                                        applyChange(settings.copy(intervalAnimation = value))
                                    }
                                )
                            }
                        }
                    }
                    SettingsDivider()
                    PulseRow(
                        title = "Стиль карточек интервала",
                        subtitle = "${currentCardStyle.name} · " +
                            (IntervalCardStyles.builtIn.size + customCardStyles.size) + " " +
                            pluralRu(
                                IntervalCardStyles.builtIn.size + customCardStyles.size,
                                "вариант",
                                "варианта",
                                "вариантов"
                            ),
                        onClick = { cardStyleModalOpen = true },
                        trailing = {
                            SettingsAction(
                                text = "Изменить",
                                onClick = { cardStyleModalOpen = true }
                            )
                        }
                    )
                    SettingsDivider()
                    PulseRow(
                        title = "Зацикливать видеофон",
                        subtitle = "Видео играет непрерывно",
                        trailing = {
                            PulseSwitch(
                                checked = settings.videoLoopEnabled,
                                onCheckedChange = { enabled ->
                                    applyChange(settings.copy(videoLoopEnabled = enabled))
                                }
                            )
                        }
                    )
                    SettingsDivider()
                    PulseRow(
                        title = "Останавливать видео на паузе",
                        subtitle = "Видео замирает вместе с таймером",
                        trailing = {
                            PulseSwitch(
                                checked = settings.videoPauseOnTimerPause,
                                onCheckedChange = { enabled ->
                                    applyChange(settings.copy(videoPauseOnTimerPause = enabled))
                                }
                            )
                        }
                    )
                }
            }

            item {
                PulseSection(
                    modifier = Modifier.tutorialTarget(
                        tutorial.targets,
                        TutorialTargets.SETTINGS_HISTORY
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "История тренировок",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = historySubtitle(logs),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        SettingsAction(
                            text = "Открыть",
                            onClick = { leaveForNavigation(onOpenHistory) }
                        )
                    }
                }
            }

            item {
                PulseSection(title = "Справка и документы") {
                    PulseRow(
                        title = "Обучение",
                        subtitle = "Показать подсказки заново",
                        onClick = ::restartTutorial,
                        trailing = {
                            SettingsAction(text = "Открыть", onClick = ::restartTutorial)
                        },
                        modifier = Modifier.tutorialTarget(
                            tutorial.targets,
                            TutorialTargets.SETTINGS_TUTORIAL
                        )
                    )
                    PulseRow(
                        title = "Знакомство",
                        subtitle = "Вводные шаги приложения",
                        onClick = { leaveForNavigation(onShowOnboarding) },
                        trailing = {
                            SettingsAction(
                                text = "Открыть",
                                onClick = { leaveForNavigation(onShowOnboarding) }
                            )
                        }
                    )
                    Box {
                        PulseRow(
                            title = "Документы",
                            subtitle = "Политика и соглашение",
                            onClick = { documentsMenuOpen = true },
                            trailing = {
                                SettingsAction(
                                    text = "Открыть",
                                    onClick = { documentsMenuOpen = true }
                                )
                            }
                        )
                        DropdownMenu(
                            expanded = documentsMenuOpen,
                            onDismissRequest = { documentsMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Политика конфиденциальности",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary
                                    )
                                },
                                onClick = {
                                    documentsMenuOpen = false
                                    leaveForNavigation(onOpenPrivacy)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Пользовательское соглашение",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary
                                    )
                                },
                                onClick = {
                                    documentsMenuOpen = false
                                    leaveForNavigation(onOpenTerms)
                                }
                            )
                        }
                    }
                    // Внешние ссылки не трогают черновик настроек: пользователь
                    // возвращается из браузера или Telegram в тот же экран с теми
                    // же правками.
                    PulseRow(
                        title = "Канал разработчика",
                        subtitle = "Новости и обновления приложения",
                        onClick = ::openDeveloperChannel,
                        trailing = {
                            SettingsAction(
                                text = "Открыть",
                                onClick = ::openDeveloperChannel
                            )
                        }
                    )
                    PulseRow(
                        title = "Поддержка проекта",
                        subtitle = "Поблагодарить автора и помочь развитию",
                        onClick = ::openSupport,
                        trailing = {
                            SupportAction(
                                animationsEnabled = supportPulseEnabled,
                                onClick = ::openSupport
                            )
                        }
                    )
                }
            }
            item {
                PulseSection(title = "Данные") {
                    val busy = backupState is BackupUiState.Running

                    BackupRow(
                        title = "Экспорт тренировок",
                        subtitle = "Выборочно сохранить тренировки в JSON",
                        actionLabel = "Экспорт",
                        enabled = !busy,
                        onClick = {
                            if (templates.isEmpty()) {
                                Toast.makeText(
                                    context,
                                    "Нечего экспортировать: тренировок нет",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                workoutExportOpen = true
                            }
                        }
                    )
                    SettingsDivider()
                    BackupRow(
                        title = "Импорт тренировок",
                        subtitle = "Добавить выбранные тренировки из файла",
                        actionLabel = "Импорт",
                        enabled = !busy,
                        onClick = { workoutsImporter.launch(BACKUP_MIME_TYPES) }
                    )
                    SettingsDivider()
                    BackupRow(
                        title = "Экспорт истории",
                        subtitle = "Файл JSON со всеми записями",
                        actionLabel = "Экспорт",
                        enabled = !busy,
                        onClick = { historyExporter.launch(backupFileName("history")) }
                    )
                    SettingsDivider()
                    BackupRow(
                        title = "Импорт истории",
                        subtitle = "Добавить записи из файла",
                        actionLabel = "Импорт",
                        enabled = !busy,
                        onClick = { historyImporter.launch(BACKUP_MIME_TYPES) }
                    )

                    (backupState as? BackupUiState.Running)?.let { state ->
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        SettingsFooter(
            onCancel = if (autoSave) null else ::closeOrDiscard,
            onSave = if (autoSave) ::closeOrDiscard else ::save,
            saveLabel = if (autoSave) "Готово" else "Сохранить"
        )
    }

    if (cardStyleModalOpen) {
        IntervalCardStyleModal(
            selectedId = settings.intervalCardStyle,
            customStyles = customCardStyles,
            onSelect = { id ->
                applyChange(settings.copy(intervalCardStyle = id))
            },
            onSaveCustom = { style ->
                val updated = IntervalCardStyles.upsert(customCardStyles, style)
                applyChange(
                    settings.copy(
                        customIntervalCardStyles = IntervalCardStyles.encodeCustom(updated),
                        intervalCardStyle = style.id
                    )
                )
            },
            onDeleteCustom = { id ->
                val updated = customCardStyles.filterNot { it.id == id }
                applyChange(
                    settings.copy(
                        customIntervalCardStyles = IntervalCardStyles.encodeCustom(updated),
                        intervalCardStyle = if (settings.intervalCardStyle == id) {
                            INTERVAL_CARD_STYLE_DEFAULT
                        } else {
                            settings.intervalCardStyle
                        }
                    )
                )
            },
            onDismiss = { cardStyleModalOpen = false }
        )
    }

    // Выбор тренировок для экспорта: в файл попадут только отмеченные.
    if (workoutExportOpen) {
        val items = remember(templates) {
            templates.map { template ->
                WorkoutSelectionItem(
                    title = template.name,
                    subtitle = template.description.trim().ifBlank { "Без описания" },
                    iconKey = template.iconKey,
                    iconEmoji = template.iconEmoji
                )
            }
        }
        WorkoutSelectionModal(
            title = "Экспорт тренировок",
            items = items,
            confirmLabel = "Экспортировать",
            notice = "В файл попадут только отмеченные тренировки. " +
                "Мелодии и фоны на другом устройстве нужно выбрать заново.",
            onConfirm = { indices ->
                val selectedIds = indices.mapNotNull { index ->
                    templates.getOrNull(index)?.id
                }.toSet()
                workoutExportOpen = false
                if (selectedIds.isNotEmpty()) {
                    pendingExportIds = selectedIds
                    workoutsExporter.launch(backupFileName("workouts"))
                }
            },
            onDismiss = { workoutExportOpen = false }
        )
    }

    // Диалог-редактор пользовательского сигнала.
    pendingSignal?.let { pending ->
        CustomSignalEditorDialog(
            signalUri = pending.uri,
            initialStartMs = pending.initialStartMs,
            onSave = { startMs ->
                val previousUri = settings.customSignalUri
                if (pending.isReplacement &&
                    previousUri != null &&
                    previousUri != pending.uri.toString() &&
                    previousUri != savedSettings.customSignalUri
                ) {
                    releasePersistedUri(context, previousUri, keep = pending.uri.toString())
                }
                applyChange(
                    settings.copy(
                        customSignalUri = pending.uri.toString(),
                        customSignalStartMs = startMs,
                        toneType = TONE_CUSTOM
                    )
                )
                pendingSignal = null
                // Сразу дать пользователю услышать, что получилось.
                playSignalPreview()
            },
            onDismiss = {
                if (pending.isReplacement &&
                    settings.customSignalUri != pending.uri.toString()
                ) {
                    releasePersistedUri(context, pending.uri.toString(), keep = null)
                }
                pendingSignal = null
            },
            onPreviewError = { message ->
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        )
    }

    // Выбор тренировок из файла: пользователь видит состав до записи в базу.
    (backupState as? BackupUiState.WorkoutsPreview)?.let { preview ->
        val items = remember(preview.backup) {
            preview.backup.templates.map { template ->
                val intervalCount = template.intervals.size
                val intervalSummary = "$intervalCount " +
                    pluralRu(intervalCount, "интервал", "интервала", "интервалов")
                val description = template.description.trim()
                WorkoutSelectionItem(
                    title = template.name,
                    subtitle = if (description.isEmpty()) {
                        intervalSummary
                    } else {
                        "$description · $intervalSummary"
                    },
                    iconKey = template.iconKey,
                    iconEmoji = template.iconEmoji
                )
            }
        }
        WorkoutSelectionModal(
            title = "Импорт тренировок",
            items = items,
            confirmLabel = "Импортировать",
            notice = "Выбранные тренировки добавятся к текущим, дубли будут " +
                "пропущены. Мелодии и фоны не переносятся — их нужно выбрать заново.",
            onConfirm = { indices -> viewModel.confirmWorkoutsImport(indices) },
            onDismiss = viewModel::dismissBackupState
        )
    }

    (backupState as? BackupUiState.HistoryPreview)?.let { preview ->
        PulseDialog(
            title = "Импорт истории",
            message = "В файле: ${preview.backup.sessions.size} записей истории. " +
                "Они добавятся к текущим, дубли будут пропущены.",
            confirmLabel = "Импортировать",
            onConfirm = viewModel::confirmHistoryImport,
            onDismissRequest = viewModel::dismissBackupState
        )
    }
}

/** Шапка 80: кнопка «назад» 44 на `inset` и заголовок 28. */
@Composable
private fun SettingsHeader(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(SETTINGS_HEADER_HEIGHT)
            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(MaterialTheme.shapes.small)
                .background(colors.inset)
                .clickable(role = Role.Button, onClick = onBack)
                .then(modifier),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Назад",
                tint = colors.textPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = "Настройки",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Подпись раздела: 14 Light во вторичном цвете. */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.pulseColors.textSecondary
    )
}

/** Разделитель 1 dp вместо тени. */
@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.pulseColors.border)
    )
}

/**
 * Строка раздела «Данные».
 *
 * Пока идёт файловая операция, строка не реагирует на тап и не показывает
 * действие: повторный запуск пикера посреди импорта не нужен.
 */
@Composable
private fun BackupRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val trailing: (@Composable () -> Unit)? = if (enabled) {
        { SettingsAction(text = actionLabel, onClick = onClick) }
    } else {
        null
    }
    PulseRow(
        title = title,
        subtitle = subtitle,
        onClick = if (enabled) onClick else null,
        trailing = trailing
    )
}

/** Текстовая кнопка строки: 14 Bold в акценте, тап-зона 48. */
@Composable
private fun SettingsAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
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

/**
 * Кнопка поддержки проекта: сердце с ударом-пульсом и подпись.
 *
 * Сердце делает [SUPPORT_PULSE_BEATS] спокойных удара, когда строка
 * появляется на экране, и замирает: внимание привлечено, но постоянного
 * движения на экране нет. При системном «Удалении анимаций» сердце статично.
 */
@Composable
private fun SupportAction(
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val pulseProgress = rememberSupportPulseProgress(animationsEnabled)
    Box(
        modifier = modifier
            .height(48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier.size(24.dp),
                contentAlignment = Alignment.Center
            ) {
                // Кольцо-пульс расходится на каждый удар и гаснет за сердцем.
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            val cycle = pulseProgress()
                            scaleX = supportPulseRingScale(cycle)
                            scaleY = scaleX
                            alpha = supportPulseRingAlpha(cycle)
                        }
                        .border(1.dp, colors.accent, CircleShape)
                )
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    // Подпись рядом уже озвучивает действие: сердце декоративно.
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer {
                            val scale = supportHeartScale(pulseProgress())
                            scaleX = scale
                            scaleY = scale
                        }
                )
            }
            Text(
                text = "Поддержать",
                style = MaterialTheme.typography.titleSmall,
                color = colors.accent
            )
        }
    }
}

/**
 * Прогресс пульса: 0 — покой, 1 — конец последнего удара.
 *
 * Наружу отдаётся функция, а не значение: `graphicsLayer {}` читает состояние
 * в фазе отрисовки, поэтому кадры анимации не пересобирают строку.
 */
@Composable
private fun rememberSupportPulseProgress(animationsEnabled: Boolean): () -> Float {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(animationsEnabled) {
        progress.snapTo(0f)
        if (!animationsEnabled) return@LaunchedEffect
        progress.animateTo(
            targetValue = 1f,
            animationSpec = repeatable(
                iterations = SUPPORT_PULSE_BEATS,
                animation = tween(
                    durationMillis = SUPPORT_PULSE_BEAT_MILLIS,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            )
        )
    }
    return remember(progress) { { progress.value } }
}

/** Три плитки темы: превью 40, название 12, выбранная — рамка 2 dp. */
@Composable
private fun ThemeTiles(
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ThemeTile(
            label = "Светлая",
            selected = selected == THEME_LIGHT,
            onClick = { onSelect(THEME_LIGHT) },
            modifier = Modifier.weight(1f)
        ) {
            ThemePreviewSwatch(
                surface = colors.themePreviewSurfaceLight,
                accent = colors.themePreviewAccentLight
            )
        }
        ThemeTile(
            label = "Тёмная",
            selected = selected == THEME_DARK,
            onClick = { onSelect(THEME_DARK) },
            modifier = Modifier.weight(1f)
        ) {
            ThemePreviewSwatch(
                surface = colors.themePreviewSurfaceDark,
                accent = colors.themePreviewAccentDark
            )
        }
        ThemeTile(
            label = "Системная",
            selected = selected == THEME_SYSTEM,
            onClick = { onSelect(THEME_SYSTEM) },
            modifier = Modifier.weight(1f)
        ) {
            SystemThemePreview()
        }
    }
}

/** Плитка темы: превью «как будет выглядеть» и подпись под ним. */
@Composable
private fun ThemeTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    preview: @Composable () -> Unit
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
        preview()
        Text(
            text = label,
            style = if (selected) {
                MaterialTheme.typography.labelMedium
            } else {
                MaterialTheme.typography.labelSmall
            },
            color = if (selected) colors.textPrimary else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Превью одной темы: подложка цвета темы, точка акцента и строка-подпись. */
@Composable
private fun ThemePreviewSwatch(
    surface: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    val shape = MaterialTheme.shapes.small
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(shape)
            .background(surface)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 6.dp)
                .clip(CircleShape)
                .background(colors.border)
        )
    }
}

/** Превью системной темы: половина светлая, половина тёмная. */
@Composable
private fun SystemThemePreview(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.pulseColors
    val shape = MaterialTheme.shapes.small
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(shape)
    ) {
        ThemePreviewHalf(
            surface = colors.themePreviewSurfaceLight,
            accent = colors.themePreviewAccentLight,
            modifier = Modifier.weight(1f)
        )
        ThemePreviewHalf(
            surface = colors.themePreviewSurfaceDark,
            accent = colors.themePreviewAccentDark,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Половина превью системной темы: подложка темы и точка акцента по центру. */
@Composable
private fun ThemePreviewHalf(
    surface: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .background(surface),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(accent)
        )
    }
}

/**
 * Футер: «Отмена» текстом и primary 52, отступы 16/24/24/24.
 *
 * `onCancel = null` — режим автосохранения: отменять нечего, остаётся одна
 * кнопка «Готово».
 */
@Composable
private fun SettingsFooter(
    onCancel: (() -> Unit)?,
    onSave: () -> Unit,
    saveLabel: String = "Сохранить"
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onCancel != null) {
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(role = Role.Button, onClick = onCancel)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Отмена",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary
                )
            }
        }
        PulsePrimaryButton(
            text = saveLabel,
            onClick = onSave,
            height = 52.dp
        )
    }
}
