package com.pulsetimer.util

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Адрес публичного канала разработчика в Telegram.
 *
 * Приложение остаётся полностью офлайн: ссылка открывается системным
 * `ACTION_VIEW` — в приложении Telegram, если оно установлено, иначе в браузере
 * устройства. Разрешение `INTERNET` по-прежнему не нужно, а SDK Telegram и
 * WebView в сборку не попадают.
 */
const val DEVELOPER_CHANNEL_URL = "https://t.me/channel_A111"

/**
 * Открывает канал разработчика.
 *
 * @return `true`, если система нашла приложение для открытия ссылки; `false` —
 *   Telegram и браузера нет или система не дала открыть ссылку.
 */
fun Context.openDeveloperChannel(): Boolean = runCatching {
    startActivity(Intent(Intent.ACTION_VIEW, DEVELOPER_CHANNEL_URL.toUri()))
}.isSuccess
