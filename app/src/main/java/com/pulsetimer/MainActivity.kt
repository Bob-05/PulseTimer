package com.pulsetimer

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.pulsetimer.data.AppSettingsStore
import com.pulsetimer.data.database.AppDatabase
import com.pulsetimer.debug.LaunchFrameMonitor
import com.pulsetimer.debug.isDebuggableBuild
import com.pulsetimer.speech.SpeechEngine
import com.pulsetimer.ui.component.LogoSlot
import com.pulsetimer.ui.component.headerLogoSlot
import com.pulsetimer.ui.navigation.Screen
import com.pulsetimer.ui.screen.ExecutionScreen
import com.pulsetimer.ui.screen.HistoryScreen
import com.pulsetimer.ui.screen.LegalConsentScreen
import com.pulsetimer.ui.screen.LegalDocumentScreen
import com.pulsetimer.ui.screen.LaunchAnimationScreen
import com.pulsetimer.ui.screen.MainScreen
import com.pulsetimer.ui.screen.OnboardingScreen
import com.pulsetimer.ui.screen.SettingsScreen
import com.pulsetimer.ui.theme.PulseTimerTheme
import com.pulsetimer.ui.tutorial.CoachMarkOverlay
import com.pulsetimer.ui.tutorial.TutorialController
import com.pulsetimer.viewmodel.TimerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    private var launchAnimationShown = false

    /**
     * Кадровый замер окна запуска. Живёт только в отладочной сборке и только
     * на том старте процесса, где показывается анимация.
     */
    private var launchFrameMonitor: LaunchFrameMonitor? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* результат не важен: сервис продолжит работать в любом случае,
         но карточка в шторке появится только при granted = true */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        launchAnimationShown = savedInstanceState?.getBoolean(
            STATE_LAUNCH_ANIMATION_SHOWN
        ) ?: false
        enableEdgeToEdge()
        AppSettingsStore.initialize(this)
        // Прогрев базы до первого кадра. Первый запрос тренировок запускается из
        // композиции главного экрана, а открытие файла SQLite (проверка схемы и
        // миграции) приходилось ровно на окно анимации запуска: пелена ждала
        // сигнал `contentReady`. Здесь база открывается на IO параллельно с
        // построением первого кадра, а `getDatabase` — синглтон, поэтому
        // ViewModel получит уже открытый инстанс. Ошибку глотаем: реальный
        // показ данных всё равно идёт своим путём и обработает её сам.
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                AppDatabase.getDatabase(applicationContext).timerDao().getAllTemplatesOnce()
            }
        }
        // Кадровый замер ставится до первого кадра: слушатель окна собирает
        // окно запуска целиком и печатает сводку в onFinished анимации.
        if (!launchAnimationShown && isDebuggableBuild()) {
            launchFrameMonitor = LaunchFrameMonitor.install(window)
        }
        setContent {
            // Настройки читаются до первого кадра: от них зависит тема экрана
            // запуска, иначе в светлой теме он остаётся тёмным.
            val settings by AppSettingsStore.settings.collectAsStateWithLifecycle()

            // Экран запуска — слой поверх настоящего экрана, а не отдельная
            // ветка композиции: только так марка может «сесть» в шапку, а
            // контент проявиться из-под неё без вспышки между состояниями.
            var showLaunchAnimation by remember {
                mutableStateOf(!launchAnimationShown)
            }
            if (showLaunchAnimation) {
                // Флаг выставляется сразу: если процесс умрёт посреди анимации,
                // при следующем старте она не повторится.
                launchAnimationShown = true
            }

            // Разрешение на уведомления запрашиваем ТОЛЬКО после того,
            // как пользователь явно принял политику и соглашение.
            LaunchedEffect(settings.legalConsentAccepted) {
                if (settings.legalConsentAccepted) {
                    requestNotificationPermissionIfNeeded()
                }
            }

            // Голосовой движок греем только когда анимация запуска уже ушла с
            // экрана и не на главном потоке. Конструктор TextToSpeech делает
            // bindService и IPC, а готовность (`language`, `audioAttributes`)
            // приходит колбэком на main — это кадры, которые нужны марке.
            // К старту тренировки движок всё равно успевает подняться.
            LaunchedEffect(settings.voiceEnabled, showLaunchAnimation) {
                if (!settings.voiceEnabled || showLaunchAnimation) return@LaunchedEffect
                withContext(Dispatchers.Default) {
                    SpeechEngine.warmUp(this@MainActivity)
                }
            }

            PulseTimerTheme(themeName = settings.theme) {
                // startDestination фиксируем на момент первой композиции.
                // Иначе Navigation Compose пересоздаст граф при смене флага
                // согласия и сбросит стек. От него же зависит, куда сядет марка
                // после анимации запуска.
                val startDestination = remember {
                    val initial = AppSettingsStore.settings.value
                    when {
                        !initial.legalConsentAccepted -> Screen.LegalConsent.route
                        !initial.onboardingCompleted -> Screen.Onboarding.route
                        else -> Screen.Main.route
                    }
                }

                // Признак «экран под пеленой отрисовал первый кадр». От него
                // зависит старт таймлайна: волна не должна делить кадры с
                // композицией карточки тренировки.
                //
                // Сигнал приходит только у главного экрана: за ним стоят Room и
                // пейджер. Согласию и онбордингу ждать нечего — там флаг уже
                // поднят, и волна стартует сразу.
                val contentReady = remember {
                    mutableStateOf(startDestination != Screen.Main.route)
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Обучение живёт на этом уровне: слой coach marks рисуется
                    // поверх графа навигации, поэтому подсветка работает
                    // одинаково на всех экранах, а сами экраны только
                    // регистрируют свои цели, планы их показа и действия.
                    // Корутины обучения живут вместе с активностью: они водят
                    // пользователя по экранам, раскрывают блоки и прокручивают списки.
                    //
                    // Активность переживает поворот (см. configChanges в манифесте):
                    // иначе тур обрывался бы на середине — контроллер создаётся через
                    // remember и вместе с композицией терял бы и шаги, и реестр целей.
                    val tutorialScope = rememberCoroutineScope()
                    val tutorial = remember { TutorialController(tutorialScope) }

                    // Обучение перекрывает интерфейс: системный «Назад» делает шаг
                    // назад по подсказкам, а не выходит из приложения. На первом
                    // шаге и после смены экрана он закрывает обучение.
                    BackHandler(enabled = tutorial.isRunning) { tutorial.handleBack() }

                    // Контент не двигаем и не масштабируем: марка на входе должна
                    // совпасть с логотипом в шапке пиксель в пиксель, иначе на
                    // стыке виден сдвиг. Появление обеспечивает пелена запуска.
                    Box(modifier = Modifier.fillMaxSize()) {
                        val navController = rememberNavController()

                        NavHost(
                            navController = navController,
                            startDestination = startDestination
                        ) {
                            composable(Screen.LegalConsent.route) {
                                LegalConsentScreen(
                                    onAccept = {
                                        AppSettingsStore.update {
                                            it.copy(legalConsentAccepted = true)
                                        }
                                        val next =
                                            if (AppSettingsStore.settings.value.onboardingCompleted) {
                                                Screen.Main.route
                                            } else {
                                                Screen.Onboarding.route
                                            }
                                        navController.navigate(next) {
                                            popUpTo(Screen.LegalConsent.route) { inclusive = true }
                                        }
                                    },
                                    onDecline = { finish() },
                                    onOpenPrivacy = {
                                        navController.navigate(
                                            Screen.LegalDocument.routeFor(
                                                Screen.LegalDocument.TYPE_PRIVACY
                                            )
                                        )
                                    },
                                    onOpenTerms = {
                                        navController.navigate(
                                            Screen.LegalDocument.routeFor(
                                                Screen.LegalDocument.TYPE_TERMS
                                            )
                                        )
                                    }
                                )
                            }

                            composable(Screen.Onboarding.route) {
                                OnboardingScreen(
                                    onComplete = {
                                        finishOnboarding(navController) {
                                            AppSettingsStore.update {
                                                it.copy(onboardingCompleted = true)
                                            }
                                        }
                                    },
                                    onSkip = {
                                        finishOnboarding(navController) {
                                            AppSettingsStore.update {
                                                it.copy(onboardingCompleted = true)
                                            }
                                        }
                                    }
                                )
                            }

                            composable(Screen.Main.route) {
                                MainScreen(
                                    tutorial = tutorial,
                                    // Пока запуск на экране, обучение не стартует:
                                    // его задержка в 600 мс приходилась ровно на
                                    // посадку марки и монтировала поверх неё
                                    // полноэкранный подсвечивающий слой.
                                    launchInProgress = showLaunchAnimation,
                                    onContentReady = { contentReady.value = true },
                                    onStartClick = { templateId, templateName ->
                                        navController.navigate(
                                            "${Screen.Execution.route}/$templateId/${Uri.encode(templateName)}"
                                        )
                                    },
                                    onSettingsClick = {
                                        navController.navigate(Screen.Settings.route)
                                    }
                                )
                            }

                            composable(Screen.Settings.route) {
                                SettingsScreen(
                                    tutorial = tutorial,
                                    onBack = { navController.popBackStack() },
                                    onShowOnboarding = {
                                        navController.navigate(Screen.Onboarding.route)
                                    },
                                    onOpenPrivacy = {
                                        navController.navigate(
                                            Screen.LegalDocument.routeFor(
                                                Screen.LegalDocument.TYPE_PRIVACY
                                            )
                                        )
                                    },
                                    onOpenTerms = {
                                        navController.navigate(
                                            Screen.LegalDocument.routeFor(
                                                Screen.LegalDocument.TYPE_TERMS
                                            )
                                        )
                                    },
                                    onOpenHistory = {
                                        navController.navigate(Screen.History.route)
                                    }
                                )
                            }

                            composable(
                                route = "${Screen.Execution.route}/{templateId}/{templateName}",
                                enterTransition = { fadeIn(tween(180)) },
                                exitTransition = { fadeOut(tween(150)) },
                                popEnterTransition = { fadeIn(tween(180)) },
                                popExitTransition = { fadeOut(tween(150)) }
                            ) { backStackEntry ->
                                val templateId = backStackEntry.arguments
                                    ?.getString("templateId")?.toLongOrNull() ?: 0L
                                val templateName = Uri.decode(
                                    backStackEntry.arguments?.getString("templateName") ?: ""
                                )
                                ExecutionScreen(
                                    tutorial = tutorial,
                                    templateId = templateId,
                                    templateName = templateName,
                                    onOpenHistory = {
                                        navController.navigate(Screen.History.route)
                                    },
                                    onFinish = {
                                        navController.navigate(Screen.Main.route) {
                                            popUpTo(Screen.Main.route) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable(Screen.History.route) {
                                val timerViewModel: TimerViewModel = viewModel()
                                HistoryScreen(
                                    onBack = { navController.popBackStack() },
                                    onRepeatWorkout = { log ->
                                        timerViewModel.startTimer(
                                            log.templateId,
                                            log.templateName
                                        )
                                        navController.navigate(
                                            "${Screen.Execution.route}/" +
                                                "${log.templateId}/${Uri.encode(log.templateName)}"
                                        )
                                    }
                                )
                            }

                            composable(
                                route = "${Screen.LegalDocument.route}/{${Screen.LegalDocument.ARG_TYPE}}"
                            ) { backStackEntry ->
                                val type = backStackEntry.arguments
                                    ?.getString(Screen.LegalDocument.ARG_TYPE)
                                    ?: Screen.LegalDocument.TYPE_PRIVACY
                                LegalDocumentScreen(
                                    type = type,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                        }

                        // Запуск рисуется поверх навигации, но под слоем обучения:
                        // пелена уходит, марка садится в шапку, и только после
                        // этого оверлей снимается — стыка не видно.
                        if (showLaunchAnimation) {
                            LaunchAnimationScreen(
                                target = launchLogoTarget(startDestination),
                                contentReady = contentReady,
                                onFinished = {
                                    launchFrameMonitor?.finishAndLog("launch")
                                    launchAnimationShown = true
                                    showLaunchAnimation = false
                                }
                            )
                        }
                    }

                    // Слой обучения — сосед контента, а не его часть: координаты
                    // целей приходят в оконной системе, поэтому подсветка не
                    // зависит от прокрутки и переходов. Затемнение тут ни при чём —
                    // контент под ним продолжает жить (таймер тренировки идёт).
                    if (tutorial.isRunning) {
                        CoachMarkOverlay(controller = tutorial)
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean(STATE_LAUNCH_ANIMATION_SHOWN, launchAnimationShown)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        // Если активность закрыли посреди запуска, сводка кадров всё равно
        // должна попасть в logcat: иначе замер терялся бы ровно в тех прогонах,
        // где пользователь быстро ушёл с экрана.
        launchFrameMonitor?.finishAndLog("destroyed")
        launchFrameMonitor = null
        super.onDestroy()
    }

    /**
     * На Android 13+ (API 33+) для показа уведомлений foreground-сервиса
     * требуется runtime-разрешение POST_NOTIFICATIONS. Запрашиваем его
     * только после того, как пользователь явно принял согласие с документами.
     */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/**
 * Куда «садится» марка после анимации запуска.
 *
 * Координаты повторяют шапку целевого экрана: главный центрирует логотип в
 * шапке 80, согласие ставит его сразу под отступом. На онбординге логотипа в
 * шапке нет — там марка просто гаснет (`null`).
 */
@Composable
private fun launchLogoTarget(startDestination: String): LogoSlot? = when (startDestination) {
    Screen.Main.route -> headerLogoSlot(
        statusBarTop = WindowInsets.statusBars
            .asPaddingValues()
            .calculateTopPadding(),
        centeredInHeader = true
    )

    Screen.LegalConsent.route -> headerLogoSlot(
        statusBarTop = WindowInsets.safeDrawing
            .asPaddingValues()
            .calculateTopPadding(),
        centeredInHeader = false
    )

    else -> null
}

private const val STATE_LAUNCH_ANIMATION_SHOWN = "launch_animation_shown"

/**
 * Завершение онбординга.
 *
 *  - первый запуск: стек = [Onboarding], previousBackStackEntry == null →
 *    navigate(Main) с очисткой Onboarding;
 *  - вызов из настроек: стек = [Main, Settings, Onboarding] →
 *    popBackStack() возвращает в Settings, второго Main не создаётся.
 */
private fun finishOnboarding(
    navController: NavHostController,
    persist: () -> Unit
) {
    persist()
    if (navController.previousBackStackEntry == null) {
        navController.navigate(Screen.Main.route) {
            popUpTo(Screen.Onboarding.route) { inclusive = true }
        }
    } else {
        navController.popBackStack()
    }
}