package com.pulsetimer.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.pulsetimer.R

/**
 * Логотип в шапке экрана: 158×46 по макету.
 *
 * Живёт в компонентах, а не в экране: логотип стоит на главном экране,
 * в настройках, согласии с документами и в документе.
 */
@Composable
fun PulseTimerLogo(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.pulsetimer_logo),
        contentDescription = "PulseTimer",
        modifier = modifier.size(width = 158.dp, height = 46.dp)
    )
}
