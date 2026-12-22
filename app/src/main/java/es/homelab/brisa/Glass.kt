package es.homelab.brisa

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass

/** Lo que hay debajo de las barras cuando el cristal es real (Settings.realGlass); null = cristal de siempre. */
val LocalGlassSource = androidx.compose.runtime.staticCompositionLocalOf<HazeState?> { null }

/**
 * Estilo «cristal líquido»: superficie translúcida con brillo en el borde superior y sombra suave.
 * La página se ve por debajo. (Android no permite desenfocar lo que dibuja Gecko debajo, así que
 * la translucidez está calibrada para que el texto siempre se lea.)
 * Con [LocalGlassSource], desenfoca y deforma de verdad la web. Las barras privadas siguen casi opacas.
 */
@Composable
fun Modifier.glass(shape: Shape, dark: Boolean = isSystemInDarkTheme(), tint: Color? = null): Modifier {
    val source = LocalGlassSource.current
    if (source != null && tint == null && shape is RoundedCornerShape) {
        // El texto de las barras no cambia según la web: el tinte garantiza que se lea sobre fondos claros y oscuros
        val style = androidx.compose.runtime.remember(dark, shape) {
            val base = if (dark) Color(0xFF1C1C1E) else Color(0xFFF7F7F9)
            // «clear» y no «regular»: este desenfoca 20 dp, y en una barra de 50 dp queda un color liso, como el cristal de siempre
            GlassStyle.clear.then {
                shape(shape); backgroundColor(base)
                optics { copy(blurRadius = OpticalSizeValue.Fixed(4.dp)) }
                if (dark) {
                    // Las webs oscuras dejan poco que ver: colores más vivos, barra algo más clara que la web y borde de luz
                    // (el de serie es negro y ahí no se ve). El blanco se baja para que se lea el texto sobre webs claras.
                    tint(Color(0xFF48484A).copy(alpha = 0.18f)); whitePoint(-0.40f); contrast(0f); chromaMultiplier(1.7f)
                    ambientResponse(0.40f); specularIntensity(0.75f)
                    rimHighlight(1f, 1.2.dp, 0.5f)
                    edgeOutline(Color.White.copy(alpha = 0.22f), 0.7.dp, topAndBottomStrength = 0.6f)
                    optics { copy(refractionStrength = 1f) }
                } else tint(base.copy(alpha = 0.40f))
            }
        }
        return this.hazeGlass(HazeInput.Sources(source), style).clip(shape)
    }
    // Colores y degradados se calculan una vez, no en cada recomposición (#47)
    val p = androidx.compose.runtime.remember(dark, tint) {
        val base = tint ?: if (dark) Color(0xFF1C1C1E) else Color(0xFFF7F7F9)
        val edgeTop = if (dark) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.95f)
        val edgeBottom = if (dark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.06f)
        Triple(base.copy(alpha = if (dark) 0.78f else 0.80f),
            Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.07f else 0.35f), Color.Transparent)),
            Brush.verticalGradient(listOf(edgeTop, edgeBottom)))
    }
    return this
        .shadow(18.dp, shape, ambientColor = GlassShadow, spotColor = GlassShadow)
        .clip(shape)
        .background(p.first)
        .background(p.second)
        .border(0.8.dp, p.third, shape)
}

/** Color de texto e iconos sobre el cristal. */
@Composable
fun glassContent(private: Boolean = false, dark: Boolean = isSystemInDarkTheme()) =
    if (private || dark) Color(0xFFF2F2F7) else Color(0xFF1C1C1E)

@Composable
fun glassContentDim(private: Boolean = false, dark: Boolean = isSystemInDarkTheme()) =
    if (private || dark) Color(0xFFAEAEB2) else Color(0xFF6C6C70)

/** Tinte de la barra en pestañas privadas: gris oscuro casi opaco, como en Safari. */
val PrivateGlass = Color(0xFF2C2C2E)
private val GlassShadow = Color.Black.copy(alpha = 0.25f)

@Suppress("unused") private val keepImports = MaterialTheme
