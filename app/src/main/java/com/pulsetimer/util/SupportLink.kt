package com.pulsetimer.util

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Адрес страницы добровольной поддержки разработчика (CloudTips).
 *
 * Приложение остаётся полностью офлайн: ссылка открывается в браузере устройства
 * системным `ACTION_VIEW`, поэтому разрешение `INTERNET` по-прежнему не нужно,
 * а платёжные SDK и WebView в сборку не попадают.
 */
const val CLOUDTIPS_SUPPORT_URL = "https://pay.cloudtips.ru/p/267464bb"

/**
 * Открывает страницу поддержки в браузере.
 *
 * @return `true`, если система нашла приложение для открытия ссылки; `false` —
 *   браузера нет или система не дала открыть ссылку.
 */
fun Context.openSupportPage(): Boolean = runCatching {
    startActivity(Intent(Intent.ACTION_VIEW, CLOUDTIPS_SUPPORT_URL.toUri()))
}.isSuccess
