package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.CashDenomination
import com.example.ui.theme.JetBrainsMonoFontFamily

private data class NotePalette(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val textColor: Color
)

private fun paletteForDenomination(denomination: CashDenomination): NotePalette =
    when (denomination.cents) {
        50000L -> NotePalette(Color(0xFFA7AFB4), Color(0xFF7D868B), Color(0xFF454D52), Color(0xFF1F2427))
        20000L -> NotePalette(Color(0xFFF9B83C), Color(0xFFE08A1E), Color(0xFF915206), Color(0xFF3E2200))
        10000L -> NotePalette(Color(0xFFB596DC), Color(0xFF8360B5), Color(0xFF4A2E75), Color(0xFF23133D))
        5000L -> NotePalette(Color(0xFF4CD3E3), Color(0xFF1E9BB0), Color(0xFF0A5C6B), Color(0xFF062E36))
        2000L -> NotePalette(Color(0xFFD0DE59), Color(0xFF9FB028), Color(0xFF56630B), Color(0xFF282E04))
        1000L -> NotePalette(Color(0xFFC48C6A), Color(0xFF8D573A), Color(0xFF4F2B17), Color(0xFF2B1407))
        500L -> NotePalette(Color(0xFF54B67B), Color(0xFF287F4B), Color(0xFF134D2A), Color(0xFF082915))
        200L -> NotePalette(Color(0xFFE5989B), Color(0xFFB55D63), Color(0xFF6B2B30), Color(0xFF361013))
        100L -> NotePalette(Color(0xFF88A0B8), Color(0xFF566E85), Color(0xFF2C3E50), Color(0xFF141E28))
        else -> NotePalette(Color(0xFFB0BEC5), Color(0xFF78909C), Color(0xFF37474F), Color(0xFF1A2226))
    }

@Composable
fun CurrencyNoteWithSteppers(
    denomination: CashDenomination,
    count: Int,
    onIncrement: (Int) -> Unit,
    noteHeight: Dp = 32.dp,
    modifier: Modifier = Modifier
) {
    val palette = remember(denomination.cents) { paletteForDenomination(denomination) }
    val circleSize = if (noteHeight < 34.dp) 21.dp else 24.dp
    val iconSize = if (noteHeight < 34.dp) 14.dp else 16.dp

    Box(
        modifier = modifier
            .width(110.dp)
            .height(noteHeight)
            .clip(RoundedCornerShape(5.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(palette.primary, palette.secondary, palette.primary)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            drawRect(
                color = palette.accent.copy(alpha = 0.35f),
                topLeft = Offset.Zero,
                size = Size(w, h * 0.14f)
            )
            drawRect(
                color = palette.accent.copy(alpha = 0.25f),
                topLeft = Offset(0f, h * 0.86f),
                size = Size(w, h * 0.14f)
            )
            drawRect(
                color = Color.White.copy(alpha = 0.45f),
                topLeft = Offset(1.5f, 1.5f),
                size = Size(w - 3f, h - 3f),
                style = Stroke(width = 1.2f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = h * 0.28f,
                center = Offset(w * 0.18f, h * 0.50f)
            )

            val cx = w * 0.50f
            val cy = h * 0.50f
            drawCircle(
                color = Color.White.copy(alpha = 0.26f),
                radius = h * 0.34f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = palette.accent.copy(alpha = 0.45f),
                radius = h * 0.13f,
                center = Offset(cx, cy - h * 0.08f)
            )
            drawArc(
                color = palette.accent.copy(alpha = 0.45f),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - h * 0.21f, cy + h * 0.04f),
                size = Size(h * 0.42f, h * 0.34f)
            )

            drawLine(
                color = Color(0xFFE8F5E9).copy(alpha = 0.72f),
                start = Offset(w * 0.67f, h * 0.12f),
                end = Offset(w * 0.67f, h * 0.88f),
                strokeWidth = 2f
            )
        }

        // Centered denomination badge clearly separated from both '+' and '-' circles
        Surface(
            color = Color.White.copy(alpha = 0.72f),
            shape = RoundedCornerShape(3.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 2.dp)
        ) {
            Text(
                text = denomination.label,
                fontSize = 8.5.sp,
                lineHeight = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = JetBrainsMonoFontFamily,
                color = palette.textColor,
                modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
            )
        }

        // Left '+' Green Circle Stepper
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(width = 40.dp, height = noteHeight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false, radius = 20.dp),
                    role = Role.Button,
                    onClickLabel = "Add ${denomination.label}",
                    onClick = { onIncrement(1) }
                )
                .padding(start = 5.dp)
                .testTag("cash_plus_${denomination.cents}")
        ) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0E7C5B),
                border = BorderStroke(1.2.dp, Color.White),
                shadowElevation = 2.dp,
                modifier = Modifier.size(circleSize)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase ${denomination.label}",
                        tint = Color.White,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }

        // Right '-' Crimson Circle Stepper
        Box(
            contentAlignment = Alignment.CenterEnd,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(width = 40.dp, height = noteHeight)
                .clickable(
                    enabled = count > 0,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = false, radius = 20.dp),
                    role = Role.Button,
                    onClickLabel = "Remove ${denomination.label}",
                    onClick = { onIncrement(-1) }
                )
                .padding(end = 5.dp)
                .testTag("cash_minus_${denomination.cents}")
        ) {
            Surface(
                shape = CircleShape,
                color = if (count > 0) Color(0xFFB71C28) else Color(0xFFB71C28).copy(alpha = 0.72f),
                border = BorderStroke(1.2.dp, Color.White.copy(alpha = if (count > 0) 1f else 0.75f)),
                shadowElevation = 2.dp,
                modifier = Modifier.size(circleSize)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease ${denomination.label}",
                        tint = Color.White,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }
    }
}
