package tech.kousozo.arah.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Permukaan neumorphism 2030 (extruded):
 * Dual directional soft-shadow (highlight atas-kiri + bayangan lembut bawah-kanan)
 * + specular hairline bevel agar terasa pahatan keramik modern, bukan card flat standar.
 */
fun Modifier.neuExtruded(
    cornerRadius: Dp,
    lightShadow: Color,
    darkShadow: Color,
    blurRadius: Dp = 14.dp,
    offset: Dp = 5.dp,
): Modifier = drawBehind {
    val radiusPx = cornerRadius.toPx()
    val blurPx = blurRadius.toPx()
    val offsetPx = offset.toPx()
    drawIntoCanvas { canvas ->
        val darkPaint = Paint().apply {
            asFrameworkPaint().apply {
                isAntiAlias = true
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(blurPx, offsetPx, offsetPx, darkShadow.toArgb())
            }
        }
        val lightPaint = Paint().apply {
            asFrameworkPaint().apply {
                isAntiAlias = true
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(blurPx, -offsetPx * 0.85f, -offsetPx * 0.85f, lightShadow.toArgb())
            }
        }
        canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, darkPaint)
        canvas.drawRoundRect(0f, 0f, size.width, size.height, radiusPx, radiusPx, lightPaint)
    }
}

@Composable
fun NeuSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    color: Color = ArahColors.current.surface,
    elevation: Dp = 5.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = ArahColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val rim = Brush.linearGradient(listOf(p.rimLight, p.rimDark))
    val base = modifier
        .neuExtruded(
            cornerRadius = cornerRadius,
            lightShadow = p.shadowLight.copy(alpha = 0.85f),
            darkShadow = p.shadowDark.copy(alpha = 0.65f),
            blurRadius = elevation * 2.6f,
            offset = elevation,
        )
        .clip(shape)
        .background(color)
        .border(width = 1.dp, brush = rim, shape = shape)
    val interactive = if (onClick != null) {
        base.clickable(onClick = onClick)
    } else {
        base
    }
    Box(modifier = interactive, content = content)
}

/**
 * Cekungan neumorphism (inset / recessed well) untuk kolom pencarian, rel mode transportasi,
 * dan track progres.
 */
@Composable
fun NeuInsetWell(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    color: Color = ArahColors.current.surfaceInset,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = ArahColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val insetBorder = Brush.linearGradient(listOf(p.shadowDark.copy(alpha = 0.55f), p.rimLight))
    Box(
        modifier = modifier
            .clip(shape)
            .background(color)
            .border(width = 1.dp, brush = insetBorder, shape = shape),
        content = content,
    )
}

@Composable
fun NeuIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    cornerRadius: Dp = 16.dp,
    color: Color = ArahColors.current.surfaceElevated,
    content: @Composable BoxScope.() -> Unit,
) {
    NeuSurface(
        modifier = modifier.size(size),
        cornerRadius = cornerRadius,
        color = color,
        elevation = 4.dp,
        onClick = onClick,
    ) {
        Box(modifier = Modifier.align(Alignment.Center), content = content)
    }
}

/**
 * Switch neumorphism custom (menggantikan Material3 Switch bawaan):
 * Rel cekung + knob pahatan yang meluncur halus dengan animasi spring.
 */
@Composable
fun NeuPillToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = ArahColors.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) p.accentBlue else p.surfaceInset,
        label = "neuToggleTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "neuToggleOffset",
    )
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .width(52.dp)
            .height(30.dp)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        if (checked) p.accentBlue else p.shadowDark.copy(alpha = 0.5f),
                        p.rimLight,
                    ),
                ),
                shape = CircleShape,
            )
            .clickable(interactionSource = interaction, indication = null) { onCheckedChange(!checked) }
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.White)
                .border(0.8.dp, p.rimDark, CircleShape),
        )
    }
}

@Composable
fun NeuProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    fillColor: Color = ArahColors.current.accentBlue,
) {
    val clamped = progress.coerceIn(0f, 1f)
    NeuInsetWell(
        modifier = modifier.fillMaxWidth().height(9.dp),
        cornerRadius = 99.dp,
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(fillColor),
            )
        }
    }
}

@Composable
fun NeuSignalBadge(
    text: String,
    bg: Color,
    fg: Color,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        leading?.invoke()
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.1.sp,
        )
    }
}
