package com.pulsetimer.data.dao

import com.pulsetimer.data.entity.IntervalEntity

/**
 * Освобождает позицию `sourceIndex + 1` для копии интервала.
 *
 * Интервалы ленты сортируются по `orderIndex ASC, id ASC`, поэтому одной
 * вставки копии с тем же `orderIndex`, что у следующего интервала, недостаточно:
 * при равных значениях порядок решил бы `id`, и более новая копия встала бы не
 * под оригиналом, а после следующего интервала. Поэтому всем интервалам ниже
 * оригинала номер увеличивается на единицу.
 *
 * Заодно номера нормализуются в `0..n-1`: «дыры» и дубли, накопившиеся в
 * `orderIndex`, исчезают, и значение не растёт бесконечно при повторном
 * дублировании.
 *
 * Строки, у которых номер не изменился, возвращаются теми же экземплярами:
 * `IntervalEntity` — `data class`, и Compose пропускает рекомпозицию строки,
 * если её параметры равны. Иначе после каждой вставки пересобиралась бы вся
 * лента, хотя сдвинулись только строки ниже оригинала.
 *
 * @param ordered интервалы тренировки в текущем порядке (`orderIndex ASC, id ASC`).
 * @param sourceIndex позиция оригинала в [ordered].
 */
internal fun shiftOrderIndexesForCopy(
    ordered: List<IntervalEntity>,
    sourceIndex: Int
): List<IntervalEntity> = ordered.mapIndexed { index, interval ->
    val orderIndex = if (index <= sourceIndex) index else index + 1
    if (interval.orderIndex == orderIndex) interval else interval.copy(orderIndex = orderIndex)
}

/**
 * Переставляет интервал в ленте: с позиции [from] на позицию [to].
 *
 * Нужна перетаскиванию ручкой: карточку отпускают на новом месте, и порядок
 * не должен зависеть от того, в какую сторону её тащили, — поэтому список
 * пересобирается «вынул и вставил», а не обменом соседей.
 *
 * Номера нормализуются в `0..n-1`. Это не косметика: лента сортируется по
 * `orderIndex ASC, id ASC`, поэтому после «дыр» и дублей, накопившихся прежними
 * перестановками, карточка встала бы не туда, куда её отпустили, — порядок
 * решил бы `id`. Нормализация заодно не даёт значению расти при каждом drag.
 *
 * Строки, чей номер не изменился, возвращаются теми же экземплярами: лента
 * рисуется из `List<IntervalEntity>`, и совпадающие `data class` Compose
 * пропускает. Без этого после drop пересобирались бы все строки, хотя съехали
 * только те, что попали между [from] и [to]. Эту же функцию вызывает
 * предпросмотр перетаскивания в листе «Интервалы», поэтому порядок на экране
 * и порядок, который запишется в БД, совпадают по построению.
 *
 * Совпадающие и невалидные индексы возвращают [ordered] как есть: цель
 * перетаскивания считается по видимым элементам, и в крайних положениях она
 * может указать на саму карточку или за пределы списка. Записывать в этом
 * случае нечего, а вызывающий код по равенству результата отличает «ничего не
 * изменилось» от реальной перестановки.
 *
 * @param ordered интервалы тренировки в текущем порядке (`orderIndex ASC, id ASC`).
 * @param from позиция перетаскиваемого интервала.
 * @param to позиция, на которую его отпустили.
 */
internal fun moveInterval(
    ordered: List<IntervalEntity>,
    from: Int,
    to: Int
): List<IntervalEntity> {
    if (from == to) return ordered
    if (from !in ordered.indices || to !in ordered.indices) return ordered

    val reordered = ordered.toMutableList()
    reordered.add(to, reordered.removeAt(from))
    return reordered.mapIndexed { index, interval ->
        if (interval.orderIndex == index) interval else interval.copy(orderIndex = index)
    }
}

/**
 * Готовит полный порядок ленты после undo удаления интервала.
 *
 * Удалённая строка получает новый id и ставится на сохранённую позицию,
 * существующие строки со следующими номерами сдвигаются на единицу,
 * а итоговая нумерация нормализуется в непрерывный диапазон.
 *
 * Строки, чей номер не изменился, возвращаются теми же экземплярами — как и в
 * остальных функциях порядка: иначе после «Отменить» Compose пересобирал бы
 * всю ленту, хотя вернулась одна строка.
 */
internal fun prepareRestoredIntervals(
    ordered: List<IntervalEntity>,
    restored: IntervalEntity
): List<IntervalEntity> {
    val targetIndex = restored.orderIndex.coerceIn(0, ordered.size)
    val result = ordered.toMutableList()
    result.add(targetIndex, restored.copy(id = 0L, orderIndex = targetIndex))
    return result.mapIndexed { index, interval ->
        if (interval.orderIndex == index) interval else interval.copy(orderIndex = index)
    }
}
