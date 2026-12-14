package com.presionlab.arenacorp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Modo oscuro: sigue el ajuste del sistema. MainActivity lo fija al crearse (Android la vuelve a crear
// cuando cambia el modo), y cada color de la paleta se lee de aquí, así toda la app cambia sola.
object Noche {
    var activa by mutableStateOf(false)
    /** "auto" (sigue al sistema), "claro" u "oscuro". Se guarda en esta app. */
    fun modo(ctx: android.content.Context) = ctx.getSharedPreferences("apariencia", 0).getString("tema", "auto") ?: "auto"
    fun aplicar(act: android.app.Activity) {
        val sistema = (act.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        activa = when (modo(act)) { "claro" -> false; "oscuro" -> true; else -> sistema }
    }
    /** Guarda la elección y rehace la pantalla para que todo cambie al instante (portada incluida). */
    fun elegir(act: android.app.Activity, m: String) {
        act.getSharedPreferences("apariencia", 0).edit().putString("tema", m).apply()
        act.recreate()
    }
}
private fun tono(claro: Long, oscuro: Long) = Color(if (Noche.activa) oscuro else claro)
private val Fondo: Color get() = tono(0xFFF4F5F7, 0xFF0F1012)
private val Capa: Color get() = tono(0xFFFFFFFF, 0xFF18191C)
private val Linea: Color get() = tono(0xFFE1E4E9, 0xFF2C2F35)
private val Claro: Color get() = tono(0xFF1B1D21, 0xFFEDEEF0)   // texto principal
private val Gris: Color get() = tono(0xFF6B717C, 0xFF8E949D)
private val Gris2: Color get() = tono(0xFF4F5560, 0xFFA4AAB3)
private val Apagado: Color get() = tono(0xFFC3C8D0, 0xFF3A3D44)
private val Rojo: Color get() = tono(0xFFEE0000, 0xFFFF3B30)    // solo la firma
private val Verde: Color get() = tono(0xFF1E9E5A, 0xFF5CC98A)
private val Azul: Color get() = tono(0xFF1A66E0, 0xFF4D8DF7)    // botones primarios

// Red Hat Display es fuente VARIABLE: hay que fijar el eje de peso con variationSettings,
// si no Android sintetiza cada peso (faux-bold) y el scroll de la lista se pone lentísimo.
private val RedHat = FontFamily(listOf(300, 400, 500, 700, 800).map {
    Font(R.font.red_hat_display, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it)))
})

class MainActivity : ComponentActivity() {
    private val recarga = mutableIntStateOf(0)
    private val actualizar by lazy { Actualizar(this) }
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }

    // Avisa en cuanto se instala, borra o actualiza una app, sin esperar a volver a Arena.
    // Así una app recién descargada aparece sola en la lista.
    private fun refrescar() { runOnUiThread { recarga.intValue++ } }
    private val cambios = object : LauncherApps.Callback() {
        override fun onPackageAdded(p: String?, u: UserHandle?) = refrescar()
        override fun onPackageRemoved(p: String?, u: UserHandle?) = refrescar()
        override fun onPackageChanged(p: String?, u: UserHandle?) = refrescar()
        override fun onPackagesAvailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = refrescar()
        override fun onPackagesUnavailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = refrescar()
    }

    override fun onCreate(s: Bundle?) {
        Noche.aplicar(this)
        window.decorView.setBackgroundColor(Fondo.toArgb())
        // Borde a borde: la portada pasa por debajo de la barra de estado (reloj) con iconos oscuros.
        // La barra de navegación se queda con el estilo por defecto para que se vea en el J3 (API 26).
        enableEdgeToEdge(statusBarStyle = if (Noche.activa) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        super.onCreate(s)
        setContent { Arena(recarga.intValue, actualizar) }
    }
    override fun onStart() { super.onStart(); launcherApps.registerCallback(cambios) }
    override fun onStop() { super.onStop(); launcherApps.unregisterCallback(cambios) }
    override fun onResume() { super.onResume(); recarga.intValue++; lifecycleScope.launch { actualizar.seguir() } }
    override fun onDestroy() { super.onDestroy(); actualizar.soltar() }
}

@Composable
private fun T(t: String, tam: Int, color: Color = Claro, peso: Int = 400, modifier: Modifier = Modifier, esp: Float = 0f, lineas: Int = Int.MAX_VALUE) =
    BasicText(t, modifier, TextStyle(color = color, fontSize = tam.sp, fontWeight = FontWeight(peso), fontFamily = RedHat, letterSpacing = esp.sp), maxLines = lineas)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Arena(recarga: Int, actualizar: Actualizar) {
    val ctx = LocalContext.current
    val ajustes = remember { Ajustes(ctx) }
    val apps = remember(recarga) { cargarApps(ctx) }
    var fijadas by remember(recarga) { mutableStateOf(ajustes.fijadas) }
    val fijadasSet = fijadas.toSet()
    val fijadasApps = fijadas.mapNotNull { k -> apps.firstOrNull { it.clave == k } }

    fun guardar(nueva: List<String>) { fijadas = nueva; ajustes.fijadas = nueva }
    fun fijar(a: App) { if (a.clave !in fijadasSet) guardar(fijadas + a.clave) }
    fun quitar(a: App) { guardar(fijadas - a.clave) }
    fun mover(i: Int, d: Int) {
        val j = i + d; if (j < 0 || j >= fijadas.size) return
        val l = fijadas.toMutableList(); val t = l[i]; l[i] = l[j]; l[j] = t; guardar(l)
    }

    val lista = rememberLazyListState()
    // Al volver al inicio (cada onResume incrementa recarga), la lista regresa arriba.
    LaunchedEffect(recarga) { lista.scrollToItem(0) }

    val lados = Modifier.padding(horizontal = 22.dp)
    Box(Modifier.fillMaxSize().background(Fondo).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) {
        LazyColumn(Modifier.fillMaxSize(), state = lista) {
            item { Encabezado(ctx) }
            if (fijadasApps.isNotEmpty()) {
                item { T("FIJADAS", 11, Gris, 700, lados.padding(top = 8.dp, bottom = 4.dp), esp = 1f) }
                itemsIndexed(fijadasApps) { i, a ->
                    Row(Modifier.fillMaxWidth().clickable { lanzar(ctx, a) }.then(lados).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        T(a.nombre, 18, Claro, 500, Modifier.weight(1f), lineas = 1)
                        Control("▲", if (i > 0) Claro else Apagado) { mover(i, -1) }
                        Control("▼", if (i < fijadasApps.size - 1) Claro else Apagado) { mover(i, 1) }
                        Control("✕", Gris) { quitar(a) }
                    }
                }
                item { Spacer(Modifier.height(6.dp)); Box(lados) { Divider() }; T("APLICACIONES", 11, Gris, 700, lados.padding(top = 14.dp, bottom = 4.dp), esp = 1f) }
            }
            items(apps, key = { it.clave }) { a ->
                val fijada = a.clave in fijadasSet
                Row(Modifier.fillMaxWidth().combinedClickable(onClick = { lanzar(ctx, a) }, onLongClick = {
                    if (fijada) quitar(a) else fijar(a)
                    Toast.makeText(ctx, if (fijada) "Quitada de fijadas" else "Fijada arriba", Toast.LENGTH_SHORT).show()
                }).then(lados).padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    T(a.nombre, 17, if (fijada) Gris else Gris2, 400, Modifier.weight(1f), lineas = 1)
                    if (fijada) T("fijada", 11, Gris, 700)
                }
            }
            item { Column(lados) {
                Spacer(Modifier.height(24.dp)); Divider(); Spacer(Modifier.height(14.dp))
                T("APARIENCIA", 10, Gris, 700, Modifier.padding(bottom = 8.dp), esp = 1f)
                SelectorTema(RedHat)
                Spacer(Modifier.height(18.dp))
                PanelActualizar(actualizar)
                Spacer(Modifier.height(16.dp))
                T("Mantén pulsada una app para fijarla arriba.", 12, Gris, 400)
                Spacer(Modifier.height(24.dp))
            } }
        }
    }
}

/** Reloj + batería + identidad + tarjeta de red. Aparte para que el tic del reloj
 *  (cada 10 s) recomponga solo esta parte y NO toda la lista de apps. */
@Composable
private fun Encabezado(ctx: Context) {
    var ahora by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { ahora = Date(); delay(10_000) } }
    val (bat, cargando) = remember(ahora) { bateria(ctx) }
    val ip = remember(ahora) { ipWifi(ctx) }
    val horas = remember(ahora) { SimpleDateFormat("h:mm", Locale("es")).format(ahora) }
    val ampm = remember(ahora) { SimpleDateFormat("a", Locale("es")).format(ahora).lowercase() }
    val fecha = remember(ahora) {
        SimpleDateFormat("EEEE d 'de' MMMM", Locale("es")).format(ahora).replaceFirstChar { it.uppercase() }
    }
    val arriba = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val alto = (LocalConfiguration.current.screenHeightDp * 0.36f).coerceIn(210f, 300f).dp
    Column {
        // Portada clara con el reloj y la fecha encima.
        Box(Modifier.fillMaxWidth().height(alto + arriba)) {
            Image(painterResource(if (Noche.activa) R.drawable.portada_oscura else R.drawable.portada), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Fondo.copy(alpha = 0.72f), 0.14f to Color.Transparent, 0.42f to Color.Transparent,
                0.62f to Fondo.copy(alpha = 0.32f), 0.82f to Fondo.copy(alpha = 0.82f), 1f to Fondo)))
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(22.dp, 14.dp, 22.dp, 0.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                    T("Arena Corp", 24, Claro, 800)
                    Spacer(Modifier.width(5.dp))
                    Box(Modifier.padding(bottom = 7.dp).size(7.dp).clip(RoundedCornerShape(2.dp)).background(Rojo))
                    T("  by ", 12, Gris, 400, Modifier.padding(bottom = 3.dp))
                    T("PRESION", 12, Claro, 300, Modifier.padding(bottom = 3.dp))
                    T("LAB", 12, Rojo, 700, Modifier.padding(bottom = 3.dp))
                }
                Box(Modifier.size(7.dp).clip(RoundedCornerShape(99.dp)).background(if (cargando) Verde else if (bat <= 20) Rojo else Gris))
                Spacer(Modifier.width(6.dp))
                T("$bat%", 14, Claro, 700)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(22.dp, 0.dp, 22.dp, 16.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    T(horas, 60, Claro, 300, esp = -2f)
                    T(" $ampm", 18, Gris2, 500, Modifier.padding(bottom = 10.dp))
                }
                T(fecha, 15, Gris2, 500)
            }
        }
        Row(Modifier.fillMaxWidth().padding(22.dp, 14.dp, 22.dp, 0.dp).clip(RoundedCornerShape(12.dp)).background(Capa).border(1.dp, Linea, RoundedCornerShape(12.dp)).padding(14.dp, 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T("RED WIFI", 11, Gris, 700, esp = 1f)
                Row(Modifier.padding(top = 3.dp).clickable {
                    if (ip != null) {
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("ip", ip))
                        Toast.makeText(ctx, "IP copiada", Toast.LENGTH_SHORT).show()
                    }
                }, verticalAlignment = Alignment.CenterVertically) {
                    T(ip ?: "Sin conexión Wi-Fi", 17, Claro, 600)
                    if (ip != null) T("  ⧉", 15, Gris, 700)
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Azul).clickable {
                if (!abrirRastro(ctx)) Toast.makeText(ctx, "Rastro no está instalado", Toast.LENGTH_SHORT).show()
            }.padding(16.dp, 10.dp)) { T("Escanear", 14, Color.White, 700) }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun Control(s: String, color: Color, al: () -> Unit) =
    Box(Modifier.clip(RoundedCornerShape(99.dp)).clickable { al() }.padding(8.dp)) { T(s, 15, color, 700) }

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(Linea))

@Composable
private fun PanelActualizar(a: Actualizar) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val paso = a.paso
    val v = BuildConfig.VERSION_NAME
    val (titulo, nota) = when (paso) {
        Paso.Nada -> "Buscar actualización" to "Tienes la versión $v"
        Paso.Buscando -> "Buscando…" to "Un momento"
        Paso.AlDia -> "Arena Corp está al día" to "Tienes la versión $v"
        is Paso.Hay -> "Instalar versión ${paso.version}" to "Tienes la $v"
        is Paso.FaltaPermiso -> "Dar permiso" to "Android lo pide una vez para instalar"
        is Paso.Bajando -> "Bajando…" to "${(paso.parte * 100).toInt()} %"
        Paso.Instalando -> "Instalando…" to "Se abrirá de nuevo sola"
        is Paso.FaltaCodigo -> "Buscar actualización" to "Hace falta tu código de acceso"
        is Paso.Fallo -> "Intentar de nuevo" to paso.motivo
    }
    val fuerte = paso is Paso.Hay || paso is Paso.FaltaPermiso
    Column {
        T("ACTUALIZAR ARENA CORP", 10, Gris, 700, Modifier.padding(bottom = 8.dp), esp = 1f)
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (fuerte) Azul else Capa).border(1.dp, if (fuerte) Azul else Linea, RoundedCornerShape(14.dp)).clickable {
            when (paso) {
                is Paso.Hay -> scope.launch { a.instalar(paso) }
                is Paso.FaltaPermiso -> ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.fromParts("package", ctx.packageName, null)))
                is Paso.FaltaCodigo -> {}
                else -> scope.launch { a.buscar() }
            }
        }.padding(vertical = 13.dp), contentAlignment = Alignment.Center) { T(titulo, 15, if (fuerte) Color.White else Claro, 700) }
        Spacer(Modifier.height(6.dp))
        T(nota, 12, if (paso is Paso.Fallo) Rojo else Gris, 400)
        if (paso is Paso.Bajando) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Linea)) {
                Box(Modifier.fillMaxWidth(paso.parte.coerceIn(0f, 1f)).fillMaxHeight().background(Azul))
            }
        }
        if (paso is Paso.FaltaCodigo) {
            var c by remember { mutableStateOf("") }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(Capa).border(1.dp, Linea, RoundedCornerShape(11.dp)).padding(13.dp, 11.dp)) {
                if (c.isEmpty()) T("Pega tu código de acceso…", 14, Gris, 400)
                BasicTextField(c, { c = it }, textStyle = TextStyle(color = Claro, fontSize = 15.sp, fontFamily = RedHat), cursorBrush = SolidColor(Azul), singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(8.dp))
            Row {
                T("Crear uno", 13, Gris, 700, Modifier.clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Actualizar.CREAR))) })
                Spacer(Modifier.weight(1f))
                T("Guardar", 13, Claro, 700, Modifier.clickable { scope.launch { a.guardarCodigo(c) } })
            }
        }
    }
}

// pequeño ayudante: itemsIndexed para LazyColumn
private fun <T> androidx.compose.foundation.lazy.LazyListScope.itemsIndexed(lista: List<T>, contenido: @Composable (Int, T) -> Unit) {
    items(lista.size) { i -> contenido(i, lista[i]) }
}
