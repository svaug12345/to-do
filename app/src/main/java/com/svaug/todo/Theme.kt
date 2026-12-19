package com.svaug.todo

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** La charte SV, mêmes couleurs que dans Hue Musique. Changer une couleur ici la change partout. */
object SV {
    val Bg = Color(0xFF0E1A1C)        // fond de l'appli
    val Surface = Color(0xFF152427)   // cartes
    val Line = Color(0xFF26393C)      // filets
    val Ink = Color(0xFFE6F1F1)       // texte
    val Muted = Color(0xFF9DB3B5)     // texte secondaire
    val Teal = Color(0xFF3CC2B8)      // la couleur de la marque
    val Warm = Color(0xFFF3D9A4)      // crème → liste Pro
    val OnAccent = Color(0xFF062022)  // texte posé sur le teal ou le crème
    val TealSoft = Color(0xFF1C4245)  // bandeau de mise à jour
    val Danger = Color(0xFFFF8A80)    // suppression

    /** La couleur de la liste affichée : on sait d'un coup d'œil où on est. */
    fun accent(list: String) = if (list == PRO) Warm else Teal
}

@Composable
fun ToDoTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = SV.Teal, onPrimary = SV.OnAccent,
        background = SV.Bg, onBackground = SV.Ink,
        surface = SV.Bg, onSurface = SV.Ink,
        surfaceVariant = SV.Surface, onSurfaceVariant = SV.Muted,
        surfaceContainerLow = SV.Surface, surfaceContainer = SV.Surface,
        surfaceContainerHigh = SV.Surface, surfaceContainerHighest = SV.Line,
        inverseSurface = SV.Ink, inverseOnSurface = SV.Bg, inversePrimary = Color(0xFF0F7C7B),
        outline = SV.Line, outlineVariant = SV.Line,
        error = SV.Danger, onError = SV.OnAccent,
    )
    val type = Typography().copy(
        headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp),
        titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 26.sp),
        bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
        labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    )
    val shapes = Shapes(
        small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(28.dp),
    )
    MaterialTheme(colorScheme = scheme, typography = type, shapes = shapes, content = content)
}

/** Les quelques icônes de l'appli, dessinées à partir de leur tracé (format SVG, grille 24×24). */
object Ic {
    private fun icon(d: String) = ImageVector.Builder(
        defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f,
    ).addPath(pathData = addPathNodes(d), fill = SolidColor(Color.Black)).build()

    val Plus by lazy { icon("M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z") }
    val Check by lazy { icon("M9,16.2L4.8,12l-1.4,1.4L9,19 21,7l-1.4,-1.4L9,16.2z") }
    val Close by lazy { icon("M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z") }
    val More by lazy { icon("M12,8c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM12,16c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z") }
}
