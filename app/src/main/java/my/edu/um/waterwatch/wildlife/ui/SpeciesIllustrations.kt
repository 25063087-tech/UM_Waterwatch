package my.edu.um.waterwatch.wildlife.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import my.edu.um.waterwatch.wildlife.model.SpeciesIllustration

/*
 * Small drawn pictures for the species tiles, in the style of the FR2.1
 * checklist illustrations. They are decorative placeholders: every tile also
 * has a text label, so meaning never depends on the picture or colour.
 */

private val Outline = Color(0xFF37474F)
private val WaterTint = Color(0xFF4FA3C7)

@Composable
fun SpeciesIllustrationImage(illustration: SpeciesIllustration, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        when (illustration) {
            SpeciesIllustration.Bird -> drawBird()
            SpeciesIllustration.Fish -> drawFish()
            SpeciesIllustration.Turtle -> drawTurtle()
            SpeciesIllustration.Frog -> drawFrog()
            SpeciesIllustration.Lizard -> drawLizard()
            SpeciesIllustration.Snake -> drawSnake()
            SpeciesIllustration.Insect -> drawInsect()
            SpeciesIllustration.Mammal -> drawMammal()
            SpeciesIllustration.Unknown -> drawQuestionMark()
        }
    }
}

private val DrawScope.w get() = size.width
private val DrawScope.h get() = size.height
private fun DrawScope.at(x: Float, y: Float) = Offset(w * x, h * y)
private fun DrawScope.stroke(fraction: Float = 0.05f) = Stroke(width = size.minDimension * fraction, cap = StrokeCap.Round)

private fun DrawScope.oval(colour: Color, cx: Float, cy: Float, rw: Float, rh: Float) =
    drawOval(colour, Offset(w * (cx - rw), h * (cy - rh)), Size(w * rw * 2, h * rh * 2))

private fun DrawScope.eye(x: Float, y: Float, r: Float = 0.045f) =
    drawCircle(Outline, radius = size.minDimension * r, center = at(x, y))

private fun DrawScope.drawBird() {
    val body = Color(0xFFECEFF1)
    drawLine(Color(0xFFF9A825), at(0.48f, 0.72f), at(0.46f, 0.94f), size.minDimension * 0.05f, StrokeCap.Round)
    drawLine(Color(0xFFF9A825), at(0.58f, 0.72f), at(0.6f, 0.94f), size.minDimension * 0.05f, StrokeCap.Round)
    oval(body, 0.52f, 0.58f, 0.3f, 0.2f)
    drawLine(body, at(0.32f, 0.5f), at(0.28f, 0.28f), size.minDimension * 0.12f, StrokeCap.Round)
    drawCircle(body, radius = size.minDimension * 0.13f, center = at(0.28f, 0.24f))
    val beak = Path().apply {
        moveTo(w * 0.17f, h * 0.2f)
        lineTo(w * 0.02f, h * 0.27f)
        lineTo(w * 0.17f, h * 0.29f)
        close()
    }
    drawPath(beak, Color(0xFFF9A825))
    drawArc(Color(0xFF90A4AE), 200f, 140f, useCenter = false, topLeft = at(0.4f, 0.48f), size = Size(w * 0.42f, h * 0.24f), style = stroke(0.06f))
    eye(0.29f, 0.21f, 0.035f)
}

private fun DrawScope.drawFish() {
    val fish = Color(0xFFFF8A65)
    val tail = Path().apply {
        moveTo(w * 0.68f, h * 0.5f)
        lineTo(w * 0.95f, h * 0.3f)
        lineTo(w * 0.95f, h * 0.7f)
        close()
    }
    drawPath(tail, fish)
    oval(fish, 0.44f, 0.5f, 0.32f, 0.2f)
    drawArc(Color(0xFFE64A19), 250f, 60f, useCenter = false, topLeft = at(0.3f, 0.34f), size = Size(w * 0.3f, h * 0.32f), style = stroke(0.04f))
    eye(0.24f, 0.46f)
    drawCircle(WaterTint, radius = size.minDimension * 0.04f, center = at(0.1f, 0.22f), style = stroke(0.03f))
    drawCircle(WaterTint, radius = size.minDimension * 0.06f, center = at(0.2f, 0.1f), style = stroke(0.03f))
}

private fun DrawScope.drawTurtle() {
    val skin = Color(0xFF9CCC65)
    listOf(0.28f to 0.72f, 0.72f to 0.72f).forEach { (x, y) -> oval(skin, x, y, 0.08f, 0.1f) }
    drawCircle(skin, radius = size.minDimension * 0.12f, center = at(0.13f, 0.56f))
    val shell = Color(0xFF6D8B3A)
    drawArc(shell, 180f, 180f, useCenter = true, topLeft = at(0.2f, 0.26f), size = Size(w * 0.62f, h * 0.6f))
    drawLine(Color(0xFF4E6B26), at(0.2f, 0.56f), at(0.82f, 0.56f), size.minDimension * 0.05f, StrokeCap.Round)
    drawCircle(Color(0xFF8BAA4C), radius = size.minDimension * 0.08f, center = at(0.51f, 0.42f))
    drawCircle(Color(0xFF8BAA4C), radius = size.minDimension * 0.06f, center = at(0.33f, 0.47f))
    drawCircle(Color(0xFF8BAA4C), radius = size.minDimension * 0.06f, center = at(0.69f, 0.47f))
    eye(0.1f, 0.53f, 0.03f)
}

private fun DrawScope.drawFrog() {
    val green = Color(0xFF66BB6A)
    oval(green, 0.22f, 0.82f, 0.18f, 0.08f)
    oval(green, 0.78f, 0.82f, 0.18f, 0.08f)
    oval(green, 0.5f, 0.6f, 0.34f, 0.26f)
    listOf(0.32f, 0.68f).forEach { x ->
        drawCircle(green, radius = size.minDimension * 0.13f, center = at(x, 0.34f))
        drawCircle(Color.White, radius = size.minDimension * 0.08f, center = at(x, 0.32f))
        eye(x, 0.32f, 0.04f)
    }
    drawArc(Outline, 20f, 140f, useCenter = false, topLeft = at(0.34f, 0.5f), size = Size(w * 0.32f, h * 0.18f), style = stroke(0.035f))
}

private fun DrawScope.drawLizard() {
    val skin = Color(0xFF8D9E5A)
    val tail = Path().apply {
        moveTo(w * 0.7f, h * 0.55f)
        cubicTo(w * 0.95f, h * 0.55f, w * 0.98f, h * 0.85f, w * 0.7f, h * 0.88f)
    }
    drawPath(tail, skin, style = stroke(0.07f))
    listOf(0.32f to -1f, 0.32f to 1f, 0.62f to -1f, 0.62f to 1f).forEach { (x, dir) ->
        drawLine(skin, at(x, 0.55f), at(x + 0.06f, 0.55f + dir * 0.2f), size.minDimension * 0.05f, StrokeCap.Round)
    }
    oval(skin, 0.48f, 0.55f, 0.26f, 0.1f)
    oval(skin, 0.17f, 0.53f, 0.13f, 0.09f)
    eye(0.13f, 0.5f, 0.03f)
}

private fun DrawScope.drawSnake() {
    val skin = Color(0xFF8D6E63)
    val body = Path().apply {
        moveTo(w * 0.9f, h * 0.82f)
        cubicTo(w * 0.6f, h * 0.95f, w * 0.55f, h * 0.55f, w * 0.4f, h * 0.62f)
        cubicTo(w * 0.22f, h * 0.7f, w * 0.12f, h * 0.45f, w * 0.3f, h * 0.32f)
    }
    drawPath(body, skin, style = stroke(0.11f))
    oval(skin, 0.36f, 0.26f, 0.13f, 0.09f)
    eye(0.4f, 0.23f, 0.03f)
    drawLine(Color(0xFFD32F2F), at(0.49f, 0.27f), at(0.6f, 0.27f), size.minDimension * 0.025f, StrokeCap.Round)
}

private fun DrawScope.drawInsect() {
    val wing = Color(0xFFB3E5FC)
    oval(wing, 0.3f, 0.32f, 0.22f, 0.08f)
    oval(wing, 0.7f, 0.32f, 0.22f, 0.08f)
    oval(wing, 0.32f, 0.48f, 0.18f, 0.06f)
    oval(wing, 0.68f, 0.48f, 0.18f, 0.06f)
    drawLine(Color(0xFF1565C0), at(0.5f, 0.3f), at(0.5f, 0.92f), size.minDimension * 0.07f, StrokeCap.Round)
    drawCircle(Color(0xFF1565C0), radius = size.minDimension * 0.08f, center = at(0.5f, 0.2f))
}

private fun DrawScope.drawMammal() {
    val fur = Color(0xFF8D6E63)
    listOf(0.32f, 0.42f, 0.62f, 0.72f).forEach { x ->
        drawLine(fur, at(x, 0.6f), at(x, 0.88f), size.minDimension * 0.07f, StrokeCap.Round)
    }
    oval(fur, 0.54f, 0.56f, 0.28f, 0.16f)
    drawLine(fur, at(0.8f, 0.52f), at(0.96f, 0.36f), size.minDimension * 0.06f, StrokeCap.Round)
    drawCircle(fur, radius = size.minDimension * 0.15f, center = at(0.24f, 0.4f))
    drawCircle(fur, radius = size.minDimension * 0.06f, center = at(0.17f, 0.24f))
    drawCircle(fur, radius = size.minDimension * 0.06f, center = at(0.31f, 0.24f))
    eye(0.2f, 0.38f, 0.03f)
    drawCircle(Outline, radius = size.minDimension * 0.025f, center = at(0.11f, 0.44f))
}

private fun DrawScope.drawQuestionMark() {
    drawCircle(Color(0xFFCFD8DC), radius = size.minDimension * 0.44f, center = center)
    drawArc(
        Outline, 180f, 250f, useCenter = false,
        topLeft = at(0.34f, 0.2f), size = Size(w * 0.32f, h * 0.3f), style = stroke(0.08f),
    )
    drawLine(Outline, at(0.5f, 0.5f), at(0.5f, 0.6f), size.minDimension * 0.08f, StrokeCap.Round)
    drawCircle(Outline, radius = size.minDimension * 0.05f, center = at(0.5f, 0.76f))
}
