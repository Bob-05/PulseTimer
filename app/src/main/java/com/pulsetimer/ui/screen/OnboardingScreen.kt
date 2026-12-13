package com.pulsetimer.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pulsetimer.ui.component.PulsePrimaryButton
import com.pulsetimer.ui.component.PulseProgressBar
import com.pulsetimer.ui.component.PulseTimerLogo
import com.pulsetimer.ui.theme.INTERVAL_COLOR_BERRY
import com.pulsetimer.ui.theme.INTERVAL_COLOR_GOLD
import com.pulsetimer.ui.theme.INTERVAL_COLOR_MINT
import com.pulsetimer.ui.theme.PulseTimerColors
import com.pulsetimer.ui.theme.WorkoutIcons
import com.pulsetimer.ui.theme.intervalTone
import com.pulsetimer.ui.theme.pulseColors
import kotlinx.coroutines.launch

/**
 * Цвет шага онбординга. В макетах у каждого шага свой акцент: точки пунктов и
 * активная точка индикатора красятся им же, поэтому семьи, а не конкретный цвет.
 */
private enum class StepAccent { ACCENT, BERRY, MINT, GOLD }

/** Превью шага: мини-панель вместо иллюстрации. */
private enum class StepPreview { BRAND, TEMPLATES, INTERVALS, WORKOUT, SETTINGS }

private data class OnboardingStep(
    val title: String,
    val description: String,
    val bullets: List<String>,
    val accent: StepAccent,
    val preview: StepPreview
)

/** Пять шагов из макетов `128:2394…128:2720`. */
private val onboardingSteps = listOf(
    OnboardingStep(
        title = "Добро пожаловать",
        description = "Интервальный таймер, который работает без интернета и рекламы.",
        bullets = listOf(
            "Работает без интернета",
            "Без рекламы и подписок",
            "Данные остаются на устройстве"
        ),
        accent = StepAccent.ACCENT,
        preview = StepPreview.BRAND
    ),
    OnboardingStep(
        title = "Создавайте шаблоны",
        description = "Тренировка с нуля за пару минут: значок, название, интервалы.",
        bullets = listOf(
            "Выберите значок и название",
            "Добавьте описание",
            "В комплекте «Табата» и «Круговая»"
        ),
        accent = StepAccent.BERRY,
        preview = StepPreview.TEMPLATES
    ),
    OnboardingStep(
        title = "Настраивайте интервалы",
        description = "У каждой фазы свой цвет, фон и музыка.",
        bullets = listOf(
            "Длительность от 1 до 3600 секунд",
            "Порядок меняется перетаскиванием",
            "Фон и музыка — для тренировки и фазы"
        ),
        accent = StepAccent.MINT,
        preview = StepPreview.INTERVALS
    ),
    OnboardingStep(
        title = "Запускайте тренировку",
        description = "Таймер продолжает работать в фоне и при выключенном экране.",
        bullets = listOf(
            "Управление из шторки уведомлений",
            "Голосовые подсказки и вибрация",
            "Свайп между интервалами"
        ),
        accent = StepAccent.GOLD,
        preview = StepPreview.WORKOUT
    ),
    OnboardingStep(
        title = "Настройте под себя",
        description = "Звук, вибрация, тема и анимации — в одном месте.",
        bullets = listOf(
            "3 профиля вибрации на тренировку",
            "6 встроенных сигналов и возможность добавить свой",
            "7 вариантов смены интервала"
        ),
        accent = StepAccent.ACCENT,
        preview = StepPreview.SETTINGS
    )
)

/** Цвет акцента шага из палитры текущей темы. */
private fun PulseTimerColors.accentOf(accent: StepAccent): Color = when (accent) {
    StepAccent.ACCENT -> this.accent
    StepAccent.BERRY -> berry
    StepAccent.MINT -> mint
    StepAccent.GOLD -> gold
}

/**
 * Онбординг: пять шагов, счётчик, точки-индикатор и одна primary.
 *
 * Радиальные градиенты и эмодзи-иллюстрации из прежней версии убраны: превью
 * шага — мини-панели из тех же токенов, что и настоящие экраны.
 */
@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    onSkip: () -> Unit
) {
    val colors = MaterialTheme.pulseColors
    val pagerState = rememberPagerState(pageCount = { onboardingSteps.size })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Верх: счётчик шага и «Пропустить».
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${(pagerState.currentPage + 1).toString().padStart(2, '0')} / " +
                    onboardingSteps.size.toString().padStart(2, '0'),
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clickable(role = Role.Button, onClick = onSkip)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Пропустить",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            OnboardingPageContent(step = onboardingSteps[page])
        }

        // Низ: индикатор из пяти точек и primary 56.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                onboardingSteps.forEachIndexed { index, step ->
                    val active = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .width(if (active) 24.dp else 8.dp)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) colors.accentOf(step.accent) else colors.border
                            )
                    )
                }
            }
            val isLast = pagerState.currentPage == onboardingSteps.lastIndex
            PulsePrimaryButton(
                text = if (isLast) "Начать" else "Далее",
                onClick = {
                    if (isLast) {
                        onComplete()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Содержимое шага: превью-панель, заголовок, описание и пункты с точками. */
@Composable
private fun OnboardingPageContent(step: OnboardingStep) {
    val colors = MaterialTheme.pulseColors
    // Шаг прокручивается: на низком экране и при крупном шрифте пункты не
    // помещаются между счётчиком и кнопкой «Далее».
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        StepPreviewPanel(
            preview = step.preview,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 12.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = step.title,
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary
            )
            Text(
                text = step.description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                step.bullets.forEach { bullet ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(colors.accentOf(step.accent))
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }
    }
}

/** Мини-панель шага: показывает, о чём речь, на тех же токенах, что и экраны. */
@Composable
private fun StepPreviewPanel(preview: StepPreview, modifier: Modifier = Modifier) {
    when (preview) {
        StepPreview.BRAND -> BrandPreview(modifier)
        StepPreview.TEMPLATES -> TemplatesPreview(modifier)
        StepPreview.INTERVALS -> IntervalsPreview(modifier)
        StepPreview.WORKOUT -> WorkoutPreview(modifier)
        StepPreview.SETTINGS -> SettingsPreview(modifier)
    }
}

/** Шаг 1: панель бренда с логотипом. */
@Composable
private fun BrandPreview(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(140.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.pulseColors.card),
        contentAlignment = Alignment.Center
    ) {
        PulseTimerLogo()
    }
}

/** Шаг 2: три плитки шаблонов — как в карточке на главном экране. */
@Composable
private fun TemplatesPreview(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TemplatePreviewTile(
            icon = WorkoutIcons.vector(WorkoutIcons.DUMBBELL),
            title = "Табата",
            meta = "8 раундов",
            modifier = Modifier.weight(1f)
        )
        TemplatePreviewTile(
            icon = WorkoutIcons.vector(WorkoutIcons.TIMER),
            title = "Круговая",
            meta = "5 фаз",
            modifier = Modifier.weight(1f)
        )
        TemplatePreviewTile(
            icon = Icons.Default.Add,
            title = "Своя",
            meta = "с нуля",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun TemplatePreviewTile(
    icon: ImageVector,
    title: String,
    meta: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(colors.inset)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.purple,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary
        )
        Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

/** Шаг 3: три строки интервалов на тинте своего цвета. */
@Composable
private fun IntervalsPreview(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IntervalPreviewRow(name = "Подготовка", time = "10 с", colorHex = INTERVAL_COLOR_GOLD)
        IntervalPreviewRow(name = "Работа", time = "20 с", colorHex = INTERVAL_COLOR_BERRY)
        IntervalPreviewRow(name = "Отдых", time = "10 с", colorHex = INTERVAL_COLOR_MINT)
    }
}

@Composable
private fun IntervalPreviewRow(name: String, time: String, colorHex: String) {
    val tone = MaterialTheme.pulseColors.intervalTone(colorHex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(MaterialTheme.shapes.small)
            .background(tone.container)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            color = tone.content,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = time,
            style = MaterialTheme.typography.titleSmall,
            color = tone.content
        )
    }
}

/** Шаг 4: фаза, таймер, прогресс и три кнопки управления. */
@Composable
private fun WorkoutPreview(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Работа",
                style = MaterialTheme.typography.labelMedium,
                color = colors.berryOnContainer
            )
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(colors.border)
            )
            Text(
                text = "3 из 8",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }
        Text(
            text = "00:14",
            style = MaterialTheme.typography.headlineLarge,
            color = colors.textPrimary
        )
        PulseProgressBar(progress = 0.6f, color = colors.berryOnContainer)
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreviewCircle(container = colors.inset) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            PreviewCircle(container = colors.accent, size = 40.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 12.dp)
                            .clip(CircleShape)
                            .background(colors.onAccent)
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 4.dp, height = 12.dp)
                            .clip(CircleShape)
                            .background(colors.onAccent)
                    )
                }
            }
            PreviewCircle(container = colors.inset) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun PreviewCircle(
    container: Color,
    size: Dp = 32.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/** Шаг 5: мини-панель настроек — строки с тумблерами. */
@Composable
private fun SettingsPreview(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.pulseColors
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(colors.card)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PreviewSettingRow(label = "Звук", checked = true)
        PreviewSettingRow(label = "Вибрация", checked = true)
        PreviewSettingRow(label = "Тема", checked = false)
    }
}

@Composable
private fun PreviewSettingRow(label: String, checked: Boolean) {
    val colors = MaterialTheme.pulseColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(colors.accent)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(26.dp)
                .clip(CircleShape)
                .background(if (checked) colors.accent else colors.border),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .padding(3.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (checked) colors.onAccent else colors.textSecondary)
            )
        }
    }
}
