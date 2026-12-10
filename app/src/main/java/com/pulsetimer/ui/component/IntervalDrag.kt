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
 * Цель дополнительно зажимается в `minIndex..maxIndex`: автопрокрутки при
 * перетаскивании нет, и строка, уехавшая за обрезку ленты, просто исчезла бы с
 * экрана. Пока лента не прокручивается, видимый диапазон постоянен, поэтому
 * зажим не мешает жесту. Палец может уйти и за края списка — тогда целью
 * становится крайняя строка.
 *
 * @param startIndex позиция строки в момент начала жеста.
 * @param dragDeltaPx накопленное смещение пальца по вертикали.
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
