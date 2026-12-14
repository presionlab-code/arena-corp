package com.presionlab.arenacorp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Paleta PRESIONLAB. Cada color se lee de Noche, así toda la app cambia de claro a oscuro.
fun tono(claro: Long, oscuro: Long) = androidx.compose.ui.graphics.lerp(Color(claro), Color(oscuro), Noche.mezcla)
val Fondo: Color get() = tono(0xFFF4F5F7, 0xFF0F1012)
val Capa: Color get() = tono(0xFFFFFFFF, 0xFF18191C)
val Linea: Color get() = tono(0xFFE1E4E9, 0xFF2C2F35)
val Claro: Color get() = tono(0xFF1B1D21, 0xFFEDEEF0)   // texto principal
val Gris: Color get() = tono(0xFF6B717C, 0xFF8E949D)
val Gris2: Color get() = tono(0xFF4F5560, 0xFFA4AAB3)
val Suave: Color get() = tono(0xFFEEF0F3, 0xFF232529)
val Borde2: Color get() = tono(0xFFD5D9E0, 0xFF3A3D44)
val Rojo: Color get() = tono(0xFFD92D20, 0xFFFF6B5E)    // solo errores
val Azul: Color get() = tono(0xFF1A66E0, 0xFF4D8DF7)    // botones primarios y la pieza de acento
/** Texto encima del azul: blanco en claro, casi negro en oscuro (el azul oscuro es más claro). */
val SobreAzul: Color get() = tono(0xFFFFFFFF, 0xFF0B1220)
/** Velo detrás de la hoja de opciones y del aviso de Android. */
val Velo: Color get() = tono(0x611B1D21, 0x99000000)

// Geist es fuente VARIABLE: se fija el eje de peso, si no Android sintetiza cada peso y el scroll se pone lento.
val Letra = FontFamily(listOf(300, 400, 500, 600, 700).map {
    Font(R.font.geist, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
})

fun estilo(tam: Int, color: Color, peso: Int = 400, esp: Float = 0f, centro: Boolean = false, num: Boolean = false) =
    TextStyle(color = color, fontSize = tam.sp, fontWeight = FontWeight(peso), fontFamily = Letra, letterSpacing = esp.sp,
        textAlign = if (centro) TextAlign.Center else TextAlign.Start, fontFeatureSettings = if (num) "tnum" else null)

@Composable
fun T(t: String, tam: Int, color: Color = Claro, peso: Int = 400, modifier: Modifier = Modifier, esp: Float = 0f,
      lineas: Int = Int.MAX_VALUE, centro: Boolean = false, num: Boolean = false) =
    BasicText(t, modifier, estilo(tam, color, peso, esp, centro, num), overflow = TextOverflow.Ellipsis, maxLines = lineas)

@Composable
fun T(t: AnnotatedString, tam: Int, color: Color = Claro, peso: Int = 400, modifier: Modifier = Modifier, lineas: Int = 1) =
    BasicText(t, modifier, estilo(tam, color, peso), overflow = TextOverflow.Ellipsis, maxLines = lineas)

/** Etiqueta de sección en mayúsculas, como en el lienzo. */
@Composable
fun Etiqueta(t: String, modifier: Modifier = Modifier) = T(t, 11, Gris, 600, modifier, esp = 0.88f, lineas = 1)

// Pictogramas de línea del lienzo (grilla 24, trazo 1.8).
object Picto {
    private fun circulo(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"
    val LUPA = listOf(circulo(11f, 11f, 7f), "m20 20-3.5-3.5")
    val ENGRANE = listOf(circulo(12f, 12f, 3f),
        "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1Z")
    val COPIAR = listOf("M11 9h7a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-7a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2Z", "M5 15V5a2 2 0 0 1 2-2h8")
    val ATRAS = listOf("m15 6-6 6 6 6")
    val SIGUE = listOf("m9 6 6 6-6 6")
    val CERRAR = listOf("M18 6 6 18M6 6l12 12")
    val ARRIBA = listOf("m6 15 6-6 6 6")
    val ABAJO = listOf("m6 9 6 6 6-6")
    val ABRIR = listOf("M14 4h6v6M20 4l-9 9M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5")
    val FIJAR = listOf("M9 4h6l-1 6 3 3H7l3-3-1-6ZM12 13v7")
    val SOLTAR = listOf("M9 4h6l-1 6 3 3H7l3-3-1-6ZM12 13v7", "M4 4l16 16")
    val INFO = listOf(circulo(12f, 12f, 9f), "M12 11v5M12 8h.01")
    val BASURA = listOf("M4 7h16M10 11v6M14 11v6M6 7l1 12a1 1 0 0 0 1 1h8a1 1 0 0 0 1-1l1-12M9 7V4h6v3")
    val ACTUALIZAR = listOf("M20 11a8 8 0 1 0-2.3 5.7M20 4v7h-7")
}

@Composable
fun Pictograma(trazos: List<String>, color: Color, lado: Dp = 20.dp, grosor: Float = 1.8f, modifier: Modifier = Modifier) {
    val rutas = remember(trazos) { trazos.map { PathParser().parsePathString(it).toPath() } }
    Canvas(modifier.size(lado)) {
        val s = size.width / 24f
        scale(s, s, Offset.Zero) {
            for (r in rutas) drawPath(r, color, style = Stroke(grosor, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

// Íconos reales de cada app, dibujados una vez y guardados mientras Arena está abierta.
class Icono(val imagen: ImageBitmap, val lleno: Boolean)

object Iconos {
    val mapa = mutableStateMapOf<String, Icono>()

    /** Cuando una app se instala, se actualiza o se borra, su ícono se vuelve a dibujar. */
    fun olvidar(paquete: String?) {
        if (paquete == null) return
        mapa.keys.filter { it.startsWith("$paquete/") }.forEach { mapa.remove(it) }
    }

    suspend fun cargar(ctx: Context, apps: List<App>) {
        val m = ctx.resources.displayMetrics
        val px = (64 * m.density).toInt().coerceIn(96, 192)
        for (a in apps) {
            if (mapa.containsKey(a.clave)) continue
            val i = withContext(Dispatchers.Default) { runCatching { dibujar(a.info.getIcon(m.densityDpi), px) }.getOrNull() } ?: continue
            mapa[a.clave] = i
        }
    }

    private fun dibujar(d: Drawable, px: Int): Icono {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        if (d is AdaptiveIconDrawable) {
            // Ícono adaptable: las capas miden 108 y se ven las 72 del centro; se dibujan a sangre
            // y el cuadro redondeado de Arena hace de máscara.
            val m = px / 4
            d.background?.let { it.setBounds(-m, -m, px + m, px + m); it.draw(c) }
            d.foreground?.let { it.setBounds(-m, -m, px + m, px + m); it.draw(c) }
            return Icono(bmp.asImageBitmap(), true)
        }
        d.setBounds(0, 0, px, px); d.draw(c)
        return Icono(bmp.asImageBitmap(), false)
    }
}

/** Ícono de una app en su cuadro redondeado (64 en la cuadrícula, 34 en la lista). */
@Composable
fun IconoApp(a: App, lado: Dp, radio: Dp) {
    val i = Iconos.mapa[a.clave]
    val forma = RoundedCornerShape(radio)
    when {
        i == null -> Box(Modifier.size(lado).clip(forma).background(Suave))
        i.lleno -> Image(bitmap = i.imagen, contentDescription = null, modifier = Modifier.size(lado).clip(forma), contentScale = ContentScale.Crop)
        else -> Box(Modifier.size(lado).clip(forma).background(Capa).border(1.dp, Linea, forma), Alignment.Center) {
            Image(bitmap = i.imagen, contentDescription = null, modifier = Modifier.size(lado * 0.8f))
        }
    }
}
