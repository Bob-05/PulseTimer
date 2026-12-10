package com.pulsetimer.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pulsetimer.R

/** Габариты логотипа по макету — 158×46. */
val LogoWidth: Dp = 158.dp
val LogoHeight: Dp = 46.dp

/**
 * Логотип в шапке экрана — на 30% меньше макетного (~110.6×32.2).
 *
 * Пропорции ассета сохраняются: обе стороны умножаются на один коэффициент.
 * Высота шапки при этом не меняется, поэтому марка не спорит с кнопками 48.
 */
val HeaderLogoWidth: Dp = LogoWidth * 0.7f
val HeaderLogoHeight: Dp = LogoHeight * 0.7f

/** Высота шапки главного экрана без системных инсетов. */
val HeaderHeight: Dp = 80.dp

/** Отступ содержимого шапки: 32 сверху и 24 по бокам. */
val HeaderTopPadding: Dp = 32.dp
val HeaderSidePadding: Dp = 24.dp

/**
 * Место логотипа в координатах экрана.
 *
 * Нужно анимации запуска: марка должна сесть ровно туда, где её нарисует экран,
 * иначе на стыке виден сдвиг.
 */
data class LogoSlot(
    val left: Dp,
    val top: Dp,
    val width: Dp = HeaderLogoWidth,
    val height: Dp = HeaderLogoHeight
)

/**
 * Место логотипа в шапке при заданном отступе системного бара.
 *
 * [centeredInHeader] — шапка 80 с выравниванием содержимого по центру (главный
 * экран). Экран согласия ставит логотип сразу под отступом, без фиксированной
 * высоты, поэтому там `false`.
 */
fun headerLogoSlot(statusBarTop: Dp, centeredInHeader: Boolean): LogoSlot {
    val centeredOffset = if (centeredInHeader) {
        (HeaderHeight - HeaderTopPadding - HeaderLogoHeight) / 2
    } else {
        0.dp
    }
    return LogoSlot(
        left = HeaderSidePadding,
        top = statusBarTop + HeaderTopPadding + centeredOffset
    )
}

/**
 * Логотип: 158×46 по макету.
 *
 * Живёт в компонентах, а не в экране: логотип стоит на главном экране,
 * в настройках, согласии с документами и в документе. Размер на входе в
 * приложение крупнее, поэтому ширина и высота — параметры. Шапки экранов
 * передают [HeaderLogoWidth] и [HeaderLogoHeight].
 */
@Composable
fun PulseTimerLogo(
    modifier: Modifier = Modifier,
    width: Dp = LogoWidth,
    height: Dp = LogoHeight
) {
    Image(
        painter = painterResource(R.drawable.pulsetimer_logo),
        contentDescription = "PulseTimer",
        modifier = modifier.size(width = width, height = height)
    )
}

