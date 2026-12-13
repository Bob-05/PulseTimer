package com.pulsetimer.ui.component

import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.abs
import kotlin.math.floor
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
 * прокручивает ленту, чтобы он остался первым. Перестановка сдвигает индексы
 * всех строк между старой и новой позицией, поэтому якорь съезжает всякий раз,
 * когда первый видимый элемент попал в этот диапазон. Без фиксации лента
 * прыгала бы на строку, а при автопрокрутке ещё и «уезжала» от пальца.
 *
 * @param fromIndex позиция перетаскиваемой строки.
 * @param toIndex позиция, на которую её переставляют.
 * @param firstVisibleIndex индекс первого видимого элемента ленты.
 */
internal fun needsScrollPinBeforeReorder(
    fromIndex: Int,
    toIndex: Int,
    firstVisibleIndex: Int
): Boolean {
    if (fromIndex == toIndex) return false
    val low = minOf(fromIndex, toIndex)
    val high = maxOf(fromIndex, toIndex)
    return firstVisibleIndex in low..high
}

/**
 * Позиция ленты для `requestScrollToItem` после перестановки.
 *
 * @param index индекс строки, которая должна оказаться первой видимой.
 * @param scrollOffset её смещение в пикселях (0…шаг ленты).
 */
internal data class PinnedScroll(val index: Int, val scrollOffset: Int)

/**
 * Позиция прокрутки, которая сохраняет картинку после перестановки.
 *
 * `LazyColumn` держит первую видимую строку по ключу, а перестановка сдвигает
 * индексы всех строк между старой и новой позицией на единицу. Если якорь
 * попал в этот диапазон, он «съедет» вместе с ними, и видимая часть уедет на
 * строку: при перетаскивании вниз только что отпущенная строка окажется за
 * краем ленты, хотя палец был над ней.
 *
 * Функция пересчитывает пару «индекс + смещение» так, чтобы позиция прокрутки в
 * пикселях содержимого осталась прежней, и нормализует смещение в диапазон
 * `0…шаг`: `requestScrollToItem` ждёт неотрицательное смещение.
 *
 * @param firstVisibleIndex первый видимый индекс до перестановки.
 * @param firstVisibleItemScrollOffset его смещение до перестановки.
 * @param anchorIndex индекс того же якоря после перестановки ([previewSlotIndex]).
 * @param rowStepPx расстояние между слотами строк.
 * @param itemCount количество строк в ленте.
 */
internal fun pinScrollAfterReorder(
    firstVisibleIndex: Int,
    firstVisibleItemScrollOffset: Int,
    anchorIndex: Int,
    rowStepPx: Float,
    itemCount: Int
): PinnedScroll {
    val lastIndex = (itemCount - 1).coerceAtLeast(0)
    if (rowStepPx <= 0f) {
        return PinnedScroll(
            index = anchorIndex.coerceIn(0, lastIndex),
            scrollOffset = firstVisibleItemScrollOffset.coerceAtLeast(0)
        )
    }
    // Позиция прокрутки в пикселях содержимого — та же, что была до
    // перестановки. Сдвиг индексов компенсируется сам собой: якорь переехал на
    // (firstVisibleIndex - anchorIndex) строк, и ровно на столько же сдвигается
    // его смещение, поэтому в сумме позиция не меняется.
    val contentOffset = firstVisibleIndex * rowStepPx + firstVisibleItemScrollOffset
    val normalizedIndex = floor(contentOffset / rowStepPx).toInt().coerceIn(0, lastIndex)
    val normalizedOffset = (contentOffset - normalizedIndex * rowStepPx)
        .roundToInt()
        .coerceIn(0, rowStepPx.roundToInt())
    return PinnedScroll(index = normalizedIndex, scrollOffset = normalizedOffset)
}

/**
 * Слот, в котором строка видна на экране во время перетаскивания.
 *
 * Пока строку держат, порядок данных не меняется: соседи «сдвигаются» только
 * визуально, через `graphicsLayer`, и номер слота для них считает эта функция.
 * В список порядок уходит редко — только когда слоту строки иначе не удержаться
 * в композиции, и один раз на отпускании. Иначе каждый шаг пальца переставлял бы
 * элементы в данных, а `LazyColumn` на любую смену порядка пересоздаёт контент
 * всех видимых строк и перемеряет раскладку: на автопрокрутке это 8–12
 * перестановок в секунду и кадр дороже обычного на 25%.
 *
 * Строка «под пальцем» показывает слот, в который она встанет ([toIndex]),
 * соседи между старым и новым местом — сдвинутый на один слот номер, остальные
 * — свой собственный.
 *
 * @param index собственная позиция строки в данных.
 * @param fromIndex позиция перетаскиваемой строки в начале жеста.
 * @param toIndex текущий слот цели.
 * @param active жест идёт: без него слот совпадает с позицией в данных.
 */
internal fun previewSlotIndex(
    index: Int,
    fromIndex: Int,
    toIndex: Int,
    active: Boolean
): Int {
    if (!active || fromIndex == toIndex) return index
    if (index == fromIndex) return toIndex
    return when {
        toIndex > fromIndex && index in (fromIndex + 1)..toIndex -> index - 1
        toIndex < fromIndex && index in toIndex until fromIndex -> index + 1
        else -> index
    }
}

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
 * Шаг за кадр дополнительно ограничен [maxFrameStepPx]: длинный кадр (jank,
 * трассировка, тяжёлая система) иначе увёл бы ленту сразу на несколько строк.
 * Строка под пальцем при этом «добирает» цель перестановками, которые идут
 * реже, чем прокрутка, — и `LazyColumn` успел бы убрать её из композиции,
 * оборвав жест. Предел в один шаг строки даёт перестановкам фору.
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
 * @param maxFrameStepPx предел прокрутки за один кадр (шаг строки ленты).
 */
internal fun resolveAutoScrollDeltaPx(
    rowCenterPx: Float,
    viewportStartPx: Float,
    viewportEndPx: Float,
    edgeZonePx: Float,
    maxSpeedPxPerSecond: Float,
    frameSeconds: Float,
    maxFrameStepPx: Float = Float.MAX_VALUE
): Float {
    if (frameSeconds <= 0f || edgeZonePx <= 0f || maxSpeedPxPerSecond <= 0f) return 0f
    if (viewportEndPx <= viewportStartPx) return 0f
    val stepLimit = maxFrameStepPx.coerceAtLeast(0f)
    // Нижний край важнее верхнего: в узком окне зоны перекрываются, и без
    // приоритета прокрутка дёргалась бы в обе стороны.
    val bottomDepth = rowCenterPx - (viewportEndPx - edgeZonePx)
    if (bottomDepth > 0f) {
        val speed = maxSpeedPxPerSecond * frameSeconds * (bottomDepth / edgeZonePx).coerceAtMost(1f)
        return speed.coerceAtMost(stepLimit)
    }
    val topDepth = (viewportStartPx + edgeZonePx) - rowCenterPx
    if (topDepth > 0f) {
        val speed = -maxSpeedPxPerSecond * frameSeconds * (topDepth / edgeZonePx).coerceAtMost(1f)
        return speed.coerceAtLeast(-stepLimit)
    }
    return 0f
}
