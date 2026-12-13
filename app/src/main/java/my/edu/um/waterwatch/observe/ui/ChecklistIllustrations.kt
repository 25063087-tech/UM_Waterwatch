package my.edu.um.waterwatch.observe.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell

/*
 * Small drawn pictures for the checklist tiles. They are decorative: every
 * tile also has a text label, so meaning never depends on the picture or colour.
 */

private val WaterTint = Color(0xFF4FA3C7)
private val Outline = Color(0xFF37474F)
private val Pebble = Color(0xFF8D7B68)
private val AlgaeGreen = Color(0xFF4E8A2E)

private val colourSwatches = mapOf(
    WaterColour.Clear to Color(0xFFD8F1FA),
    WaterColour.Brown to Color(0xFF8D6E4A),
    WaterColour.Green to Color(0xFF5E8C3A),
    WaterColour.Grey to Color(0xFF4A4F55),
)

@Composable
fun ColourIllustration(value: WaterColour, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawDrop(colourSwatches.getValue(value)) }
}

@Composable
fun ClarityIllustration(value: WaterClarity, modifier: Modifier = Modifier) {
    val haze = when (value) {
        WaterClarity.Clear -> 0f
        WaterClarity.Cloudy -> 0.5f
        WaterClarity.Murky -> 0.88f
    }
    Canvas(modifier) {
        val glass = Size(size.width * 0.62f, size.height * 0.86f)
        val topLeft = Offset((size.width - glass.width) / 2, size.height * 0.07f)
        val waterTop = topLeft.y + glass.height * 0.25f
        drawRect(WaterTint.copy(alpha = 0.55f), Offset(topLeft.x, waterTop), Size(glass.width, topLeft.y + glass.height - waterTop))
        drawCircle(Pebble, radius = glass.width * 0.14f, center = Offset(size.width * 0.42f, topLeft.y + glass.height * 0.8f))
        drawCircle(Pebble, radius = glass.width * 0.1f, center = Offset(size.width * 0.6f, topLeft.y + glass.height * 0.84f))
        drawRect(Color(0xFF7A6A55).copy(alpha = haze), Offset(topLeft.x, waterTop), Size(glass.width, topLeft.y + glass.height - waterTop))
        drawRoundRect(Outline, topLeft, glass, CornerRadius(6f), style = Stroke(width = size.minDimension * 0.05f))
    }
}

@Composable
fun SmellIllustration(value: WaterSmell, modifier: Modifier = Modifier) {
    val (lines, colour) = when (value) {
        WaterSmell.None -> 0 to Color.Transparent
        WaterSmell.Earthy -> 1 to Color(0xFF8D6E4A)
        WaterSmell.Sewage -> 3 to Color(0xFF6D7B2F)
        WaterSmell.Chemical -> 2 to Color(0xFF8E44AD)
    }
    Canvas(modifier) {
        drawDrop(WaterTint, scale = 0.62f, offsetX = -size.width * 0.14f, offsetY = size.height * 0.14f)
        repeat(lines) { i -> drawOdourLine(colour, x = size.width * (0.62f + i * 0.13f)) }
    }
}

@Composable
fun LitterIllustration(value: LitterAmount, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawWater()
        if (value != LitterAmount.None) drawBottle(Offset(size.width * 0.32f, size.height * 0.55f), -30f)
        if (value == LitterAmount.ALot) {
            drawBottle(Offset(size.width * 0.7f, size.height * 0.62f), 40f)
            drawRoundRect(
                Color(0xFFE57373),
                Offset(size.width * 0.44f, size.height * 0.7f),
                Size(size.width * 0.16f, size.height * 0.12f),
                CornerRadius(3f),
            )
        }
    }
}

/** Water with an oil sheen when [present]. */
@Composable
fun OilFilmIllustration(present: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawWater()
        if (present) {
            val sheen = Brush.horizontalGradient(
                listOf(Color(0xFFE040FB), Color(0xFF40C4FF), Color(0xFFFFEB3B), Color(0xFF69F0AE)),
            )
            drawOval(sheen, Offset(size.width * 0.16f, size.height * 0.5f), Size(size.width * 0.68f, size.height * 0.18f), alpha = 0.85f)
        }
    }
}

/** Water with algae clumps when [present]. */
@Composable
fun AlgaeIllustration(present: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawWater()
        if (present) {
            listOf(0.28f to 0.55f, 0.5f to 0.62f, 0.72f to 0.54f, 0.4f to 0.78f, 0.64f to 0.8f).forEach { (x, y) ->
                drawCircle(AlgaeGreen, radius = size.minDimension * 0.09f, center = Offset(size.width * x, size.height * y))
            }
        }
    }
}

/** Water with an upturned fish when [present]. */
@Composable
fun DeadFishIllustration(present: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawWater()
        if (present) drawDeadFish()
    }
}

private fun DrawScope.drawDrop(
    fill: Color,
    scale: Float = 0.82f,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
) {
    val w = size.width * scale
    val h = size.height * scale
    val left = (size.width - w) / 2 + offsetX
    val top = (size.height - h) / 2 + offsetY
    val path = Path().apply {
        moveTo(left + w / 2, top)
        cubicTo(left + w * 0.9f, top + h * 0.45f, left + w, top + h * 0.62f, left + w * 0.86f, top + h * 0.82f)
        cubicTo(left + w * 0.7f, top + h * 1.02f, left + w * 0.3f, top + h * 1.02f, left + w * 0.14f, top + h * 0.82f)
        cubicTo(left, top + h * 0.62f, left + w * 0.1f, top + h * 0.45f, left + w / 2, top)
        close()
    }
    drawPath(path, fill)
    drawPath(path, Outline, style = Stroke(width = size.minDimension * 0.045f))
    drawCircle(Color.White.copy(alpha = 0.6f), radius = w * 0.08f, center = Offset(left + w * 0.36f, top + h * 0.62f))
}

private fun DrawScope.drawOdourLine(colour: Color, x: Float) {
    val top = size.height * 0.12f
    val step = size.height * 0.14f
    val amp = size.width * 0.05f
    val path = Path().apply {
        moveTo(x, top)
        quadraticTo(x + amp, top + step / 2, x, top + step)
        quadraticTo(x - amp, top + step * 1.5f, x, top + step * 2)
        quadraticTo(x + amp, top + step * 2.5f, x, top + step * 3)
    }
    drawPath(path, colour, style = Stroke(width = size.minDimension * 0.06f, cap = StrokeCap.Round))
}

/** A water body filling the lower part of the canvas with a wavy surface. */
private fun DrawScope.drawWater() {
    val top = size.height * 0.42f
    val w = size.width
    val wave = size.height * 0.06f
    val path = Path().apply {
        moveTo(0f, top)
        quadraticTo(w * 0.125f, top - wave, w * 0.25f, top)
        quadraticTo(w * 0.375f, top + wave, w * 0.5f, top)
        quadraticTo(w * 0.625f, top - wave, w * 0.75f, top)
        quadraticTo(w * 0.875f, top + wave, w, top)
        lineTo(w, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(path, WaterTint.copy(alpha = 0.7f))
}

private fun DrawScope.drawBottle(center: Offset, degrees: Float) {
    val body = Size(size.width * 0.14f, size.height * 0.3f)
    rotate(degrees, pivot = center) {
        drawRoundRect(
            Color(0xFF81C784),
            Offset(center.x - body.width / 2, center.y - body.height / 2),
            body,
            CornerRadius(body.width / 3),
        )
        drawRect(
            Color(0xFF1565C0),
            Offset(center.x - body.width / 4, center.y - body.height / 2 - body.height * 0.15f),
            Size(body.width / 2, body.height * 0.15f),
        )
    }
}

private fun DrawScope.drawDeadFish() {
    val body = Size(size.width * 0.5f, size.height * 0.24f)
    val center = Offset(size.width * 0.46f, size.height * 0.5f)
    val fishColour = Color(0xFFB0BEC5)
    drawOval(fishColour, Offset(center.x - body.width / 2, center.y - body.height / 2), body)
    val tailX = center.x + body.width / 2
    val tail = Path().apply {
        moveTo(tailX - body.width * 0.05f, center.y)
        lineTo(tailX + body.width * 0.3f, center.y - body.height * 0.55f)
        lineTo(tailX + body.width * 0.3f, center.y + body.height * 0.55f)
        close()
    }
    drawPath(tail, fishColour)
    val eye = Offset(center.x - body.width * 0.28f, center.y - body.height * 0.05f)
    val r = body.height * 0.16f
    val stroke = size.minDimension * 0.035f
    drawLine(Outline, Offset(eye.x - r, eye.y - r), Offset(eye.x + r, eye.y + r), stroke)
    drawLine(Outline, Offset(eye.x - r, eye.y + r), Offset(eye.x + r, eye.y - r), stroke)
}
