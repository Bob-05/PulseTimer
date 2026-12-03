package com.pulsetimer.util

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Освобождает persistable URI-разрешение, если оно больше не используется.
 *
 * Нужен при работе с черновиками модальных окон: пользователь может выбрать
 * новый файл, а потом нажать «Отмена» — тогда разрешение на новый URI надо
 * вернуть системе, а старое (которое всё ещё в базе) не трогать.
 *
 * @param uriString URI, доступ к которому, возможно, пора освободить.
 * @param keep URI, который остаётся в сущности; его разрешение сохраняем.
 */
fun releasePersistedUri(
    context: Context,
    uriString: String?,
    keep: String?
) {
    if (uriString == null) return
    if (uriString == keep) return
    val parsed = runCatching { Uri.parse(uriString) }.getOrNull() ?: return
    runCatching {
        context.contentResolver.releasePersistableUriPermission(
            parsed,
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    }
}

/**
 * Забирает persistable-доступ к выбранному файлу.
 *
 * @return `true`, если доступ получен; `false` — файл недоступен или провайдер
 *   не поддерживает persistable-разрешения. Вызывающий код показывает ошибку.
 */
fun takePersistedUri(context: Context, uri: Uri): Boolean = runCatching {
    context.contentResolver.takePersistableUriPermission(
        uri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION
    )
}.isSuccess