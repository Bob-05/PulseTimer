package com.pulsetimer.ui.util

/**
 * Пороги и чистые расчёты адаптивной раскладки PulseTimer.
 *
 * Здесь нет Compose-состояния: только числа и функции от размеров окна и
 * системного масштаба шрифта. Экраны читают `maxWidth`/`maxHeight` из
 * `BoxWithConstraints` и `LocalDensity.current.fontScale`, а решение принимают
 * эти функции — их же проверяет `LayoutMetricsTest` на JVM.
 *
 * Пороги выведены из геометрии макетов, а не подобраны на глаз:
 *  - карточка главного экрана в «хроме» занимает 256 dp (48 padding + 56 шапка
 *    + 48 три зазора по 16 + 48 сводка + 56 «СТАРТ»), лента — до 336 dp;
 *    итого 592 dp. Столько карточке нужно, чтобы «СТАРТ» был виден целиком;
 *  - меньше 320 dp страницы (ландшафт, сплит-скрин) растягивать нечего:
 *    карточка должна прокручиваться целиком;
 *  - экран отсчёта сжимается ниже 560 dp высоты или 360 dp ширины, а также при
 *    крупном системном шрифте: таймер `displayLarge` 96 sp перестаёт
 *    помещаться вместе с кнопками 72 dp.
 */

/** Хром карточки главного экрана без ленты интервалов: 48 + 56 + 48 + 48 + 56. */
internal const val MAIN_CARD_CHROME_DP = 256f

/** Максимальная высота ленты: пять строк по 64 dp и четыре зазора по 4 dp. */
internal const val MAIN_CARD_LIST_MAX_DP = 336f

/** Высота карточки, при которой «СТАРТ» виден целиком. */
internal const val MAIN_CARD_FITS_HEIGHT_DP = MAIN_CARD_CHROME_DP + MAIN_CARD_LIST_MAX_DP

/** Минимальная высота страницы, на которой карточку ещё имеет смысл тянуть. */
internal const val MAIN_CARD_STRETCH_MIN_DP = 320f

/** Масштаб шрифта, выше которого карточка по контенту уже не гарантирует «СТАРТ». */
internal const val COMPACT_FONT_SCALE = 1.05f

/** Высота блока точек пейджера с обычными отступами: 24 + 8 + 40. */
internal const val PAGER_DOTS_HEIGHT_DP = 72f

/** Верхний отступ страницы пейджера до карточки. */
internal const val PAGER_TOP_PADDING_DP = 16f

/** Ширина, ниже которой кнопки шапки жмутся плотнее. */
internal const val HEADER_NARROW_WIDTH_DP = 340f

/** Пороги сжатия экрана отсчёта. */
internal const val EXECUTION_COMPACT_HEIGHT_DP = 560f
internal const val EXECUTION_COMPACT_WIDTH_DP = 360f
internal const val EXECUTION_COMPACT_FONT_SCALE = 1.15f

/** Плитка значка и зазор между плитками в сетке настроек тренировки. */
internal const val ICON_TILE_DP = 56f
internal const val ICON_TILE_GAP_DP = 8f

/** Больше восьми плиток в ряд не бывает даже в макете планшета. */
internal const val ICON_MAX_TILES_PER_ROW = 8

/** Высота тела нижнего листа, ниже которой блоки добавления жмутся в один ряд. */
internal const val SHEET_CONTENT_COMPACT_HEIGHT_DP = 480f
internal const val SHEET_COMPACT_FONT_SCALE = 1.15f

/** Ширина под KPI-плитками, ниже которой три в ряд читаются плохо. */
internal const val KPI_NARROW_WIDTH_DP = 300f

/** Ширина, ниже которой четыре сегмента не помещаются в один ряд. */
internal const val SEGMENTS_MIN_ROW_WIDTH_DP = 300f

/**
 * Как раскладывать карточку тренировки на главном экране.
 *
 *  - [WRAP] — карточка по контенту, центрирование, лента не выше 336 dp: вид
 *    утверждённого макета;
 *  - [STRETCH] — карточка занимает всю высоту страницы, лента получает остаток
 *    и прокручивается внутри; «СТАРТ» остаётся на экране;
 *  - [SCROLL] — высоты совсем мало: прокручивается вся страница, лента
 *    разворачивается списком строк без вложенного скролла.
 */
internal enum class MainCardMode { WRAP, STRETCH, SCROLL }

/**
 * Режим карточки главного экрана.
 *
 * @param pageHeightDp высота страницы пейджера (без шапки и точек).
 * @param fontScale системный масштаб шрифта.
 */
internal fun resolveMainCardMode(pageHeightDp: Float, fontScale: Float): MainCardMode {
    val scale = fontScale.coerceAtLeast(1f)
    return when {
        // Констрейнт ещё не измерен: сохраняем прежнюю раскладку.
        !pageHeightDp.isFinite() || pageHeightDp <= 0f -> MainCardMode.WRAP
        pageHeightDp < MAIN_CARD_STRETCH_MIN_DP * scale -> MainCardMode.SCROLL
        pageHeightDp >= MAIN_CARD_FITS_HEIGHT_DP && fontScale <= COMPACT_FONT_SCALE ->
            MainCardMode.WRAP
        else -> MainCardMode.STRETCH
    }
}

/**
 * Сжимать ли отступы точек пейджера.
 *
 * Считается по высоте всего блока «пейджер + точки»: если при обычных отступах
 * странице не хватает до 592 dp, точки отдают 24 dp карточке.
 */
internal fun pagerDotsCompact(blockHeightDp: Float, fontScale: Float): Boolean {
    if (!blockHeightDp.isFinite() || blockHeightDp <= 0f) return false
    val pageWithRegularDots = blockHeightDp - PAGER_DOTS_HEIGHT_DP - PAGER_TOP_PADDING_DP
    return pageWithRegularDots < MAIN_CARD_FITS_HEIGHT_DP || fontScale > COMPACT_FONT_SCALE
}

/** Зазор между кнопками шапки: 12 dp обычно и 8 dp на узком экране. */
internal fun headerActionsGapDp(widthDp: Float): Float =
    if (widthDp.isFinite() && widthDp < HEADER_NARROW_WIDTH_DP) 8f else 12f

/** Раскладка экрана отсчёта. */
internal enum class ExecutionMode { REGULAR, COMPACT }

/** Сжимать ли экран отсчёта (таймер `displayLarge` и кнопки 72 dp). */
internal fun resolveExecutionMode(
    widthDp: Float,
    heightDp: Float,
    fontScale: Float
): ExecutionMode = if (
    (heightDp.isFinite() && heightDp < EXECUTION_COMPACT_HEIGHT_DP) ||
    (widthDp.isFinite() && widthDp < EXECUTION_COMPACT_WIDTH_DP) ||
    fontScale > EXECUTION_COMPACT_FONT_SCALE
) {
    ExecutionMode.COMPACT
} else {
    ExecutionMode.REGULAR
}

/** Сжимать ли тело нижнего листа: блоки добавления идут одним рядом. */
internal fun isSheetContentCompact(heightDp: Float, fontScale: Float): Boolean =
    (heightDp.isFinite() && heightDp < SHEET_CONTENT_COMPACT_HEIGHT_DP) ||
        fontScale > SHEET_COMPACT_FONT_SCALE

/** Сколько плиток значков влезает в ряд при доступной ширине. */
internal fun iconTilesPerRow(availableWidthDp: Float): Int {
    if (!availableWidthDp.isFinite() || availableWidthDp <= 0f) return 1
    val fitted = ((availableWidthDp + ICON_TILE_GAP_DP) / (ICON_TILE_DP + ICON_TILE_GAP_DP))
        .toInt()
    return fitted.coerceIn(1, ICON_MAX_TILES_PER_ROW)
}

/** Раскладывать ли KPI-плитки истории в две колонки вместо трёх. */
internal fun isKpiRowNarrow(widthDp: Float): Boolean =
    widthDp.isFinite() && widthDp < KPI_NARROW_WIDTH_DP

/** Раскладывать ли четыре сегмента в два ряда по два. */
internal fun areSegmentsTwoRows(widthDp: Float): Boolean =
    widthDp.isFinite() && widthDp < SEGMENTS_MIN_ROW_WIDTH_DP
