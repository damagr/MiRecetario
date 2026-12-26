package com.mirecetario

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Tomato = Color(0xFFD42E14)
val Yolk = Color(0xFFFFB81C)
val Aubergine = Color(0xFF3A1330)
val EggWhite = Color(0xFFFFF9F0)

data class Swatch(val background: Color, val content: Color)

private val swatches = listOf(
    Swatch(Yolk, Aubergine),
    Swatch(Color(0xFFBCCB4B), Aubergine), // guisante
    Swatch(Color(0xFFFFAFA0), Aubergine), // jamón
    Swatch(Color(0xFF5A2149), EggWhite), // berenjena
)

/** Cada receta conserva siempre su color. */
fun swatchOf(recipe: Recipe) = swatchOf((recipe.id % swatches.size).toInt())

fun swatchOf(index: Int) = swatches[index % swatches.size]

private val Light = lightColorScheme(
    primary = Tomato,
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Aubergine,
    surface = Color.White,
    onSurface = Aubergine,
    onSurfaceVariant = Color(0xFF6E5066),
    surfaceContainerHigh = Color.White,
    outline = Color(0xFF9A8093),
    outlineVariant = Color(0xFFE9DDE5),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF9078),
    onPrimary = Color(0xFF4A0B00),
    background = Color(0xFF1E0D19),
    onBackground = Color(0xFFFBEDE6),
    surface = Color(0xFF1E0D19),
    onSurface = Color(0xFFFBEDE6),
    onSurfaceVariant = Color(0xFFD3B9C8),
    surfaceContainerHigh = Color(0xFF341A2C),
    outline = Color(0xFF9A8093),
    outlineVariant = Color(0xFF4A2C41),
)

/** Letra gruesa de recetario antiguo, para títulos y números. */
val Display = FontFamily(Font(R.font.caprasimo))

@OptIn(ExperimentalTextApi::class)
private val Body = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.Bold).map {
        Font(R.font.figtree, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

private val AppTypography = Typography().run {
    copy(
        displayMedium = TextStyle(fontFamily = Display, fontSize = 44.sp, lineHeight = 44.sp),
        headlineMedium = TextStyle(fontFamily = Display, fontSize = 30.sp, lineHeight = 34.sp),
        headlineSmall = TextStyle(fontFamily = Display, fontSize = 24.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontFamily = Display, fontSize = 22.sp, lineHeight = 26.sp),
        titleSmall = titleSmall.copy(fontFamily = Body, fontSize = 16.sp, fontWeight = FontWeight.Bold),
        bodyLarge = TextStyle(fontFamily = Body, fontSize = 17.sp, lineHeight = 26.sp),
        bodyMedium = TextStyle(fontFamily = Body, fontSize = 15.sp, lineHeight = 22.sp),
        bodySmall = bodySmall.copy(fontFamily = Body),
        labelLarge = TextStyle(fontFamily = Body, fontSize = 16.sp, fontWeight = FontWeight.Bold),
    )
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(if (isSystemInDarkTheme()) Dark else Light, typography = AppTypography, content = content)
}
