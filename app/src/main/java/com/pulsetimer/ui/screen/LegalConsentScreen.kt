package com.pulsetimer.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.component.HeaderLogoHeight
import com.pulsetimer.ui.component.HeaderLogoWidth
import com.pulsetimer.ui.component.PulsePrimaryButton
import com.pulsetimer.ui.component.PulseTimerLogo
import com.pulsetimer.ui.theme.pulseColors

/**
 * Согласие с документами (макет `128:3051`).
 *
 * Логотип в шапке, заголовок 32, две карточки 18 и одна primary 56. Отказ —
 * текстом: если пользователь не принимает условия, приложение закрывается.
 */
@Composable
fun LegalConsentScreen(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PulseTimerLogo(
                width = HeaderLogoWidth,
                height = HeaderLogoHeight
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            Text(
                text = "Прежде чем начать",
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary
            )
            Text(
                text = "Прочитайте документы. Продолжая, вы подтверждаете, " +
                    "что принимаете их условия.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            LegalDocumentCard(
                title = "Политика конфиденциальности",
                subtitle = "Как приложение обращается с данными",
                onClick = onOpenPrivacy
            )
            LegalDocumentCard(
                title = "Пользовательское соглашение",
                subtitle = "Условия использования приложения",
                onClick = onOpenTerms
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PulsePrimaryButton(
                text = "Принять и продолжить",
                onClick = onAccept,
                modifier = Modifier.fillMaxWidth()
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(role = Role.Button, onClick = onDecline)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Выйти из приложения",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
    }
}

/** Карточка документа: 18, padding 16, название 16 Bold и шеврон 20. */
@Composable
private fun LegalDocumentCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}
