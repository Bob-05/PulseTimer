package com.pulsetimer.ui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.theme.pulseColors
import com.pulsetimer.ui.theme.sheetShape

/**
 * Модальное окно приложения: затемнение, нижний лист и слоты содержимого
 * и нижней панели кнопок.
 *
 * Почему не `ModalBottomSheet`: тот открывается в отдельном окне, а слой
 * интерактивного обучения живёт в окне активности. Подсветка целей считает
 * координаты в оконной системе, поэтому модалка обязана быть в том же окне,
 * иначе обучение подсвечивало бы пустое место. Здесь всё рисуется в общем
 * `Box` экрана, а затемнение перехватывает нажатия.
 *
 * Геометрия — из макета `128:945`: лист `screenBackground` с радиусом 24,
 * ручка 56×5 цвета границы, шапка 68 с заголовком 28 и закрытием 44 на
 * `inset`, футер с отступами 20/24/24/24.
 *
 * @param title заголовок окна.
 * @param onDismiss закрытие без сохранения: крестик, тап по затемнению и
 *   системный «Назад».
 * @param footer нижняя панель с кнопками «Отмена» / основное действие.
 * @param headerActionModifier модификатор крестика — через него экран вешает
 *   цель обучения на кнопку закрытия.
 */
@Composable
fun PulseTimerModal(
    title: String,
    onDismiss: () -> Unit,
    footer: @Composable () -> Unit = {},
    headerActionModifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val scrimInteraction = remember { MutableInteractionSource() }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = 220))
    }

    BackHandler(onBack = onDismiss)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value }
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss
                )
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .graphicsLayer {
                    translationY = (1f - progress.value) * size.height
                },
            shape = MaterialTheme.sheetShape,
            color = colors.screenBackground,
            contentColor = colors.textPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                SheetHandle()
                SheetHeader(
                    title = title,
                    onClose = onDismiss,
                    actionModifier = headerActionModifier
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    content = content
                )
                footer()
            }
        }
    }
}


/** Ручка листа: полоска 56×5 цвета границы по центру, отступ сверху 16. */
@Composable
private fun SheetHandle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 5.dp)
                .clip(CircleShape)
                .background(MaterialTheme.pulseColors.border)
        )
    }
}

/**
 * Шапка листа: заголовок 28 и закрытие 44 на `inset`.
 *
 * Крестик стоит на подложке, как в макете, и остаётся тап-зоной 44 — рядом
 * с ним ничего нет, поэтому промахнуться сложно.
 */
@Composable
private fun SheetHeader(
    title: String,
    onClose: () -> Unit,
    actionModifier: Modifier
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(MaterialTheme.shapes.small)
                .background(colors.inset)
                .clickable(role = Role.Button, onClick = onClose)
                .then(actionModifier),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Закрыть",
                tint = colors.textSecondary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Задержка перед записью правок в листах с автосохранением.
 *
 * Текстовые поля меняются на каждую букву, а Room пишет сущность целиком: без
 * паузы один набор названия давал бы десятки UPDATE. Дискретные выборы ждут ту
 * же паузу — на экране это незаметно, а закрытие листа дописывает отложенную
 * правку сразу (см. `persist` в `close`).
 */
internal const val SHEET_AUTOSAVE_DEBOUNCE_MILLIS = 400L

/**
 * Нижняя панель модального окна: «Отмена» текстом слева от основного действия.
 *
 * «Отмена» всегда доступна, даже если сохранение заблокировано валидацией:
 * из листа с ошибкой нужно уметь выйти. `onCancel = null` — режим
 * автосохранения: отменять нечего, остаётся одна кнопка «Готово».
 */
@Composable
fun ModalFooter(
    onCancel: (() -> Unit)?,
    onSave: () -> Unit,
    saveEnabled: Boolean = true,
    saveLabel: String = "Сохранить"
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onCancel != null) {
            PulseTextButton(text = "Отмена", onClick = onCancel)
        }
        PulsePrimaryButton(
            text = saveLabel,
            onClick = onSave,
            enabled = saveEnabled,
            height = 52.dp
        )
    }
}
