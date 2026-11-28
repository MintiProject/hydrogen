package dev.hydrogen.loader.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val HPurple = Color(0xFF6A00FF)
val HGreen = Color(0xFF2BFF00)
val HBg = Color(0xFF0B0B12)
val HCard = Color(0xFF14141F)
val HCardHi = Color(0xFF1C1C2B)
val HText = Color(0xFFEDEDF7)
val HDim = Color(0xFF8C8CA6)

val HGradient = Brush.horizontalGradient(listOf(HPurple, HGreen))
val HGradientDiag = Brush.linearGradient(listOf(HPurple, HGreen))

@Composable
fun HydrogenTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = HGreen,
            onPrimary = Color.Black,
            secondary = HPurple,
            background = HBg,
            surface = HCard,
            onSurface = HText,
            onBackground = HText
        ),
        content = content
    )
}
