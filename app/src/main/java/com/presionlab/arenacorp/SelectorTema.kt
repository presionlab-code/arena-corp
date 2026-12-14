package com.presionlab.arenacorp

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private fun c(claro: Long, oscuro: Long) = Color(if (Noche.activa) oscuro else claro)

private fun Context.actividad(): Activity? {
    var x: Context? = this
    while (x is ContextWrapper) { if (x is Activity) return x; x = x.baseContext }
    return null
}

/** Ajustes › Apariencia: Automático (sigue al sistema), Claro u Oscuro. Igual en todas las apps PresionLAB. */
@Composable
fun SelectorTema(fuente: FontFamily, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val actual = remember { Noche.modo(ctx) }
    val fondo = c(0xFFF4F5F7, 0xFF0F1012); val capa = c(0xFFFFFFFF, 0xFF18191C); val linea = c(0xFFE1E4E9, 0xFF2C2F35)
    val texto = c(0xFF1B1D21, 0xFFEDEEF0); val gris = c(0xFF6B717C, 0xFF8E949D); val azul = c(0xFF1A66E0, 0xFF4D8DF7)
    fun estilo(tam: Int, color: Color, peso: Int) = TextStyle(color = color, fontSize = tam.sp, fontWeight = FontWeight(peso), fontFamily = fuente)
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(capa).border(1.dp, linea, RoundedCornerShape(12.dp)).padding(14.dp)) {
        BasicText("Tema", style = estilo(16, texto, 700))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(fondo).border(1.dp, linea, RoundedCornerShape(8.dp)).padding(3.dp)) {
            listOf("auto" to "Automático", "claro" to "Claro", "oscuro" to "Oscuro").forEach { (clave, nombre) ->
                val sel = clave == actual
                Box(Modifier.weight(1f).clip(RoundedCornerShape(6.dp)).background(if (sel) azul else Color.Transparent)
                    .clickable { if (!sel) ctx.actividad()?.let { Noche.elegir(it, clave) } }.padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center) {
                    BasicText(nombre, style = estilo(14, if (sel) Color.White else texto, if (sel) 700 else 500))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        BasicText("Automático sigue el modo del teléfono.", style = estilo(13, gris, 400))
    }
}
