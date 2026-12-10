package com.pulsetimer.ui.component

import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Геометрия перетаскивания строки в листе «Интервалы».
 *
 * Здесь только арифметика, не зависящая от Compose: её проверяют обычным
 * JVM-тестом, без эмулятора. Состояние жеста и предпросмотр порядка живут в
 * самом листе — им нужен снапшот-стейт, чтобы лента перерисовывалась.
 */

/**
 * Позиция, на которую встанет перетаскиваемая строка.
 *
 * Считается по шагу ленты, а не по координатам соседей: порог переключения —
 * ровно половина шага, поэтому строка «переезжает» при пересечении центра
 * соседа и не дрожит на границе. Стоимость — O(1) на событие жеста: ни
 * `layoutInfo`, ни поиска по списку здесь нет, границы видимой части приходят
 * аргументами.
 *
 * Цель дополнительно зажимается в `minIndex..maxIndex`: видимый диапазон важен
 * и при автопрокрутке — строка не должна уезжать за обрезку ленты. Палец может
 * уйти и за края списка — тогда целью становится крайняя видимая строка.
 * После каждого шага автопрокрутки вызывающий код пересчитывает цель, поэтому
 * прокрутка «продвигает» цель вместе с содержимым ленты.
 *
 * @param startIndex позиция строки в момент начала жеста.
 * @param dragDeltaPx полное смещение строки: палец плюс автопрокрутка.
 * @param rowStepPx расстояние между слотами строк (высота + зазор) в пикселях.
 * @param count количество интервалов в ленте.
 * @param minIndex первый видимый индекс — нижняя граница цели.
 * @param maxIndex последний видимый индекс — верхняя граница цели.
 */
internal fun resolveDropIndex(
    startIndex: Int,
    dragDeltaPx: Float,
    rowStepPx: Float,
    count: Int,
    minIndex: Int = 0,
    maxIndex: Int = count - 1
): Int {
    if (count <= 0) return 0
    val lastIndex = count - 1
    val start = startIndex.coerceIn(0, lastIndex)
    val lowerBound = minIndex.coerceIn(0, lastIndex)
    val upperBound = maxIndex.coerceIn(lowerBound, lastIndex)
    // Шаг не измерен (лента ещё не разложена) — двигать некуда, оставляем как есть.
    if (rowStepPx <= 0f) return start.coerceIn(lowerBound, upperBound)
    val steps = (dragDeltaPx / rowStepPx).roundToInt()
    return (start + steps).coerceIn(lowerBound, upperBound)
}

/**
 * Шаг ленты в пикселях: расстояние между слотами двух первых видимых строк.
 *
 * Измеряется один раз на старте жеста, а не задаётся константой: если в макете
 * поменяется высота строки или зазор, порог переключения останется верным.
 * Пока лента не разложена (меньше двух видимых строк), используется
 * [fallbackPx] — сумма высоты строки и зазора из дизайна.
 */
internal fun measureRowStepPx(listState: LazyListState, fallbackPx: Float): Float {
    val visible = listState.layoutInfo.visibleItemsInfo
    if (visible.size < 2) return fallbackPx
    val step = abs(visible[1].offset - visible[0].offset)
    return if (step > 0) step.toFloat() else fallbackPx
}

/**
 * Нужно ли зафиксировать позицию прокрутки перед перестановкой.
 *
 * `LazyColumn` запоминает первый видимый элемент по ключу и после перестановки
 * прокручивает ленту, чтобы он остался первым. Если это перетаскиваемая строка,
 * лента должна остаться на месте, иначе содержимое прыгает под пальцем на целую
 * строку. Перед перестановкой вызывающий код фиксирует позицию по индексу и
 * этим отключает «якорение» на один кадр.
 *
 * @param currentIndex позиция перетаскиваемой строки в предпросмотре.
 * @param firstVisibleIndex индекс первого видимого элемента ленты.
 */
internal fun needsScrollPinBeforeMove(currentIndex: Int, firstVisibleIndex: Int): Boolean =
    currentIndex == firstVisibleIndex

/**
 * Смещение автопрокрутки за один кадр, пока строку держат у края ленты.
 *
 * Строка не должна упираться в край списка: когда её центр входит в крайнюю
 * зону [edgeZonePx], лента начинает ехать, и цель перетаскивания «продвигается»
 * вместе с содержимым. Считается по центру, а не по краю строки: последняя
 * видимая строка и так стоит вплотную к краю, и по краю прокрутка включалась бы
 * сразу после нажатия на ручку — без единого движения пальца.
 *
 * Скорость растёт линейно с глубиной захода в зону и ограничена
 * [maxSpeedPxPerSecond], а шаг за кадр считается по времени кадра — поэтому на
 * 60 и 120 Гц движение одинаковое.
 *
 * Знак результата — направление прокрутки в терминах `dispatchRawDelta`:
 * положительное значение прокручивает ленту вперёд (строки уезжают вверх),
 * отрицательное — назад. Ноль означает «у края не стоим, прокручивать нечего».
 *
 * @param rowCenterPx вертикальный центр перетаскиваемой строки.
 * @param viewportStartPx верхняя граница видимой части ленты.
 * @param viewportEndPx нижняя граница видимой части ленты.
 * @param edgeZonePx глубина крайней зоны, в которой включается прокрутка.
 * @param maxSpeedPxPerSecond скорость у самого края.
 * @param frameSeconds длительность текущего кадра в секундах.
 */
internal fun resolveAutoScrollDeltaPx(
    rowCenterPx: Float,
    viewportStartPx: Float,
    viewportEndPx: Float,
    edgeZonePx: Float,
    maxSpeedPxPerSecond: Float,
    frameSeconds: Float
): Float {
    if (frameSeconds <= 0f || edgeZonePx <= 0f || maxSpeedPxPerSecond <= 0f) return 0f
    if (viewportEndPx <= viewportStartPx) return 0f
    // Нижний край важнее верхнего: в узком окне зоны перекрываются, и без
    // приоритета прокрутка дёргалась бы в обе стороны.
    val bottomDepth = rowCenterPx - (viewportEndPx - edgeZonePx)
    if (bottomDepth > 0f) {
        return maxSpeedPxPerSecond * frameSeconds * (bottomDepth / edgeZonePx).coerceAtMost(1f)
    }
    val topDepth = (viewportStartPx + edgeZonePx) - rowCenterPx
    if (topDepth > 0f) {
        return -maxSpeedPxPerSecond * frameSeconds * (topDepth / edgeZonePx).coerceAtMost(1f)
    }
    return 0f
}
