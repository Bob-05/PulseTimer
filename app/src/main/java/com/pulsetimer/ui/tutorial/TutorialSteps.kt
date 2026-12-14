package com.pulsetimer.ui.tutorial

import com.pulsetimer.data.AppSettings

/**
 * Шаг обучения.
 *
 * `targetKey == null` — шаг без привязки к элементу: подсказка показывается
 * по центру экрана, без «дырки» в затемнении. Так делаются вводный и
 * итоговый шаги, а также рассказ о том, что видно на других экранах.
 *
 * @param icon значок в кружке рядом с заголовком; `null` — подсказка без значка.
 * @param pressTarget шаг-переход: перед ним обучение прокручивает экран к цели,
 *   а по кнопке «Далее» само «нажимает» её, чтобы провести пользователя на
 *   другой экран (открыть редактор, настройки, запустить тренировку).
 * @param actionLabel подпись основной кнопки на шаге-переходе; `null` — «Далее».
 *   У шага-перехода подпись обязательна: иначе кнопка «Далее» нажимала бы элемент
 *   за пользователя, ничем не отличаясь от обычного перехода между подсказками.
 * @param scrimAlpha своя прозрачность затемнения на этом шаге; `null` — общая для
 *   всего обучения. Экран идущей тренировки просит затемнение светлее, иначе за
 *   ним не разглядеть бегущий таймер.
 */
data class TutorialStep(
    val targetKey: String?,
    val icon: TutorialIcon? = null,
    val title: String,
    val text: String,
    val pressTarget: Boolean = false,
    val actionLabel: String? = null,
    val scrimAlpha: Float? = null
) {
    init {
        // Невалидное состояние ловим при создании шага, а не при показе: набор
        // шагов — это данные, и падать на них лучше в тесте, чем в подсказке.
        require(!pressTarget || actionLabel != null) {
            "Шаг-переход «$title» должен нести подпись кнопки (actionLabel)"
        }
    }
}

/**
 * Экран, которому принадлежит шаг: префикс ключа цели (`main.`, `settings.`…).
 * Пустая строка — шаг по центру, без привязки к экрану.
 *
 * По нему обучение решает, доступна ли кнопка «Назад»: возврат на предыдущий
 * экран тур не выполняет, поэтому шаг назад предлагается только внутри одного
 * экрана.
 */
internal val TutorialStep.screenPrefix: String
    get() = targetKey?.substringBefore('.')?.let { prefix -> "$prefix." } ?: ""


/**
 * Тексты интерактивного обучения.
 *
 * Основной набор — [guidedTour]: сквозной тур, который сам ведёт пользователя
 * с главного экрана в редактор, настройки и идущую тренировку. Дополнительные
 * наборы ([SETTINGS_SCREEN], [EDITOR_SCREEN], [EXECUTION_SCREEN]) показываются
 * при первом заходе на экран, если тур его не затронул (см. [TutorialTrigger]).
 */
object TutorialSteps {

    /**
     * Финальный шаг: подсказка по центру экрана, без привязки к элементу.
     *
     * Тур заканчивается на главном экране: демонстрационную тренировку он
     * завершает сам (см. [workoutProcessSteps]), а без тренировок и вовсе не
     * покидает главный экран. Поэтому затемнение здесь обычное, как на
     * остальных шагах, — витрина идущего отсчёта осталась позади.
     */
    private val tourEnd = TutorialStep(
        targetKey = null,
        icon = TutorialIcon.DONE,
        title = "Готово!",
        text = "Обучение закончилось. Тренировку можно вести по часам и по " +
            "голосовым подсказкам: когда интервалы закончатся, появится экран " +
            "результатов, а запись попадёт в «Настройки → История тренировок». " +
            "Повторить обучение можно там же, в разделе «Справка»."
    )

    /**
     * Сквозной тур: обучение само прокручивает экраны, раскрывает группы
     * настроек и «нажимает» нужные кнопки, чтобы показать приложение целиком.
     *
     * @param hasWorkouts есть ли хотя бы одна тренировка: без неё показывать
     *   редактор и запуск нечего — тур ограничивается главным экраном.
     */
    fun guidedTour(hasWorkouts: Boolean): List<TutorialStep> = buildList {
        add(
            TutorialStep(
                targetKey = null,
                icon = TutorialIcon.PULSE,
                title = "Добро пожаловать в PulseTimer",
                text = "Проведу по всему приложению: покажу тренировки, запуск, " +
                    "редактор интервалов и настройки. Обучение можно пропустить " +
                    "в любой момент."
            )
        )
        add(
            TutorialStep(
                targetKey = TutorialTargets.ADD_TEMPLATE,
                icon = TutorialIcon.ADD,
                title = "Создайте тренировку",
                text = "Кнопка «+» в шапке создаёт новую карточку. Название, значок, " +
                    "интервалы и оформление настраиваются в самой карточке."
            )
        )
        if (!hasWorkouts) {
            add(
                TutorialStep(
                    targetKey = null,
                    icon = TutorialIcon.CARD,
                    title = "Карточек пока нет",
                    text = "Как только появится первая тренировка, покажу её карточку, " +
                        "редактор интервалов, настройки и запуск отсчёта."
                )
            )
            add(tourEnd)
            return@buildList
        }

        // --- Главный экран: карточка, её действия и переход в редактор ---
        add(
            TutorialStep(
                targetKey = TutorialTargets.CARD,
                icon = TutorialIcon.CARD,
                title = "Карточка тренировки",
                text = "Тренировка состоит из интервалов: у каждого своё название, " +
                    "длительность, цвет, фон и мелодия. Карточки листаются свайпом."
            )
        )
        add(
            TutorialStep(
                targetKey = TutorialTargets.CARD_ACTIONS,
                icon = TutorialIcon.MENU,
                title = "Действия с карточкой",
                text = "Меню «⋮» в шапке карточки открывает настройки тренировки, " +
                    "интервалы и удаление. Удаление убирает карточку вместе с " +
                    "интервалами, записи в истории сохраняются."
            )
        )
        add(
            TutorialStep(
                targetKey = TutorialTargets.CARD_EDIT,
                icon = TutorialIcon.INTERVALS,
                title = "Откроем интервалы",
                text = "«Изменить» под лентой открывает редактор интервалов: покажу, " +
                    "как они собираются. Нажму за вас.",
                pressTarget = true,
                actionLabel = "Открыть интервалы"
            )
        )
        // --- Модалка «Интервалы»: строки, действия и добавление ---
        add(intervalsRowStep)
        add(intervalsActionsStep)
        add(intervalsAddStep)
        add(
            TutorialStep(
                targetKey = TutorialTargets.INTERVALS_CLOSE,
                icon = TutorialIcon.BACK,
                title = "Вернёмся к списку",
                text = "Интервалы посмотрели — закрываю лист и возвращаюсь на " +
                    "главный экран.",
                pressTarget = true,
                actionLabel = "К списку тренировок"
            )
        )

        // --- Настройки: пройдём по секциям экрана и вернёмся назад ---
        add(
            TutorialStep(
                targetKey = TutorialTargets.SETTINGS_ICON,
                icon = TutorialIcon.SETTINGS,
                title = "Заглянем в настройки",
                text = "В шапке живут настройки: звук, вибрация, тема и история " +
                    "тренировок. Открою их за вас.",
                pressTarget = true,
                actionLabel = "Открыть настройки"
            )
        )
        add(
            TutorialStep(
                targetKey = TutorialTargets.SETTINGS_APP_GROUP,
                icon = TutorialIcon.NOTIFICATIONS,
                title = "Настройки приложения",
                text = "Уведомления о ходе тренировки, тема оформления и анимации " +
                    "интерфейса — всё на одном экране."
            )
        )
        add(
            TutorialStep(
                targetKey = TutorialTargets.SETTINGS_WORKOUT_GROUP,
                icon = TutorialIcon.SOUND,
                title = "Настройки тренировок",
                text = "Звуковые сигналы, голосовой помощник, громкость и вибрация — " +
                    "в том числе свои аудиофайлы вместо стандартных сигналов."
            )
        )
        add(
            TutorialStep(
                targetKey = TutorialTargets.SETTINGS_HISTORY,
                icon = TutorialIcon.HISTORY,
                title = "История тренировок",
                text = "Здесь копятся завершённые тренировки: нажмите на запись — " +
                    "откроется разбор по интервалам: план, факт и пропуски."
            )
        )
        add(
            TutorialStep(
                targetKey = TutorialTargets.SETTINGS_TUTORIAL,
                icon = TutorialIcon.TUTORIAL,
                title = "Повтор обучения",
                text = "Если что-то забудется, обучение можно запустить заново " +
                    "отсюда: тур начнётся с главного экрана и пройдёт по всем разделам."
            )
        )
        add(
            TutorialStep(
                targetKey = TutorialTargets.SETTINGS_BACK,
                icon = TutorialIcon.BACK,
                title = "Возвращаемся",
                text = "Настройки посмотрели — иду обратно к тренировкам.",
                pressTarget = true,
                actionLabel = "К тренировкам"
            )
        )

        // --- Запуск тренировки и экран отсчёта ---
        add(
            TutorialStep(
                targetKey = TutorialTargets.START,
                icon = TutorialIcon.START,
                title = "Запустим тренировку",
                text = "Кнопка «СТАРТ» включает отсчёт — запущу первую тренировку. " +
                    "Таймер продолжает идти даже при выключенном экране.",
                pressTarget = true,
                actionLabel = "Начать тренировку"
            )
        )
        // --- Идущая тренировка: отсчёт, перелистывание, пауза, завершение ---
        // Тренировку тур запустил сам (шаг «Запустим тренировку») и сам же её
        // завершает: иначе пользователь остался бы в отсчёте, который включило
        // обучение, а не он.
        addAll(workoutProcessSteps(finishWorkout = true))
        add(tourEnd)
    }

    /**
     * Шаги про модалку «Интервалы», общие для тура и для подсказок при первом
     * заходе: рассказ про перетаскивание, меню ⋮ и пресеты должен совпадать,
     * иначе две версии одного текста расходятся при первой же правке.
     */
    private val intervalsRowStep = TutorialStep(
        targetKey = TutorialTargets.INTERVALS_ROW,
        icon = TutorialIcon.INTERVALS,
        title = "Интервалы",
        text = "Строка показывает название и время интервала. Перетащите её за " +
            "ручку слева, чтобы изменить порядок, или нажмите, чтобы открыть " +
            "настройки интервала."
    )

    private val intervalsActionsStep = TutorialStep(
        targetKey = TutorialTargets.INTERVALS_ACTIONS,
        icon = TutorialIcon.MENU,
        title = "Правка и копирование",
        text = "Кнопка «⋮» открывает действия: изменить, дублировать, " +
            "переместить выше или ниже и удалить."
    )

    private val intervalsAddStep = TutorialStep(
        targetKey = TutorialTargets.INTERVALS_ADD,
        icon = TutorialIcon.ADD,
        title = "Новый интервал",
        text = "Пресеты «Работа», «Отдых» и «Работа + отдых» подставляют время " +
            "из ваших интервалов, а ниже появляются собственные — их можно " +
            "добавить одним нажатием. «Свой интервал» открывает форму с нуля."
    )

    /** «Настройки»: уведомления, внешний вид, тренировка и история. */
    val SETTINGS_SCREEN: List<TutorialStep> = listOf(
        TutorialStep(
            targetKey = null,
            icon = TutorialIcon.SETTINGS,
            title = "Настройки",
            text = "Здесь собрано всё, что влияет на тренировки: уведомления, " +
                "внешний вид, звук и история. Пробегусь по главному."
        ),
        TutorialStep(
            targetKey = TutorialTargets.SETTINGS_NOTIFICATIONS,
            icon = TutorialIcon.NOTIFICATIONS,
            title = "Уведомления",
            text = "С разрешением на уведомления прогресс и кнопки «Пауза» / «Пропустить» " +
                "доступны прямо в шторке — удобно, когда экран выключен."
        ),
        TutorialStep(
            targetKey = TutorialTargets.SETTINGS_APP_GROUP,
            icon = TutorialIcon.APPEARANCE,
            title = "Внешний вид",
            text = "Тема приложения (светлая, тёмная или системная), анимированные " +
                "фоны и один из 7 переходов между интервалами."
        ),
        TutorialStep(
            targetKey = TutorialTargets.SETTINGS_WORKOUT_GROUP,
            icon = TutorialIcon.WORKOUT,
            title = "Настройки тренировок",
            text = "Звук сигнала и голосовой помощник, громкость, свои аудиофайлы " +
                "и профиль вибрации. Всё это можно переопределить внутри интервала."
        ),
        TutorialStep(
            targetKey = TutorialTargets.SETTINGS_HISTORY,
            icon = TutorialIcon.HISTORY,
            title = "История тренировок",
            text = "Каждая тренировка сохраняется автоматически. Откройте экран " +
                "и нажмите на запись — откроется разбор по интервалам: план, факт " +
                "и пропуски."
        ),
        TutorialStep(
            targetKey = TutorialTargets.SETTINGS_TUTORIAL,
            icon = TutorialIcon.TUTORIAL,
            title = "Повтор обучения",
            text = "Отсюда можно запустить это обучение заново — на главном экране, " +
                "в настройках, редакторе и на экране идущей тренировки."
        )
    )

    /** Модалка «Интервалы»: строки, их действия и пресеты добавления. */
    val INTERVALS_SCREEN: List<TutorialStep> = listOf(
        TutorialStep(
            targetKey = null,
            icon = TutorialIcon.INTERVALS,
            title = "Интервалы тренировки",
            text = "Соберём тренировку: интервалы, их порядок и оформление. " +
                "Кнопки «Сохранить» нет — изменения пишутся сразу."
        ),
        intervalsRowStep,
        intervalsActionsStep,
        intervalsAddStep,
        TutorialStep(
            targetKey = null,
            icon = TutorialIcon.DONE,
            title = "Готово!",
            text = "Закройте лист и нажмите «СТАРТ» — тренировка запустится " +
                "с текущим набором интервалов."
        )
    )

    /** Экран идущей тренировки: отсчёт и управление, таймер при этом не встаёт. */
    val EXECUTION_SCREEN: List<TutorialStep> = buildList {
        add(
            TutorialStep(
                targetKey = null,
                icon = TutorialIcon.PULSE,
                title = "Тренировка идёт",
                text = "Покажу, как вести тренировку и что делать между интервалами. " +
                    "Обучение не останавливает отсчёт — можно двигаться дальше или " +
                    "сразу нажать «Пропустить».",
                scrimAlpha = LIGHT_TUTORIAL_SCRIM_ALPHA
            )
        )
        addAll(workoutProcessSteps())
    }

    /**
     * Шаги про саму тренировку: отсчёт, перелистывание интервалов, управление,
     * пауза и завершение.
     *
     * Набор общий для сквозного тура и для подсказок при первом заходе на экран
     * отсчёта: процесс тренировки должен рассказываться одинаково. Два шага —
     * переходы: обучение само «нажимает» паузу, а следующим шагом возвращает
     * отсчёт, поэтому паузу пользователь не только читает, но и видит.
     *
     * @param finishWorkout закрыть ли тренировку по окончании рассказа. Так делает
     *   сквозной тур: отсчёт запустило само обучение (шаг «Запустим тренировку»),
     *   и оставить его идущим нельзя — пользователь вернулся бы к экрану отсчёта,
     *   который включил тур. Тогда последний шаг становится переходом: обучение
     *   само «нажимает» «✕» и возвращается на главный экран. Подсказки при первом
     *   заходе на экран отсчёта закрывать чужую тренировку не должны, поэтому там
     *   `false`.
     */
    private fun workoutProcessSteps(finishWorkout: Boolean = false): List<TutorialStep> = listOf(
        TutorialStep(
            targetKey = TutorialTargets.EXECUTION_TIMER,
            icon = TutorialIcon.TIMER,
            title = "Идёт отсчёт",
            text = "Название интервала, его номер и время до конца. Смена интервала " +
                "сопровождается сигналом, вибрацией и голосовой подсказкой, а сам " +
                "отсчёт не останавливается даже при выключенном экране.",
            scrimAlpha = LIGHT_TUTORIAL_SCRIM_ALPHA
        ),
        TutorialStep(
            targetKey = TutorialTargets.EXECUTION_SWIPE,
            icon = TutorialIcon.SWIPE,
            title = "Перелистывание интервалов",
            text = "Свайп влево пропускает интервал, вправо — возвращает предыдущий. " +
                "Смена идёт с выбранным переходом: меняются цвет, фон, мелодия и " +
                "видео, если оно задано у интервала.",
            scrimAlpha = LIGHT_TUTORIAL_SCRIM_ALPHA
        ),
        TutorialStep(
            targetKey = TutorialTargets.EXECUTION_CONTROLS,
            icon = TutorialIcon.CONTROLS,
            title = "Управление",
            text = "Слева — возврат к предыдущему интервалу, в центре — пауза, " +
                "справа — «Пропустить». Те же кнопки есть в карточке уведомления, " +
                "так что тренировкой можно управлять с выключенным экраном.",
            scrimAlpha = LIGHT_TUTORIAL_SCRIM_ALPHA
        ),
        TutorialStep(
            targetKey = TutorialTargets.EXECUTION_PAUSE,
            icon = TutorialIcon.PAUSE,
            title = "Проверим паузу",
            text = "Нажму паузу за вас: отсчёт остановится, а оставшееся время " +
                "интервала сохранится — на паузе можно подтянуть ремни или допить " +
                "воду.",
            pressTarget = true,
            actionLabel = "Пауза",
            scrimAlpha = LIGHT_TUTORIAL_SCRIM_ALPHA
        ),
        TutorialStep(
            targetKey = TutorialTargets.EXECUTION_RESUME,
            icon = TutorialIcon.START,
            title = "Продолжаем отсчёт",
            text = "Возвращаю отсчёт: время интервала не сбросилось — таймер " +
                "продолжает с той же секунды.",
            pressTarget = true,
            actionLabel = "Продолжить",
            scrimAlpha = LIGHT_TUTORIAL_SCRIM_ALPHA
        ),
        TutorialStep(
            targetKey = TutorialTargets.EXECUTION_CLOSE,
            icon = TutorialIcon.FINISH,
            title = if (finishWorkout) "Завершим тренировку" else "Завершение тренировки",
            text = if (finishWorkout) {
                "«✕» в углу останавливает тренировку и сохраняет её: план, факт и " +
                    "пропуски потом видно в «Настройки → История тренировок». " +
                    "Заканчиваю демонстрационную тренировку — оставлять отсчёт " +
                    "запущенным не буду."
            } else {
                "«✕» в углу останавливает тренировку и сохраняет её: план, факт и " +
                    "пропуски потом видно в «Настройки → История тренировок»."
            },
            pressTarget = finishWorkout,
            actionLabel = if (finishWorkout) "Завершить тренировку" else null,
            scrimAlpha = LIGHT_TUTORIAL_SCRIM_ALPHA
        )
    )
}

/**
 * Помечает обучение пройденным: главный флаг плюс флаги тех экранов, которые
 * обучение действительно показало.
 *
 * Сквозной тур без единой тренировки не доходит до редактора и экрана отсчёта —
 * и не должен «съедать» подсказки по ним: их покажет [TutorialTrigger] при
 * первом заходе на соответствующий экран.
 */
fun AppSettings.markTourCompleted(steps: List<TutorialStep>): AppSettings {
    val screens = steps.map { step -> step.screenPrefix }.toSet()
    return copy(
        tutorialCompleted = true,
        tutorialRequested = false,
        settingsTutorialCompleted = settingsTutorialCompleted ||
            TutorialTargets.PREFIX_SETTINGS in screens,
        editorTutorialCompleted = editorTutorialCompleted ||
            TutorialTargets.PREFIX_INTERVALS in screens,
        executionTutorialCompleted = executionTutorialCompleted ||
            TutorialTargets.PREFIX_EXECUTION in screens
    )
}

