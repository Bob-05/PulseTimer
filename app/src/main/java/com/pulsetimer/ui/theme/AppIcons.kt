package com.pulsetimer.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Значки интерфейса, которых нет в `material-icons-core`.
 *
 * Остальные иконки приложения (`Add`, `Check`, `Close`, `MoreVert`, `PlayArrow`,
 * `Settings`, `ArrowBack`, `KeyboardArrowLeft/Right`) берутся из `Icons.*`:
 * `material-icons-core` приходит транзитивно с Material 3 и весит ~0.8 МБ.
 *
 * Библиотека `material-icons-extended` — это 34 МБ и ≈5 500 глифов, из которых
 * приложению нужны ровно два. Держать её в зависимостях ради двух значков
 * дорого: до шринка она добавляла в dex ~30 МБ, а 34-мегабайтный артефакт ещё и
 * замедлял сборку. Оба значка описаны здесь, и зависимость удалена.
 *
 * Пути — официальные Material Symbols filled на сетке 24×24, перенесены
 * дословно (тот же viewport, та же заливка, перекраска через `Icon(tint = …)`),
 * поэтому замена не меняет ни одного пикселя и остаётся вектором на любой
 * плотности экрана.
 */
object AppIcons {

    /** Пауза: две вертикальные полосы. */
    val Pause: ImageVector = filledIcon("Pause", PAUSE_PATH)

    /** Минус: горизонтальная полоса — степпер длительности интервала. */
    val Remove: ImageVector = filledIcon("Remove", REMOVE_PATH)
}

/** Размер значка по умолчанию — как у `Icons.*`. */
private val AppIconSize = 24.dp

/** Заливка цветом, который затем перекрашивает `Icon(tint = …)`. */
private fun filledIcon(name: String, path: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = AppIconSize,
        defaultHeight = AppIconSize,
        viewportWidth = 24f,
        viewportHeight = 24f
    )
        .addPath(
            pathData = addPathNodes(path),
            fill = SolidColor(Color.Black)
        )
        .build()

/** `pause`: M6,19 h4 V5 H6 z M14,5 v14 h4 V5 h-4 z */
private const val PAUSE_PATH =
    "M6,19 L10,19 L10,5 L6,5 Z M14,5 L14,19 L18,19 L18,5 Z"

/** `remove`: M19,13 H5 v-2 h14 v2 z */
private const val REMOVE_PATH =
    "M19,13 L5,13 L5,11 L19,11 Z"
