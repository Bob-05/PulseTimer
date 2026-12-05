package com.pulsetimer.service

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.database.sqlite.SQLiteException
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.net.toUri
import com.pulsetimer.MainActivity
import com.pulsetimer.data.AppSettingsStore
import com.pulsetimer.data.database.AppDatabase
import com.pulsetimer.data.entity.IntervalEntity
import com.pulsetimer.data.entity.SessionIntervalLogEntity
import com.pulsetimer.data.entity.SessionLogEntity
import com.pulsetimer.speech.SpeechEngine
import com.pulsetimer.util.ToneGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var startJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var intervals: List<IntervalEntity> = emptyList()
    private var currentIndex: Int = 0
    private var timeRemaining: Int = 0
    private var intervalDeadlineElapsedRealtime: Long = 0L
    private var isPaused: Boolean = false
    private var templateName: String = ""
    private var templateAudioUri: String? = null
    private var templateBackgroundType: String = "COLOR"
    private var templateBackgroundValue: String = ""
    private var templateVibrationPatternId: Int = 1

    /**
     * Снимок ключа значка на момент старта сессии.
     *
     * История живёт дольше тренировки: после удаления шаблона строке истории
     * всё равно нужно показать значок, поэтому ключ копируется в сессию.
     */
    private var templateIconKey: String = "DUMBBELL"
    private var activeTemplateId: Long? = null
    private var sessionStartedAt: Long = 0L
    /** id записи в `session_logs` для текущей сессии (null — история недоступна). */
    private var activeSessionLogId: Long? = null
    /**
     * Какие интервалы уже засчитаны как отработанные. Именно список, а не
     * счётчик: после «Назад» порядок прохождения перестаёт совпадать с
     * индексами, и число нельзя вывести из номера текущего интервала.
     */
    private val intervalCounted = mutableListOf<Boolean>()

    private var mediaPlayer: MediaPlayer? = null
    private var requestedAudioUri: String? = null
    private var volumeAnimator: ValueAnimator? = null
    private var toneTrack: AudioTrack? = null
    private var customSignalPlayer: MediaPlayer? = null
    private var customSignalStopRunnable: Runnable? = null
    private var musicDuckedBySignal: Boolean = false
    private var toneGeneration: Long = 0L

    private var pendingSpeech: String? = null
    private var pendingSpeechIndex: Int = -1
    private var completionSpeechGeneration = 0L
    private var completionUtteranceId: String? = null
    private var completionSpeechPending = false
    private var completionSpeechFinished = true
    private var completionPersistenceFinished = false
    private var audioFocusRequest: AudioFocusRequest? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }
    private val vibrator: Vibrator by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
    }

    private val dao by lazy { AppDatabase.getDatabase(this).timerDao() }

    companion object {
        private const val TAG = "TimerService"
        const val CHANNEL_ID = "pulse_timer_channel"
        const val NOTIFICATION_ID = 1

        const val ACTION_START = "com.pulsetimer.action.START"
        const val ACTION_PAUSE = "com.pulsetimer.action.PAUSE"
        const val ACTION_RESUME = "com.pulsetimer.action.RESUME"
        const val ACTION_SKIP = "com.pulsetimer.action.SKIP"
        const val ACTION_PREVIOUS = "com.pulsetimer.action.PREVIOUS"
        const val ACTION_STOP = "com.pulsetimer.action.STOP"

        const val EXTRA_TEMPLATE_ID = "extra_template_id"
        const val EXTRA_TEMPLATE_NAME = "extra_template_name"

        private val _state = MutableStateFlow(ServiceTimerState())
        val state: StateFlow<ServiceTimerState> = _state.asStateFlow()

        fun updateState(newState: ServiceTimerState) {
            _state.value = newState
        }
    }

    data class ServiceTimerState(
        val isRunning: Boolean = false,
        val isPaused: Boolean = false,
        val currentIntervalIndex: Int = 0,
        val currentIntervalName: String = "",
        val currentIntervalColor: String = "#007AFF",
        val timeRemainingSeconds: Int = 0,
        val totalIntervals: Int = 0,
        val templateId: Long = 0L,
        val templateName: String = "",
        val backgroundType: String = "COLOR",
        val backgroundValue: String = "",
        val isFinished: Boolean = false
    )

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "PulseTimer::TimerWakeLock"
        )
        wakeLock?.setReferenceCounted(false)
        AppSettingsStore.initialize(this)

        if (AppSettingsStore.settings.value.voiceEnabled) {
            // Конструктор TextToSpeech делает bindService и IPC. На главном
            // потоке сервиса это отнимало кадры ровно у входной анимации фазы:
            // в норме движок уже поднят приложением, но если голос включили
            // позже, первый холодный подъём приходился на старт тренировки.
            serviceScope.launch(Dispatchers.Default) {
                SpeechEngine.warmUp(this@TimerService)
            }
        }
        SpeechEngine.setUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    utteranceId?.let { id ->
                        mainHandler.post { onCompletionSpeechFinished(id) }
                    }
                }

                override fun onError(utteranceId: String?) {
                    utteranceId?.let { id ->
                        mainHandler.post { onCompletionSpeechFinished(id) }
                    }
                }
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val isNewSession = intent?.action == ACTION_START
        startForeground(NOTIFICATION_ID, buildForegroundNotification(isNewSession))

        when (intent?.action) {
            ACTION_START -> {
                val templateId = intent.getLongExtra(EXTRA_TEMPLATE_ID, -1L)
                templateName = intent.getStringExtra(EXTRA_TEMPLATE_NAME) ?: "Тренировка"
                if (templateId != -1L) startTimer(templateId)
            }
            ACTION_PAUSE -> pauseTimer()
            ACTION_RESUME -> resumeTimer()
            ACTION_SKIP -> skipInterval()
            ACTION_PREVIOUS -> previousInterval()
            ACTION_STOP -> stopTimer()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Log.i(TAG, "Task removed — timer keeps running")
    }

    private fun buildForegroundNotification(isNewSession: Boolean): Notification {
        return if (!isNewSession && activeTemplateId != null && intervals.isNotEmpty()) {
            buildNotification()
        } else {
            buildLoadingNotification()
        }
    }

    private fun buildLoadingNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PulseTimer")
            .setContentText("Подготовка тренировки…")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .build()
    }

    private fun startTimer(templateId: Long) {
        completionSpeechGeneration++
        completionUtteranceId = null
        completionSpeechPending = false
        completionSpeechFinished = true
        completionPersistenceFinished = false
        if (activeTemplateId != null) finalizeAbandonedSession()
        timerJob?.cancel()
        startJob?.cancel()
        updateState(
            ServiceTimerState(
                templateId = templateId,
                templateName = templateName
            )
        )
        cancelVolumeAnimator()
        pendingSpeech = null
        pendingSpeechIndex = -1
        SpeechEngine.stop()
        cancelTonePlayback()
        requestedAudioUri = null
        releasePlayerSafely()
        if (wakeLock?.isHeld == true) wakeLock?.release()

        startJob = serviceScope.launch {
            val (template, loadedIntervals) = withContext(Dispatchers.IO) {
                coroutineScope {
                    val templateDeferred = async {
                        try {
                            dao.getTemplateById(templateId).first()
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to load template $templateId", e)
                            null
                        }
                    }
                    val intervalsDeferred = async {
                        try {
                            dao.getIntervalsByTemplateId(templateId).first()
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to load intervals for template $templateId", e)
                            emptyList()
                        }
                    }
                    templateDeferred.await() to intervalsDeferred.await()
                }
            }
            if (template == null) {
                Log.e(TAG, "Template $templateId was not found")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }
            if (loadedIntervals.isEmpty()) {
                Log.e(TAG, "Template $templateId has no intervals")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return@launch
            }

            templateAudioUri = template.audioUri
            templateBackgroundType = template.backgroundType
            templateBackgroundValue = template.backgroundValue
            templateVibrationPatternId = template.vibrationPatternId
            templateIconKey = template.iconKey
            intervals = loadedIntervals

            activeTemplateId = templateId
            sessionStartedAt = System.currentTimeMillis()
            intervalCounted.clear()
            repeat(intervals.size) { intervalCounted.add(false) }
            persistSessionStart()

            currentIndex = 0
            isPaused = false
            timeRemaining = intervals.first().durationSeconds.coerceAtLeast(1)
            acquireWakeLockForRemainingSession()
            requestAudioFocus()
            startMusic(intervals.first().audioUri ?: templateAudioUri ?: AppSettingsStore.settings.value.musicUri)

            if (activeTemplateId != null) {
                startForeground(NOTIFICATION_ID, buildNotification())
            }
            runInterval(isWorkoutStart = true)
            startJob = null
        }
    }

    /**
     * Создаёт запись сессии и построчный лог интервалов.
     *
     * Сессия пишется в БД уже на старте, а не в конце: если сервис убьют,
     * история всё равно останется — с прогрессом на момент обрыва.
     */
    private suspend fun persistSessionStart() {
        val templateId = activeTemplateId ?: return
        try {
            val logId = dao.insertSessionLog(
                SessionLogEntity(
                    templateId = templateId,
                    templateName = templateName,
                    startedAt = sessionStartedAt,
                    completedAt = null,
                    totalDurationSeconds = 0,
                    plannedDurationSeconds = intervals.sumOf { it.durationSeconds.coerceAtLeast(0) },
                    completedIntervals = 0,
                    totalIntervals = intervals.size,
                    lastIntervalIndex = 0,
                    interrupted = false,
                    iconKey = templateIconKey
                )
            )
            activeSessionLogId = logId
            dao.insertSessionIntervalLogs(
                intervals.mapIndexed { index, interval ->
                    SessionIntervalLogEntity(
                        sessionLogId = logId,
                        name = interval.name,
                        iconEmoji = interval.iconEmoji,
                        colorHex = interval.colorHex,
                        plannedSeconds = interval.durationSeconds.coerceAtLeast(0),
                        actualSeconds = 0,
                        orderIndex = index,
                        wasSkipped = false
                    )
                }
            )
        } catch (e: SQLiteException) {
            Log.e(TAG, "Unable to persist session start", e)
            activeSessionLogId = null
        }
    }

    /**
     * Закрывает запись активной сессии.
     *
     * Все значения приходят параметрами: сразу после вызова может стартовать
     * новая сессия и перезаписать поля сервиса, поэтому читать их из корутины
     * IO уже нельзя.
     */
    private suspend fun finalizeSession(
        logId: Long,
        startedAt: Long,
        completedAt: Long,
        completed: Boolean,
        interrupted: Boolean,
        completedIntervals: Int,
        lastIntervalIndex: Int
    ) {
        val duration = ((completedAt - startedAt) / 1_000L)
            .coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        try {
            dao.finalizeSessionLog(
                logId = logId,
                completedAt = if (completed) completedAt else null,
                totalDurationSeconds = duration,
                completedIntervals = completedIntervals,
                lastIntervalIndex = lastIntervalIndex,
                interrupted = interrupted
            )
        } catch (e: SQLiteException) {
            Log.e(TAG, "Unable to finalize session $logId", e)
        }
    }

    /**
     * Фиксирует результат текущего интервала в детальной истории.
     *
     * Вызывается во всех местах, где мы уходим с интервала (досчитал до нуля,
     * «Пропустить», «Назад», стоп), поэтому в историю попадает и полный
     * проход, и оборванный на середине.
     */
    private fun persistCurrentInterval(wasSkipped: Boolean) {
        val logId = activeSessionLogId ?: return
        val intervalIndex = currentIndex
        if (intervalIndex !in intervals.indices) return

        val planned = intervals[intervalIndex].durationSeconds.coerceAtLeast(0)
        val elapsed = (planned - timeRemaining).coerceIn(0, planned)
        if (intervalIndex in intervalCounted.indices) {
            // Монотонно: однажды засчитанный интервал не «раззачитывается»
            // повторным проходом через «Назад».
            intervalCounted[intervalIndex] =
                intervalCounted[intervalIndex] || elapsed > 0 || elapsed >= planned
        }
        val completedIntervals = intervalCounted.count { it }
        serviceScope.launch(Dispatchers.IO + NonCancellable) {
            persistIntervalResult(logId, intervalIndex, elapsed, wasSkipped, completedIntervals)
        }
    }

    /**
     * Запись результата интервала. Отдельный suspend-хелпер нужен ради
     * onDestroy: там запись идёт внутри уже запущенной корутины, и повторно
     * снимать значения с полей сервиса было бы нельзя.
     */
    private suspend fun persistIntervalResult(
        logId: Long,
        intervalIndex: Int,
        actualSeconds: Int,
        wasSkipped: Boolean,
        completedIntervals: Int
    ) {
        try {
            dao.updateSessionIntervalLog(
                sessionLogId = logId,
                orderIndex = intervalIndex,
                actualSeconds = actualSeconds,
                wasSkipped = wasSkipped
            )
            dao.updateSessionProgress(
                logId = logId,
                completedIntervals = completedIntervals,
                lastIntervalIndex = intervalIndex
            )
        } catch (e: SQLiteException) {
            Log.e(TAG, "Unable to update interval progress", e)
        }
    }

    /**
     * Прошлая сессия вытеснена новой: закрываем её как прерванную, чтобы в
     * истории она не осталась «висящей» без времени окончания.
     */
    private fun finalizeAbandonedSession() {
        val logId = activeSessionLogId
        activeTemplateId = null
        activeSessionLogId = null
        if (logId == null) return
        val startedAt = sessionStartedAt
        val completedAt = System.currentTimeMillis()
        val completedIntervals = intervalCounted.count { it }
        val lastIntervalIndex =
            if (intervals.isEmpty()) -1 else currentIndex.coerceIn(0, intervals.lastIndex)
        // NonCancellable: обновление не должно пропасть, если сервис будет
        // уничтожен сразу после старта новой сессии.
        serviceScope.launch(Dispatchers.IO + NonCancellable) {
            finalizeSession(
                logId = logId,
                startedAt = startedAt,
                completedAt = completedAt,
                completed = false,
                interrupted = true,
                completedIntervals = completedIntervals,
                lastIntervalIndex = lastIntervalIndex
            )
        }
    }

    private fun acquireWakeLockForRemainingSession() {
        val remainingSeconds = timeRemaining.toLong() +
                intervals.drop(currentIndex + 1).sumOf {
                    it.durationSeconds.coerceAtLeast(0).toLong()
                }
        wakeLock?.acquire((remainingSeconds + 60L) * 1_000L)
    }

    private fun runInterval(
        startPaused: Boolean = false,
        isWorkoutStart: Boolean = false
    ) {
        if (currentIndex >= intervals.size) {
            finishWorkout()
            return
        }

        val interval = intervals[currentIndex]
        timeRemaining = interval.durationSeconds.coerceAtLeast(1)

        isPaused = startPaused
        updateState(
            ServiceTimerState(
                isRunning = !startPaused,
                isPaused = startPaused,
                currentIntervalIndex = currentIndex,
                currentIntervalName = interval.name,
                currentIntervalColor = interval.colorHex,
                backgroundType = if (interval.backgroundType == "CUSTOM_IMAGE" || interval.backgroundType == "VIDEO") {
                    interval.backgroundType
                } else templateBackgroundType,
                backgroundValue = if (interval.backgroundType == "CUSTOM_IMAGE" || interval.backgroundType == "VIDEO") {
                    interval.backgroundValue
                } else templateBackgroundValue.ifEmpty { interval.colorHex },
                timeRemainingSeconds = timeRemaining,
                totalIntervals = intervals.size,
                templateId = activeTemplateId ?: 0L,
                templateName = templateName,
                isFinished = false
            )
        )

        val intervalWithPattern = interval.copy(
            vibrationPatternId = if (interval.vibrationPatternId == 1) templateVibrationPatternId else interval.vibrationPatternId
        )
        performPhaseFeedback(intervalWithPattern, playTransitionTone = !isWorkoutStart)
        speakInterval(interval.name)
        startMusic(interval.audioUri ?: templateAudioUri ?: AppSettingsStore.settings.value.musicUri)
        if (startPaused) mainHandler.post { mediaPlayer.safePause() }
        updateNotification()

        startCountdownLoop()
    }

    private fun pauseTimer() {
        if (activeTemplateId == null) return
        isPaused = true
        timerJob?.cancel()
        timerJob = null
        pendingSpeech = null
        pendingSpeechIndex = -1
        SpeechEngine.stop()
        cancelTonePlayback()
        if (intervalDeadlineElapsedRealtime > 0L) {
            timeRemaining = ((intervalDeadlineElapsedRealtime - SystemClock.elapsedRealtime() + 999L) /
                    1_000L).coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        cancelVolumeAnimator()
        mediaPlayer.safeSetVolume(AppSettingsStore.settings.value.soundVolume)
        mainHandler.post { mediaPlayer.safePause() }
        if (wakeLock?.isHeld == true) wakeLock?.release()
        updateState(state.value.copy(isPaused = true, isRunning = false))
        updateNotification()
    }

    private fun resumeTimer() {
        if (!isPaused || activeTemplateId == null) return
        isPaused = false
        acquireWakeLockForRemainingSession()
        updateState(state.value.copy(isPaused = false, isRunning = true))
        mainHandler.post {
            mediaPlayer.safeSetVolume(AppSettingsStore.settings.value.soundVolume)
            mediaPlayer.safeStart()
        }
        updateNotification()
        startCountdownLoop()
    }

    private fun startCountdownLoop() {
        timerJob?.cancel()
        intervalDeadlineElapsedRealtime =
            SystemClock.elapsedRealtime() + timeRemaining.coerceAtLeast(0).toLong() * 1_000L
        timerJob = serviceScope.launch {
            var lastPublishedRemaining = timeRemaining
            while (!isPaused) {
                val remainingMillis =
                    intervalDeadlineElapsedRealtime - SystemClock.elapsedRealtime()
                if (remainingMillis <= 0L) {
                    timeRemaining = 0
                    break
                }

                val remainingSeconds = ((remainingMillis + 999L) / 1_000L)
                    .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                timeRemaining = remainingSeconds
                if (remainingSeconds != lastPublishedRemaining) {
                    val entity = intervals.getOrNull(currentIndex)
                    if (entity != null && remainingSeconds in 1..3) {
                        playTone(isTransition = false)
                        vibrateForCountdown(entity.withTemplatePattern())
                        speakCountdown(remainingSeconds)
                    }
                    updateState(
                        state.value.copy(
                            timeRemainingSeconds = remainingSeconds,
                            isRunning = true,
                            isPaused = false
                        )
                    )
                    lastPublishedRemaining = remainingSeconds
                }

                val nextTickDelay = remainingMillis - (remainingSeconds - 1L) * 1_000L
                delay(nextTickDelay.coerceAtLeast(1L))
            }
            if (!isPaused && activeTemplateId != null) {
                persistCurrentInterval(wasSkipped = false)
                currentIndex++
                runInterval()
            }
        }
    }

    private fun skipInterval() {
        if (activeTemplateId == null) return
        timerJob?.cancel()
        timerJob = null
        cancelTonePlayback()
        persistCurrentInterval(wasSkipped = true)
        currentIndex++
        runInterval()
    }

    private fun previousInterval() {
        if (activeTemplateId == null || currentIndex <= 0) return
        timerJob?.cancel()
        timerJob = null
        cancelTonePlayback()
        persistCurrentInterval(wasSkipped = false)
        currentIndex--
        runInterval()
    }

    private fun stopTimer() {
        timerJob?.cancel()
        startJob?.cancel()
        startJob = null
        if (wakeLock?.isHeld == true) wakeLock?.release()
        persistWorkoutEnd(completed = false)
    }

    private fun finishWorkout() {
        timerJob?.cancel()
        if (wakeLock?.isHeld == true) wakeLock?.release()
        persistWorkoutEnd(completed = true)
    }

    private fun persistWorkoutEnd(completed: Boolean) {
        val templateId = activeTemplateId
        val startedAt = sessionStartedAt
        val workoutName = templateName
        val intervalCount = intervals.size
        val remainingSeconds = timeRemaining
        completionPersistenceFinished = false
        completionSpeechGeneration++
        completionUtteranceId = null
        completionSpeechPending =
            completed && AppSettingsStore.settings.value.voiceEnabled
        completionSpeechFinished = !completionSpeechPending
        activeTemplateId = null
        pendingSpeech = null
        releaseMediaResources(keepTextToSpeech = completionSpeechPending)
        if (completionSpeechPending) speakWorkoutCompletion()
        val completedAt = System.currentTimeMillis()
        // Фиксируем и текущий, возможно недосчитанный интервал: если тренировку
        // останавливают на середине, эта часть тоже должна попасть в историю.
        // (Для штатного завершения currentIndex уже за пределами списка, и
        // запись была сделана циклом отсчёта.)
        persistCurrentInterval(wasSkipped = false)
        val logId = activeSessionLogId
        activeSessionLogId = null
        val completedIntervals = intervalCounted.count { it }
        val lastIntervalIndex =
            if (intervals.isEmpty()) -1 else currentIndex.coerceIn(0, intervals.lastIndex)
        serviceScope.launch(Dispatchers.IO + NonCancellable) {
            if (logId != null) {
                finalizeSession(
                    logId = logId,
                    startedAt = startedAt,
                    completedAt = completedAt,
                    completed = completed,
                    interrupted = false,
                    completedIntervals = completedIntervals,
                    lastIntervalIndex = lastIntervalIndex
                )
            }
            withContext(Dispatchers.Main) {
                updateState(
                    ServiceTimerState(
                        isRunning = false,
                        isPaused = false,
                        isFinished = completed,
                        templateId = templateId ?: 0L,
                        templateName = workoutName,
                        totalIntervals = intervalCount,
                        currentIntervalName = if (completed) "Готово!" else "Тренировка остановлена",
                        timeRemainingSeconds = if (completed) 0 else remainingSeconds
                    )
                )
                if (completed) {
                    completionPersistenceFinished = true
                    finishWorkoutIfReady()
                } else {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "PulseTimer Тренировка",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Уведомления активного таймера"
            setSound(null, null)
            enableVibration(false)
        }
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseIntent = PendingIntent.getForegroundService(
            this, 1,
            Intent(this, TimerService::class.java).apply {
                action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val skipIntent = PendingIntent.getForegroundService(
            this, 2,
            Intent(this, TimerService::class.java).apply { action = ACTION_SKIP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getForegroundService(
            this, 3,
            Intent(this, TimerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val currentInterval = intervals.getOrNull(currentIndex)
        val title = if (currentInterval != null) "$templateName — ${currentInterval.name}" else templateName
        val text = if (isPaused) {
            "Пауза · осталось $timeRemaining сек"
        } else {
            "Осталось:"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setWhen(System.currentTimeMillis() + timeRemaining.coerceAtLeast(0) * 1_000L)
            .setUsesChronometer(!isPaused)
            .setChronometerCountDown(!isPaused)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentIntent)
            .addAction(
                if (isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (isPaused) "Продолжить" else "Пауза",
                pauseIntent
            )
            .addAction(android.R.drawable.ic_media_next, "Пропустить", skipIntent)
            .addAction(android.R.drawable.ic_delete, "Стоп", stopIntent)
            .build()
    }

    private fun updateNotification() {
        runCatching {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun requestAudioFocus() {
        audioFocusRequest?.let { previousRequest ->
            runCatching { audioManager.abandonAudioFocusRequest(previousRequest) }
        }
        audioFocusRequest = null
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS,
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ->
                        mediaPlayer.safeSetVolume(0f)
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK ->
                        mediaPlayer.safeSetVolume(
                            AppSettingsStore.settings.value.soundVolume * 0.3f
                        )
                    AudioManager.AUDIOFOCUS_GAIN ->
                        mediaPlayer.safeSetVolume(AppSettingsStore.settings.value.soundVolume)
                }
            }
            .build()
        audioFocusRequest = request
        runCatching { audioManager.requestAudioFocus(request) }
    }

    private fun startMusic(audioUri: String?) {
        if (audioUri == requestedAudioUri) return
        requestedAudioUri = audioUri
        mainHandler.post {
            if (requestedAudioUri != audioUri) return@post
            releasePlayerSafely()
            if (audioUri == null) return@post
            val player = MediaPlayer()
            mediaPlayer = player
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            player.isLooping = true
            player.setOnPreparedListener {
                if (mediaPlayer === player) {
                    val v = AppSettingsStore.settings.value.soundVolume
                    player.safeSetVolume(v)
                    if (!isPaused) player.safeStart()
                }
            }
            player.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "MediaPlayer error ($what, $extra)")
                if (mediaPlayer === player) {
                    requestedAudioUri = null
                    releasePlayerSafely()
                }
                true
            }
            try {
                player.setDataSource(this, audioUri.toUri())
                player.prepareAsync()
            } catch (e: Exception) {
                Log.e(TAG, "Unable to open audio URI: $audioUri", e)
                requestedAudioUri = null
                releasePlayerSafely()
            }
        }
    }

    private val MediaPlayer?.safeIsPlaying: Boolean
        get() = try { this?.isPlaying == true } catch (_: IllegalStateException) { false }

    private fun MediaPlayer?.safeSetVolume(v: Float) {
        try { this?.setVolume(v, v) } catch (_: IllegalStateException) { }
    }

    private fun MediaPlayer?.safePause() {
        try { if (this?.isPlaying == true) this.pause() } catch (_: IllegalStateException) { }
    }

    private fun MediaPlayer?.safeStart() {
        try { this?.start() } catch (_: IllegalStateException) { }
    }

    private fun cancelVolumeAnimator() {
        volumeAnimator?.cancel()
        volumeAnimator = null
    }

    private fun releaseToneTrack(track: AudioTrack) {
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.release()
        }
        if (toneTrack === track) toneTrack = null
    }

    private fun releaseCustomSignalPlayer(restoreMusic: Boolean = true) {
        customSignalStopRunnable?.let(mainHandler::removeCallbacks)
        customSignalStopRunnable = null

        val player = customSignalPlayer
        customSignalPlayer = null
        if (player != null) releaseMediaPlayer(player)

        if (restoreMusic) {
            restoreMusicAfterCustomSignal(AppSettingsStore.settings.value.soundVolume)
        } else {
            musicDuckedBySignal = false
        }
    }

    private fun releaseMediaPlayer(player: MediaPlayer) {
        player.setOnPreparedListener(null)
        player.setOnSeekCompleteListener(null)
        player.setOnCompletionListener(null)
        player.setOnErrorListener(null)
        try { if (player.isPlaying) player.stop() } catch (_: IllegalStateException) { }
        try { player.reset() } catch (_: IllegalStateException) { }
        try { player.release() } catch (_: IllegalStateException) { }
    }

    private fun releasePlayerSafely() {
        cancelVolumeAnimator()
        musicDuckedBySignal = false
        val p = mediaPlayer
        mediaPlayer = null
        if (p == null) return
        try { if (p.isPlaying) p.stop() } catch (_: IllegalStateException) { }
        try { p.reset() } catch (_: IllegalStateException) { }
        try { p.release() } catch (_: IllegalStateException) { }
    }

    private fun buildVibrationEffect(timings: LongArray, amplitudes: IntArray): VibrationEffect {
        return if (vibrator.hasAmplitudeControl()) {
            VibrationEffect.createWaveform(timings, amplitudes, -1)
        } else {
            VibrationEffect.createWaveform(timings, -1)
        }
    }

    private fun performPhaseFeedback(
        interval: IntervalEntity,
        playTransitionTone: Boolean = true
    ) {
        val phaseIndex = currentIndex
        val isWork = interval.name.contains("работ", true) ||
                interval.name.contains("work", true) ||
                interval.colorHex.equals("#FF3B30", true)
        mainHandler.post {
            if (activeTemplateId == null || currentIndex != phaseIndex) return@post
            if (playTransitionTone) playTone(isTransition = true)
            if (AppSettingsStore.settings.value.vibrationEnabled && interval.vibrationPatternId != 0) {
                val s = vibrationStrength()
                val effect: VibrationEffect? = when (interval.vibrationPatternId) {
                    3 -> buildVibrationEffect(
                        longArrayOf(0, 100, 80, 180, 80, 320),
                        intArrayOf(0, s / 4, 0, s / 2, 0, s)
                    )
                    2 -> buildVibrationEffect(
                        longArrayOf(0, 400, 80, 400, 80, 400),
                        intArrayOf(0, s, 0, s, 0, s)
                    )
                    1 -> if (isWork) buildVibrationEffect(
                        longArrayOf(0, 200, 100, 200),
                        intArrayOf(0, s, 0, s)
                    ) else buildVibrationEffect(
                        longArrayOf(0, 500),
                        intArrayOf(0, s)
                    )
                    else -> null
                }
                effect?.let { runCatching { vibrator.vibrate(it) } }
            }
        }
    }

    private fun vibrateForCountdown(interval: IntervalEntity) {
        if (!AppSettingsStore.settings.value.vibrationEnabled || interval.vibrationPatternId == 0) return
        val phaseIndex = currentIndex
        mainHandler.post {
            if (isPaused || activeTemplateId == null || currentIndex != phaseIndex) return@post
            val amp = vibrationStrength()
            val effect = if (vibrator.hasAmplitudeControl())
                VibrationEffect.createOneShot(100, amp)
            else
                VibrationEffect.createOneShot(100, VibrationEffect.DEFAULT_AMPLITUDE)
            runCatching { vibrator.vibrate(effect) }
        }
    }

    private fun IntervalEntity.withTemplatePattern(): IntervalEntity =
        if (vibrationPatternId == 1) copy(vibrationPatternId = templateVibrationPatternId) else this

    private fun vibrationStrength(): Int {
        val p = AppSettingsStore.settings.value.vibrationProfile
        return when (p) {
            "SOFT" -> 80
            "EXTREME" -> 255
            else -> 170
        }
    }

    private fun playTone(isTransition: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { playTone(isTransition) }
            return
        }
        val settings = AppSettingsStore.settings.value
        if (!settings.soundEnabled) return
        val durationMillis = ToneGenerator.durationFor(settings.toneType, isTransition)
        val generation = ++toneGeneration
        toneTrack?.let(::releaseToneTrack)
        releaseCustomSignalPlayer(restoreMusic = false)
        if (settings.toneType == "CUSTOM") {
            playCustomSignal(
                signalUri = settings.customSignalUri,
                volume = settings.soundVolume,
                generation = generation,
                duckMusic = isTransition,
                startMs = settings.customSignalStartMs
            )
            return
        }

        serviceScope.launch(Dispatchers.Default) {
            val samples = ToneGenerator.createSamples(
                settings.toneType,
                durationMillis,
                settings.soundVolume
            )
            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(ToneGenerator.SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            } catch (e: Exception) {
                Log.e(TAG, "Unable to create AudioTrack", e)
                return@launch
            }
            track.setVolume(1f)
            val written = try {
                track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
            } catch (e: Exception) {
                Log.e(TAG, "Unable to write tone samples", e)
                track.release()
                return@launch
            }
            if (written != samples.size) {
                Log.e(TAG, "Incomplete tone write: $written of ${samples.size} samples")
                track.release()
                return@launch
            }

            try {
                withContext(Dispatchers.Main.immediate) {
                    if (generation != toneGeneration ||
                        !AppSettingsStore.settings.value.soundEnabled
                    ) {
                        track.release()
                        return@withContext
                    }

                    toneTrack?.let(::releaseToneTrack)
                    toneTrack = track
                    try {
                        track.play()
                    } catch (e: IllegalStateException) {
                        Log.e(TAG, "Unable to play tone", e)
                        releaseToneTrack(track)
                        return@withContext
                    }

                    val player = mediaPlayer
                    val currentVolume = settings.soundVolume
                    if (player.safeIsPlaying) {
                        cancelVolumeAnimator()
                        volumeAnimator = ValueAnimator.ofFloat(1f, 0.5f).apply {
                            duration = 140
                            addUpdateListener { anim ->
                                val level = (anim.animatedValue as Float) * currentVolume
                                if (mediaPlayer === player) player.safeSetVolume(level)
                            }
                            start()
                        }
                    }

                    mainHandler.postDelayed({
                        if (toneTrack === track) {
                            releaseToneTrack(track)
                        }
                        if (mediaPlayer === player && player.safeIsPlaying) {
                            cancelVolumeAnimator()
                            volumeAnimator = ValueAnimator.ofFloat(0.5f, 1f).apply {
                                duration = 250
                                addUpdateListener { anim ->
                                    val level = (anim.animatedValue as Float) * currentVolume
                                    if (mediaPlayer === player) player.safeSetVolume(level)
                                }
                                start()
                            }
                        }
                    }, durationMillis.toLong())
                }
            } catch (e: CancellationException) {
                runCatching { track.release() }
                throw e
            }
        }
    }

    private fun playCustomSignal(
        signalUri: String?,
        volume: Float,
        generation: Long,
        duckMusic: Boolean,
        startMs: Int
    ) {
        if (signalUri == null) {
            Log.e(TAG, "Custom signal is selected but no audio URI is configured")
            return
        }

        val safeStartMs = startMs.coerceAtLeast(0)
        val player = MediaPlayer()
        customSignalPlayer = player
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            player.setDataSource(this, Uri.parse(signalUri))
            player.setVolume(volume, volume)
            player.setOnPreparedListener { preparedPlayer ->
                if (generation != toneGeneration ||
                    !AppSettingsStore.settings.value.soundEnabled ||
                    customSignalPlayer !== preparedPlayer
                ) {
                    if (customSignalPlayer === preparedPlayer) {
                        releaseCustomSignalPlayer()
                    } else {
                        releaseMediaPlayer(preparedPlayer)
                    }
                    return@setOnPreparedListener
                }

                if (safeStartMs > 0) {
                    preparedPlayer.setOnSeekCompleteListener { seeked ->
                        seeked.setOnSeekCompleteListener(null)
                        if (generation != toneGeneration ||
                            !AppSettingsStore.settings.value.soundEnabled ||
                            customSignalPlayer !== seeked
                        ) {
                            if (customSignalPlayer === seeked) releaseCustomSignalPlayer()
                            else releaseMediaPlayer(seeked)
                            return@setOnSeekCompleteListener
                        }
                        try {
                            seeked.start()
                            if (duckMusic) duckMusicForCustomSignal(volume)
                            scheduleCustomSignalAutoStop(seeked, generation)
                        } catch (error: IllegalStateException) {
                            Log.e(TAG, "Unable to play custom signal after seek", error)
                            releaseCustomSignalPlayer()
                        }
                    }
                    runCatching {
                        preparedPlayer.seekTo(safeStartMs.toLong(), MediaPlayer.SEEK_CLOSEST)
                    }.onFailure { error ->
                        Log.e(TAG, "seekTo failed, falling back to start", error)
                        preparedPlayer.setOnSeekCompleteListener(null)
                        startCustomSignalFromBeginning(preparedPlayer, volume, generation, duckMusic)
                    }
                } else {
                    startCustomSignalFromBeginning(preparedPlayer, volume, generation, duckMusic)
                }
            }
            player.setOnCompletionListener { completedPlayer ->
                if (customSignalPlayer === completedPlayer) {
                    releaseCustomSignalPlayer()
                }
            }
            player.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "Custom signal playback error ($what, $extra)")
                if (customSignalPlayer === player) releaseCustomSignalPlayer()
                true
            }
            player.prepareAsync()
        } catch (error: Exception) {
            Log.e(TAG, "Unable to prepare custom signal: $signalUri", error)
            releaseCustomSignalPlayer()
        }
    }

    private fun startCustomSignalFromBeginning(
        preparedPlayer: MediaPlayer,
        volume: Float,
        generation: Long,
        duckMusic: Boolean
    ) {
        try {
            preparedPlayer.start()
            if (duckMusic) duckMusicForCustomSignal(volume)
            scheduleCustomSignalAutoStop(preparedPlayer, generation)
        } catch (error: IllegalStateException) {
            Log.e(TAG, "Unable to play custom signal", error)
            releaseCustomSignalPlayer()
        }
    }

    private fun scheduleCustomSignalAutoStop(player: MediaPlayer, generation: Long) {
        customSignalStopRunnable?.let(mainHandler::removeCallbacks)
        val runnable = Runnable {
            customSignalStopRunnable = null
            if (generation != toneGeneration) return@Runnable
            if (customSignalPlayer !== player) return@Runnable
            releaseCustomSignalPlayer()
        }
        customSignalStopRunnable = runnable
        mainHandler.postDelayed(runnable, ToneGenerator.CUSTOM_SIGNAL_MAX_DURATION_MS)
    }

    private fun duckMusicForCustomSignal(volume: Float) {
        if (musicDuckedBySignal) return
        val music = mediaPlayer ?: return
        if (!music.safeIsPlaying) return
        cancelVolumeAnimator()
        musicDuckedBySignal = true
        volumeAnimator = ValueAnimator.ofFloat(1f, 0.5f).apply {
            duration = 140
            addUpdateListener { animator ->
                if (mediaPlayer === music) {
                    val level = (animator.animatedValue as Float) * volume
                    music.safeSetVolume(level)
                }
            }
            start()
        }
    }

    private fun restoreMusicAfterCustomSignal(volume: Float) {
        if (!musicDuckedBySignal) return
        musicDuckedBySignal = false
        val music = mediaPlayer ?: return
        if (!music.safeIsPlaying) return
        cancelVolumeAnimator()
        volumeAnimator = ValueAnimator.ofFloat(0.5f, 1f).apply {
            duration = 250
            addUpdateListener { animator ->
                if (mediaPlayer === music) {
                    val level = (animator.animatedValue as Float) * volume
                    music.safeSetVolume(level)
                }
            }
            start()
        }
    }

    private fun cancelTonePlayback() {
        toneGeneration++
        toneTrack?.let(::releaseToneTrack)
        releaseCustomSignalPlayer(restoreMusic = true)
    }

    private fun speakInterval(name: String) {
        if (!AppSettingsStore.settings.value.voiceEnabled) return
        val phaseIndex = currentIndex
        serviceScope.launch {
            if (activeTemplateId == null || currentIndex != phaseIndex || isPaused) return@launch
            if (SpeechEngine.isReady()) {
                SpeechEngine.speak(name, TextToSpeech.QUEUE_FLUSH, "interval-$currentIndex")
            } else {
                pendingSpeech = name
                pendingSpeechIndex = phaseIndex
                SpeechEngine.onReady { success ->
                    serviceScope.launch { flushPendingSpeech(success) }
                }
            }
        }
    }

    private fun flushPendingSpeech(success: Boolean) {
        if (!success) {
            pendingSpeech = null
            pendingSpeechIndex = -1
            return
        }
        if (completionSpeechPending) return
        val speech = pendingSpeech ?: return
        if (!AppSettingsStore.settings.value.voiceEnabled ||
            activeTemplateId == null ||
            currentIndex != pendingSpeechIndex ||
            isPaused
        ) {
            pendingSpeech = null
            pendingSpeechIndex = -1
            return
        }
        SpeechEngine.speak(speech, TextToSpeech.QUEUE_FLUSH, "interval-$currentIndex")
        pendingSpeech = null
        pendingSpeechIndex = -1
    }

    private fun speakCountdown(secondsRemaining: Int) {
        if (!AppSettingsStore.settings.value.voiceEnabled) return
        val word = when (secondsRemaining) {
            3 -> "Три"; 2 -> "Два"; 1 -> "Один"; else -> return
        }
        val phaseIndex = currentIndex
        mainHandler.post {
            if (SpeechEngine.isReady() && !isPaused && currentIndex == phaseIndex) {
                SpeechEngine.speak(word, TextToSpeech.QUEUE_ADD, "countdown-$currentIndex-$secondsRemaining")
            }
        }
    }

    private fun speakWorkoutCompletion() {
        if (!completionSpeechPending) return
        val utteranceId = "workout-complete-$completionSpeechGeneration"
        completionUtteranceId = utteranceId
        if (SpeechEngine.isReady()) {
            deliverCompletionSpeech(utteranceId)
        } else {
            SpeechEngine.onReady { success ->
                serviceScope.launch {
                    if (completionUtteranceId != utteranceId) return@launch
                    if (!success) {
                        onCompletionSpeechFinished(utteranceId)
                    } else if (completionSpeechPending) {
                        deliverCompletionSpeech(utteranceId)
                    }
                }
            }
        }
    }

    private fun deliverCompletionSpeech(utteranceId: String) {
        if (completionUtteranceId != utteranceId) return
        val result = SpeechEngine.speak(
            "Тренировка завершена",
            TextToSpeech.QUEUE_FLUSH,
            utteranceId
        )
        if (result == TextToSpeech.ERROR) {
            Log.e(TAG, "Unable to speak workout completion")
            onCompletionSpeechFinished(utteranceId)
        }
    }

    private fun onCompletionSpeechFinished(utteranceId: String) {
        if (completionUtteranceId != utteranceId) return
        completionUtteranceId = null
        completionSpeechPending = false
        completionSpeechFinished = true
        finishWorkoutIfReady()
    }

    private fun finishWorkoutIfReady() {
        if (!completionPersistenceFinished || !completionSpeechFinished) return
        releaseMediaResources()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseMediaResources(keepTextToSpeech: Boolean = false) {
        toneGeneration++
        pendingSpeech = null
        pendingSpeechIndex = -1
        val release = {
            cancelVolumeAnimator()
            requestedAudioUri = null
            releasePlayerSafely()
            toneTrack?.let(::releaseToneTrack)
            releaseCustomSignalPlayer()
            if (!keepTextToSpeech) {
                SpeechEngine.stop()
            }
            audioFocusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
            audioFocusRequest = null
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            release()
        } else {
            mainHandler.post(release)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        // Если сервис уничтожается, пока сессия ещё активна (не через
        // ACTION_STOP — например, внешним stopService), закрываем её как
        // прерванную системой: completedAt остаётся null (тренировка не
        // завершилась), а флаг interrupted отличает это от остановки
        // пользователем. Должно быть ДО serviceScope.cancel(), иначе launch
        // не выполнится. NonCancellable гарантирует, что корутина
        // доживёт до конца даже после отмены scope.
        if (activeTemplateId != null) {
            val logId = activeSessionLogId
            val startedAt = sessionStartedAt
            val completedAt = System.currentTimeMillis()
            val intervalIndex = currentIndex
            val partialSeconds = if (intervalIndex in intervals.indices) {
                val planned = intervals[intervalIndex].durationSeconds.coerceAtLeast(0)
                (planned - timeRemaining).coerceIn(0, planned)
            } else {
                0
            }
            val completedIntervals = intervalCounted.count { it }
            val lastIntervalIndex =
                if (intervals.isEmpty()) -1 else currentIndex.coerceIn(0, intervals.lastIndex)
            activeTemplateId = null
            activeSessionLogId = null
            if (logId != null) {
                serviceScope.launch(Dispatchers.IO + NonCancellable) {
                    if (intervalIndex in intervals.indices) {
                        persistIntervalResult(
                            logId = logId,
                            intervalIndex = intervalIndex,
                            actualSeconds = partialSeconds,
                            wasSkipped = false,
                            completedIntervals = completedIntervals
                        )
                    }
                    finalizeSession(
                        logId = logId,
                        startedAt = startedAt,
                        completedAt = completedAt,
                        completed = false,
                        interrupted = true,
                        completedIntervals = completedIntervals,
                        lastIntervalIndex = lastIntervalIndex
                    )
                }
            }
        }

        super.onDestroy()
        timerJob?.cancel()
        serviceScope.cancel()
        if (wakeLock?.isHeld == true) wakeLock?.release()
        releaseMediaResources()
        SpeechEngine.setUtteranceProgressListener(null)
        SpeechEngine.clearPendingCallbacks()
    }
}