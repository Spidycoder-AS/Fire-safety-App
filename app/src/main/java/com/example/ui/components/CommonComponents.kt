package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.FireExtinguisher
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RunCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CourseCategory
import com.example.data.model.DayActivity
import com.example.data.remote.AuthenticatedMediaLoader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector? = null,
    val unselectedIcon: ImageVector? = null,
    val testTag: String,
    @DrawableRes val selectedIconRes: Int? = null,
    @DrawableRes val unselectedIconRes: Int? = null
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    COURSES(
        "courses",
        "Courses",
        Icons.AutoMirrored.Rounded.MenuBook,
        Icons.AutoMirrored.Outlined.MenuBook,
        "nav_courses"
    ),
    TESTS(
        route = "mock_tests",
        label = "Tests",
        testTag = "nav_tests",
        selectedIconRes = R.drawable.ic_exam_filled,
        unselectedIconRes = R.drawable.ic_exam_outlined
    ),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
}

fun categoryIcon(category: CourseCategory): ImageVector = when (category) {
    CourseCategory.FIRE_PREVENTION -> Icons.Rounded.LocalFireDepartment
    CourseCategory.EXTINGUISHING_EQUIPMENT -> Icons.Rounded.FireExtinguisher
    CourseCategory.INDUSTRIAL_SAFETY -> Icons.Rounded.Engineering
    CourseCategory.FIRST_AID -> Icons.Rounded.MedicalServices
    CourseCategory.EMERGENCY_RESPONSE -> Icons.Rounded.RunCircle
}

@Composable
fun CategoryIconBadge(
    category: CourseCategory,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val accentBg = when (category) {
        CourseCategory.FIRE_PREVENTION -> colors.secondaryContainer
        CourseCategory.EXTINGUISHING_EQUIPMENT -> colors.primaryContainer
        CourseCategory.INDUSTRIAL_SAFETY -> colors.surfaceContainerLow
        CourseCategory.FIRST_AID -> colors.tertiaryContainer
        CourseCategory.EMERGENCY_RESPONSE -> colors.primaryContainer
    }
    val accentTint = when (category) {
        CourseCategory.FIRE_PREVENTION -> colors.onSecondaryContainer
        CourseCategory.EXTINGUISHING_EQUIPMENT -> colors.primary
        CourseCategory.INDUSTRIAL_SAFETY -> colors.primary
        CourseCategory.FIRST_AID -> colors.tertiary
        CourseCategory.EMERGENCY_RESPONSE -> colors.primary
    }

    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(size * 0.28f),
        color = accentBg,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = null,
                tint = accentTint,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

@Composable
fun rememberCourseThumbnail(
    thumbnailUrl: String?,
    thumbnailStoragePath: String?
): ImageBitmap? {
    val context = LocalContext.current
    val state = androidx.compose.runtime.produceState<ImageBitmap?>(
        initialValue = null,
        key1 = thumbnailUrl,
        key2 = thumbnailStoragePath
    ) {
        value = AuthenticatedMediaLoader.loadCourseThumbnail(
            context = context,
            thumbnailUrl = thumbnailUrl,
            thumbnailStoragePath = thumbnailStoragePath
        )?.asImageBitmap()
    }
    return state.value
}

@Composable
fun CourseIllustrationBanner(
    category: CourseCategory,
    title: String,
    subtitle: String,
    badgeText: String,
    thumbnailUrl: String? = null,
    thumbnailStoragePath: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val startColor = colors.primary
    val endColor = colors.primaryContainer
    val highlightCircle = colors.onPrimary.copy(alpha = 0.14f)
    val accentCircle = colors.secondary.copy(alpha = 0.25f)
    val thumbnailBitmap = rememberCourseThumbnail(thumbnailUrl, thumbnailStoragePath)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.primary,
        shadowElevation = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(startColor, endColor)))
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = highlightCircle,
                    radius = size.height * 0.65f,
                    center = Offset(size.width * 0.92f, size.height * 0.18f)
                )
                drawCircle(
                    color = accentCircle,
                    radius = size.height * 0.35f,
                    center = Offset(size.width * 0.85f, size.height * 0.85f)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier.size(64.dp)
                ) {
                    if (thumbnailBitmap != null) {
                        Image(
                            bitmap = thumbnailBitmap,
                            contentDescription = "$title thumbnail",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    StatusPill(
                        text = badgeText,
                        containerColor = colors.surface.copy(alpha = 0.92f),
                        contentColor = colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onPrimary.copy(alpha = 0.95f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CircularProgressGauge(
    progressFraction: Float,
    centerLabel: String,
    caption: String,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.outline,
    size: Dp = 84.dp,
    strokeWidth: Dp = 9.dp,
    modifier: Modifier = Modifier
) {
    val target = progressFraction.coerceIn(0f, 1f)
    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(target) {
        animatedProgress.animateTo(
            targetValue = target,
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
        )
    }
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            val sweep = animatedProgress.value
            if (sweep > 0f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Open 240-degree horseshoe gauge inspired by the Learning Stats cards in the visual reference.
 */
@Composable
fun HorseshoeStatGauge(
    progressFraction: Float,
    valueText: String,
    label: String,
    icon: ImageVector,
    activeColor: Color,
    trackColor: Color = MaterialTheme.colorScheme.outline,
    size: Dp = 104.dp,
    strokeWidth: Dp = 9.dp,
    modifier: Modifier = Modifier
) {
    val target = progressFraction.coerceIn(0f, 1f)
    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(target) {
        animatedProgress.animateTo(
            targetValue = target,
            animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing)
        )
    }
    val colors = MaterialTheme.colorScheme
    val initialFontSizeSp = remember(valueText, size) {
        val base = when {
            valueText.length <= 3 -> 20f
            valueText.length <= 5 -> 17.5f
            valueText.length <= 7 -> 14.5f
            else -> 12.5f
        }
        val sizeScale = (size.value / 104f).coerceIn(0.82f, 1.15f)
        (base * sizeScale).coerceIn(11f, 22f)
    }
    var valueFontSizeSp by remember(valueText, size) { mutableFloatStateOf(initialFontSizeSp) }
    val innerHorizontalPadding = strokeWidth + 6.dp

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = trackColor,
                startAngle = 145f,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            val sweep = animatedProgress.value
            if (sweep > 0f) {
                // Soft outer accent halo for depth
                drawArc(
                    color = activeColor.copy(alpha = 0.16f),
                    startAngle = 145f,
                    sweepAngle = 250f * sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx + 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = activeColor,
                    startAngle = 145f,
                    sweepAngle = 250f * sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = innerHorizontalPadding)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = valueFontSizeSp.sp,
                    lineHeight = (valueFontSizeSp + 3f).sp,
                    fontWeight = FontWeight.ExtraBold
                ),
                color = colors.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (result.didOverflowWidth && valueFontSizeSp > 10.5f) {
                        valueFontSizeSp = (valueFontSizeSp - 0.8f).coerceAtLeast(10.5f)
                    }
                }
            )
            if (label.isNotBlank()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Multi-ring concentric arc gauge inspired by the Learning Performance card in the visual reference,
 * rendered strictly in Primary Blue, Action Yellow, and Success Green.
 */
@Composable
fun ConcentricPerformanceRings(
    outerProgress: Float,
    middleProgress: Float,
    innerProgress: Float,
    size: Dp = 112.dp,
    modifier: Modifier = Modifier
) {
    val outerTarget = outerProgress.coerceIn(0f, 1f)
    val middleTarget = middleProgress.coerceIn(0f, 1f)
    val innerTarget = innerProgress.coerceIn(0f, 1f)
    val animOuter = remember { Animatable(0f) }
    val animMid = remember { Animatable(0f) }
    val animInner = remember { Animatable(0f) }
    LaunchedEffect(outerTarget, middleTarget, innerTarget) {
        launch {
            animOuter.animateTo(
                targetValue = outerTarget,
                animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing)
            )
        }
        launch {
            animMid.animateTo(
                targetValue = middleTarget,
                animationSpec = tween(durationMillis = 820, delayMillis = 75, easing = FastOutSlowInEasing)
            )
        }
        launch {
            animInner.animateTo(
                targetValue = innerTarget,
                animationSpec = tween(durationMillis = 900, delayMillis = 150, easing = FastOutSlowInEasing)
            )
        }
    }
    val colors = MaterialTheme.colorScheme
    val trackColor = colors.outline
    val outerColor = colors.primary
    val midColor = colors.secondary
    val innerColor = colors.tertiary

    Canvas(modifier = modifier.size(size)) {
        val strokePx = 8.dp.toPx()
        val gapPx = 5.dp.toPx()
        val rings = listOf(
            Triple(0f, animOuter.value, outerColor),
            Triple(strokePx + gapPx, animMid.value, midColor),
            Triple((strokePx + gapPx) * 2f, animInner.value, innerColor)
        )
        rings.forEach { (offsetStep, progress, color) ->
            val inset = strokePx / 2f + offsetStep
            val arcDim = (this.size.minDimension - inset * 2f).coerceAtLeast(1f)
            val arcSize = Size(arcDim, arcDim)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (progress > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 270f * progress,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
    }
}

/**
 * Clean weekly activity pill bar chart with subtle track background and highlighted today bar.
 */
@Composable
fun WeeklyActivityChart(
    days: List<DayActivity>,
    barHeight: Dp = 88.dp,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val maxCount = (days.maxOfOrNull { it.count } ?: 0).coerceAtLeast(2)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEach { day ->
            val targetFraction = if (day.count == 0) {
                0.10f
            } else {
                (day.count.toFloat() / maxCount).coerceIn(0.22f, 1f)
            }
            val animatedFraction by animateFloatAsState(
                targetValue = targetFraction,
                animationSpec = tween(durationMillis = 450),
                label = "bar_${day.dayLabel}"
            )
            val fillColor = when {
                day.count == 0 -> colors.outline
                day.isToday -> colors.tertiary
                else -> colors.primary
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = if (day.count > 0) "${day.count}" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (day.isToday) colors.tertiary else colors.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.height(16.dp)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surface),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(animatedFraction)
                            .clip(RoundedCornerShape(999.dp))
                            .background(fillColor)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = day.dayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (day.isToday) colors.primary else colors.onSurfaceVariant,
                    fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
    }
}

@Composable
fun ShieldFlameLogo(
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Image(
        painter = painterResource(id = R.drawable.ic_brand_logo),
        contentDescription = "Fire & Safety Learning Logo",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

@Composable
fun BrandCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.then(
            if (onClick != null) {
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onClick)
            } else {
                Modifier
            }
        ),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun PrimaryYellowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fullWidth: Boolean = true,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null
) {
    val colors = MaterialTheme.colorScheme
    val widthModifier = if (fullWidth) Modifier.fillMaxWidth() else Modifier
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .then(widthModifier)
            .height(48.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.secondary,
            contentColor = colors.onSecondary,
            disabledContainerColor = colors.outline,
            disabledContentColor = colors.onSurfaceVariant
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp
        )
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun SecondaryOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fullWidth: Boolean = true,
    icon: ImageVector? = null
) {
    val colors = MaterialTheme.colorScheme
    val widthModifier = if (fullWidth) Modifier.fillMaxWidth() else Modifier
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .then(widthModifier)
            .height(48.dp),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        border = BorderStroke(1.dp, colors.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.surface,
            contentColor = colors.onSurface
        )
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Floating pill Bottom Navigation Bar inspired by the center screen of the visual reference:
 * active item expands into a sky-blue (#55B4F5) pill with white icon & label.
 */
@Composable
fun AppBottomNavigationBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(999.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline),
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) colors.primary else Color.Transparent,
                        animationSpec = tween(220),
                        label = "nav_pill_${tab.route}"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                        animationSpec = tween(220),
                        label = "nav_tint_${tab.route}"
                    )

                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillColor)
                            .clickable { onSelectTab(tab) }
                            .testTag(tab.testTag)
                            .animateContentSize(animationSpec = tween(200))
                            .padding(
                                horizontal = if (selected) 14.dp else 10.dp,
                                vertical = 10.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val iconRes = if (selected) tab.selectedIconRes else tab.unselectedIconRes
                        if (iconRes != null) {
                            Icon(
                                painter = painterResource(id = iconRes),
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier.size(21.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon!! else tab.unselectedIcon!!,
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        AnimatedVisibility(
                            visible = selected,
                            enter = fadeIn(tween(150)),
                            exit = fadeOut(tween(120))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdaptiveSideNavigationRail(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    NavigationRail(
        modifier = modifier,
        containerColor = colors.surface,
        contentColor = colors.onSurface
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        ShieldFlameLogo(size = 40.dp)
        Spacer(modifier = Modifier.height(20.dp))
        MainTab.entries.forEach { tab ->
            val selected = tab == currentTab
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    val iconRes = if (selected) tab.selectedIconRes else tab.unselectedIconRes
                    if (iconRes != null) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = tab.label,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon!! else tab.unselectedIcon!!,
                            contentDescription = tab.label
                        )
                    }
                },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier.testTag(tab.testTag),
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = colors.onPrimary,
                    selectedTextColor = colors.primary,
                    indicatorColor = colors.primary,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
fun StudentAvatarBadge(
    initials: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("profile_avatar_button"),
        shape = CircleShape,
        color = colors.primaryContainer,
        border = BorderStroke(1.5.dp, colors.primary)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onPrimaryContainer
            )
        }
    }
}

fun formatAttemptDateTime(millis: Long?): String {
    if (millis == null || millis <= 0L) return "In Progress"
    val formatter = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
    return formatter.format(Date(millis))
}

fun formatMarksLabel(value: Double): String {
    val rounded = (value * 100.0).roundToInt() / 100.0
    return if (rounded == rounded.toLong().toDouble()) {
        rounded.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
    }
}

fun formatCompactCount(count: Int): String {
    val safe = count.coerceAtLeast(0)
    return when {
        safe < 1_000 -> safe.toString()
        safe < 100_000 -> {
            val whole = safe / 1_000
            val tenths = (safe % 1_000) / 100
            if (tenths == 0) "${whole}k" else "${whole}.${tenths}k"
        }
        safe < 1_000_000 -> "${safe / 1_000}k"
        else -> {
            val whole = safe / 1_000_000
            val tenths = (safe % 1_000_000) / 100_000
            if (tenths == 0) "${whole}M" else "${whole}.${tenths}M"
        }
    }
}
