package com.presionlab.arenacorp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.UserHandle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

// Modo oscuro: sigue el ajuste del sistema o la elección de Configuración › Apariencia.
object Noche {
    var activa by mutableStateOf(false)
    /** 0 = claro, 1 = oscuro; en medio mientras el cambio se funde. */
    var mezcla by androidx.compose.runtime.mutableFloatStateOf(0f)
    private var anim: android.animation.ValueAnimator? = null
    /** "auto" (sigue al sistema), "claro" u "oscuro". Se guarda en esta app. */
    fun modo(ctx: Context) = ctx.getSharedPreferences("apariencia", 0).getString("tema", "auto") ?: "auto"
    private fun aplicarSinFundir(act: android.app.Activity) {
        val sistema = (act.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        activa = when (modo(act)) { "claro" -> false; "oscuro" -> true; else -> sistema }
    }
    fun aplicar(act: android.app.Activity) { aplicarSinFundir(act); anim?.cancel(); mezcla = if (activa) 1f else 0f }
    /** Guarda la elección y funde los colores al nuevo modo; la portada cambia sola porque lee [activa]. */
    fun elegir(act: android.app.Activity, m: String) {
        act.getSharedPreferences("apariencia", 0).edit().putString("tema", m).apply()
        val antes = activa
        aplicarSinFundir(act)
        if (activa == antes) return
        // Los colores se funden al nuevo modo en 0.4 s, como en TClock, sin rehacer la pantalla.
        (act as? androidx.activity.ComponentActivity)?.enableEdgeToEdge(statusBarStyle = if (activa) androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        anim?.cancel()
        anim = android.animation.ValueAnimator.ofFloat(mezcla, if (activa) 1f else 0f).apply {
            duration = 400
            interpolator = android.view.animation.PathInterpolator(.2f, .8f, .2f, 1f)
            addUpdateListener { mezcla = it.animatedValue as Float }
            start()
        }
    }
}

enum class Pantalla { Inicio, Buscar, Configuracion, Fijadas }

class Estado {
    var pantalla by mutableStateOf(Pantalla.Inicio)
    /** App que se mantuvo pulsada: muestra la hoja de opciones. */
    var menu by mutableStateOf<App?>(null)
    companion object {
        /** Pantalla a la que se vuelve después de cambiar el tema (la actividad se rehace). */
        var tras: Pantalla? = null
    }
}

class MainActivity : ComponentActivity() {
    private val recarga = mutableIntStateOf(0)
    private val estado = Estado()
    private val actualizar by lazy { Actualizar(this) }
    private val launcherApps by lazy { getSystemService(LauncherApps::class.java) }

    // Avisa en cuanto se instala, borra o actualiza una app, sin esperar a volver a Arena.
    private fun refrescar(p: String?) { runOnUiThread { Iconos.olvidar(p); recarga.intValue++ } }
    private val cambios = object : LauncherApps.Callback() {
        override fun onPackageAdded(p: String?, u: UserHandle?) = refrescar(p)
        override fun onPackageRemoved(p: String?, u: UserHandle?) = refrescar(p)
        override fun onPackageChanged(p: String?, u: UserHandle?) = refrescar(p)
        override fun onPackagesAvailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = refrescar(null)
        override fun onPackagesUnavailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = refrescar(null)
    }

    override fun onCreate(s: Bundle?) {
        Noche.aplicar(this)
        window.decorView.setBackgroundColor(Fondo.toArgb())
        // Borde a borde: la portada pasa por debajo de la barra de estado (reloj).
        // La barra de navegación se queda con el estilo por defecto para que se vea en el J3 (API 26).
        enableEdgeToEdge(statusBarStyle = if (Noche.activa) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        super.onCreate(s)
        Estado.tras?.let { estado.pantalla = it; Estado.tras = null }
        setContent { Arena(recarga.intValue, actualizar, estado) }
    }
    // Botón de inicio de Android estando en Arena: vuelve al inicio.
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); estado.menu = null; estado.pantalla = Pantalla.Inicio }
    override fun onStart() { super.onStart(); launcherApps.registerCallback(cambios) }
    override fun onStop() { super.onStop(); launcherApps.unregisterCallback(cambios) }
    override fun onResume() { super.onResume(); recarga.intValue++; lifecycleScope.launch { actualizar.seguir() } }
    override fun onDestroy() { super.onDestroy(); actualizar.soltar() }
}

@Composable
fun Arena(recarga: Int, actualizar: Actualizar, estado: Estado) {
    val ctx = LocalContext.current
    val ajustes = remember { Ajustes(ctx) }
    val apps = remember(recarga) { cargarApps(ctx) }
    LaunchedEffect(apps) { Iconos.cargar(ctx, apps) }
    var fijadas by remember(recarga) { mutableStateOf(ajustes.fijadas) }
    val fijadasSet = fijadas.toSet()
    val fijadasApps = fijadas.mapNotNull { k -> apps.firstOrNull { it.clave == k } }

    fun guardar(nueva: List<String>) { fijadas = nueva; ajustes.fijadas = nueva }
    fun alternar(a: App) { guardar(if (a.clave in fijadasSet) fijadas - a.clave else fijadas + a.clave) }
    // Se ordena lo que se ve; las fijadas de apps que ya no están quedan al final.
    fun mover(i: Int, d: Int) {
        val vis = fijadasApps.map { it.clave }.toMutableList(); val j = i + d
        if (j < 0 || j >= vis.size) return
        val t = vis[i]; vis[i] = vis[j]; vis[j] = t
        guardar(vis + (fijadas - vis.toSet()))
    }

    BackHandler(enabled = estado.menu != null || estado.pantalla != Pantalla.Inicio) {
        when {
            estado.menu != null -> estado.menu = null
            estado.pantalla == Pantalla.Fijadas -> estado.pantalla = Pantalla.Configuracion
            else -> estado.pantalla = Pantalla.Inicio
        }
    }

    Box(Modifier.fillMaxSize().background(Fondo).entra(estado.pantalla)) {
        when (estado.pantalla) {
            Pantalla.Inicio -> Inicio(recarga, apps, fijadasApps, fijadasSet, { lanzar(ctx, it) }, { estado.menu = it },
                { estado.pantalla = Pantalla.Buscar }, { estado.pantalla = Pantalla.Configuracion })
            Pantalla.Buscar -> Buscar(apps, fijadasSet, { lanzar(ctx, it); estado.pantalla = Pantalla.Inicio }, { estado.menu = it },
                { estado.pantalla = Pantalla.Inicio })
            Pantalla.Configuracion -> Configuracion(fijadasApps.size, actualizar, { estado.pantalla = Pantalla.Fijadas },
                { estado.pantalla = Pantalla.Inicio })
            Pantalla.Fijadas -> Fijadas(fijadasApps, { i, d -> mover(i, d) }, { alternar(it) }, { estado.pantalla = Pantalla.Configuracion })
        }
        estado.menu?.let { a ->
            Menu(a, a.clave in fijadasSet, cerrar = { estado.menu = null },
                abrir = { estado.menu = null; lanzar(ctx, a); estado.pantalla = Pantalla.Inicio },
                fijar = { estado.menu = null; alternar(a) },
                info = { estado.menu = null; abrirInfo(ctx, a) },
                quitar = { estado.menu = null; desinstalar(ctx, a) })
        }
    }
}

// ───────────────────────── Inicio ─────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Inicio(recarga: Int, apps: List<App>, fijadasApps: List<App>, fijadasSet: Set<String>,
                   abrir: (App) -> Unit, mantener: (App) -> Unit, alBuscar: () -> Unit, alConfig: () -> Unit) {
    val ctx = LocalContext.current
    val lista = rememberLazyListState()
    // Al volver al inicio (cada onResume incrementa recarga), la lista regresa arriba.
    LaunchedEffect(recarga) { lista.scrollToItem(0) }
    val lados = Modifier.padding(horizontal = 20.dp)
    LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)), state = lista) {
        item { Encabezado(ctx, alConfig) }
        item { CajaBuscar(lados.padding(top = 16.dp), alBuscar) }
        if (fijadasApps.isNotEmpty()) {
            item { Etiqueta("FIJADAS", lados.padding(top = 18.dp, bottom = 10.dp)) }
            items(fijadasApps.chunked(4)) { fila ->
                Row(lados.fillMaxWidth().padding(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    fila.forEach { a ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).combinedClickable(onClick = { abrir(a) }, onLongClick = { mantener(a) }),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            IconoApp(a, 64.dp, 16.dp)
                            Spacer(Modifier.height(7.dp))
                            T(a.nombre, 12, Claro, 500, lineas = 1, centro = true)
                        }
                    }
                    repeat(4 - fila.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        item { Etiqueta("APLICACIONES", lados.padding(top = if (fijadasApps.isEmpty()) 18.dp else 0.dp, bottom = 4.dp)) }
        items(apps, key = { it.clave }) { a ->
            FilaApp(a, null, a.clave in fijadasSet, { abrir(a) }, { mantener(a) }, lados, 50)
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilaApp(a: App, nombre: AnnotatedString?, fijada: Boolean, abrir: () -> Unit, mantener: () -> Unit, lados: Modifier, alto: Int) {
    Row(Modifier.fillMaxWidth().height(alto.dp).combinedClickable(onClick = abrir, onLongClick = mantener).then(lados), verticalAlignment = Alignment.CenterVertically) {
        IconoApp(a, 34.dp, 10.dp)
        Spacer(Modifier.width(13.dp))
        if (nombre != null) T(nombre, 16, Claro, 400, Modifier.weight(1f)) else T(a.nombre, 16, Claro, 400, Modifier.weight(1f), lineas = 1)
        if (fijada) T("Fijada", 12, Gris, 400, Modifier.padding(start = 8.dp))
    }
}

/** Portada con nombre, reloj y fecha, y la tarjeta de red. Aparte para que el tic del reloj
 *  (cada 10 s) recomponga solo esta parte y NO toda la lista de apps. */
@Composable
private fun Encabezado(ctx: Context, alConfig: () -> Unit) {
    var ahora by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { ahora = Date(); delay(10_000) } }
    val ip = remember(ahora) { ipWifi(ctx) }
    val red = remember(ahora) { redWifi(ctx) }
    val horas = remember(ahora) { SimpleDateFormat("h:mm", Locale("es")).format(ahora) }
    val ampm = remember(ahora) { SimpleDateFormat("a", Locale("es")).format(ahora).lowercase() }
    val fecha = remember(ahora) { SimpleDateFormat("EEEE d 'de' MMMM", Locale("es")).format(ahora).lowercase() }
    val arriba = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val alto = (LocalConfiguration.current.screenHeightDp * 0.355f).coerceIn(220f, 300f).dp
    Column {
        Box(Modifier.fillMaxWidth().height(alto + arriba)) {
            Image(painterResource(if (Noche.activa) R.drawable.portada_oscura else R.drawable.portada), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Fondo.copy(alpha = 0.55f), 0.16f to Fondo.copy(alpha = 0.15f), 0.27f to Color.Transparent, 0.40f to Color.Transparent,
                0.58f to Fondo.copy(alpha = 0.30f), 0.71f to Fondo.copy(alpha = 0.62f), 0.83f to Fondo.copy(alpha = 0.86f), 0.95f to Fondo, 1f to Fondo)))
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f)) {
                    T("Arena Corp", 15, Claro, 600, Modifier.alignByBaseline(), esp = -0.15f)
                    T(" · by ", 15, Gris, 400, Modifier.alignByBaseline())
                    // Logo PresionLAB intacto: mismos trazos del lienzo, sobre la misma línea que el texto.
                    MarcaPresionLab(12.3.dp, Modifier.alignBy { (it.measuredHeight * 760f / 820f).toInt() })
                }
                BotonRedondo(Picto.ENGRANE, "Configuración", alConfig)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 16.dp)) {
                Row {
                    T(horas, 60, Claro, 300, Modifier.alignByBaseline(), esp = -2.4f, num = true)
                    T(ampm, 18, Gris2, 500, Modifier.alignByBaseline().padding(start = 8.dp))
                }
                T(fecha, 15, Gris2, 400, Modifier.padding(top = 2.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp).height(IntrinsicSize.Min)) {
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Capa).border(1.dp, Linea, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 11.dp)) {
                Etiqueta(if (red != null) "RED WIFI · ${red.uppercase()}" else "RED WIFI")
                Row(Modifier.padding(top = 2.dp).clickable(enabled = ip != null) {
                    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("ip", ip))
                    Toast.makeText(ctx, "IP copiada", Toast.LENGTH_SHORT).show()
                }, verticalAlignment = Alignment.CenterVertically) {
                    T(ip ?: "Sin conexión Wi-Fi", 16, Claro, 400, num = true, lineas = 1)
                    if (ip != null) Pictograma(Picto.COPIAR, Gris, 15.dp, modifier = Modifier.padding(start = 8.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Row(Modifier.fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(Azul).clickable {
                if (!abrirRastro(ctx)) Toast.makeText(ctx, "Rastro no está instalado", Toast.LENGTH_SHORT).show()
            }.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Pictograma(Picto.LUPA, SobreAzul, 17.dp)
                Spacer(Modifier.width(8.dp))
                T("Escanear", 15, SobreAzul, 600)
            }
        }
    }
}

/** Botón redondo de la portada (área de toque de 44). */
@Composable
private fun BotonRedondo(dibujo: List<String>, nombre: String, al: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = nombre, onClick = al), Alignment.Center) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Fondo.copy(alpha = 0.8f)).border(1.dp, Linea, CircleShape), Alignment.Center) {
            Pictograma(dibujo, Claro, 20.dp)
        }
    }
}

@Composable
private fun CajaBuscar(modifier: Modifier, al: () -> Unit) {
    Row(modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).background(Capa).border(1.dp, Linea, RoundedCornerShape(12.dp))
        .clickable(onClick = al).padding(start = 14.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Pictograma(Picto.LUPA, Gris, 18.dp)
        Spacer(Modifier.width(10.dp))
        T("Buscar app", 16, Gris)
    }
}

// ───────────────────────── Buscar ─────────────────────────

@Composable
private fun Buscar(apps: List<App>, fijadasSet: Set<String>, abrir: (App) -> Unit, mantener: (App) -> Unit, volver: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val foco = remember { FocusRequester() }
    val teclado = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { foco.requestFocus() }
    val buscado = plano(q.trim())
    // Busca mientras escribes, sin acentos ni mayúsculas; primero las que empiezan así.
    val res = remember(buscado, apps) {
        if (buscado.isEmpty()) apps.map { it to -1 }
        else apps.mapNotNull { a -> plano(a.nombre).indexOf(buscado).takeIf { it >= 0 }?.let { a to it } }.sortedBy { if (it.second == 0) 0 else 1 }
    }
    fun ir(a: App) { teclado?.hide(); abrir(a) }
    Column(Modifier.fillMaxSize().background(Fondo).windowInsetsPadding(WindowInsets.safeDrawing).padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.offset(x = (-10).dp).size(40.dp, 44.dp).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Cerrar búsqueda") { teclado?.hide(); volver() }, Alignment.Center) {
                Pictograma(Picto.ATRAS, Claro, 20.dp, grosor = 2f)
            }
            Row(Modifier.weight(1f).offset(x = (-4).dp).height(48.dp).clip(RoundedCornerShape(12.dp)).background(Capa).border(1.5.dp, Azul, RoundedCornerShape(12.dp))
                .padding(start = 14.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Pictograma(Picto.LUPA, Gris, 18.dp)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (q.isEmpty()) T("Buscar app", 16, Gris)
                    BasicTextField(q, { q = it }, Modifier.fillMaxWidth().focusRequester(foco), singleLine = true,
                        textStyle = estilo(16, Claro), cursorBrush = SolidColor(Azul),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (res.size == 1) ir(res[0].first) }))
                }
                if (q.isNotEmpty()) Box(Modifier.size(28.dp).clip(CircleShape).background(Suave).clickable(onClickLabel = "Borrar búsqueda") { q = "" }, Alignment.Center) {
                    Pictograma(Picto.CERRAR, Gris2, 13.dp, grosor = 2.4f)
                }
            }
        }
        Etiqueta(if (res.size == 1) "1 APP" else "${res.size} APPS", Modifier.padding(top = 14.dp, bottom = 2.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(res, key = { it.first.clave }) { (a, i) ->
                val nombre = if (i < 0) null else buildAnnotatedString {
                    append(a.nombre.substring(0, i))
                    withStyle(SpanStyle(fontWeight = FontWeight(700))) { append(a.nombre.substring(i, i + buscado.length)) }
                    append(a.nombre.substring(i + buscado.length))
                }
                FilaApp(a, nombre, a.clave in fijadasSet, { ir(a) }, { teclado?.hide(); mantener(a) }, Modifier, 52)
            }
            item {
                T(if (res.isEmpty()) "Ninguna app se llama así." else "Busca mientras escribes, sin importar acentos ni mayúsculas. Si hay una sola, Enter la abre.",
                    13, Gris, 400, Modifier.padding(top = 10.dp, bottom = 16.dp))
            }
        }
    }
}

// ───────────────────── Mantener pulsada ─────────────────────

@Composable
private fun Menu(a: App, fijada: Boolean, cerrar: () -> Unit, abrir: () -> Unit, fijar: () -> Unit, info: () -> Unit, quitar: () -> Unit) {
    val nada = remember { MutableInteractionSource() }
    val nada2 = remember { MutableInteractionSource() }
    Box(Modifier.fillMaxSize().background(Velo).clickable(interactionSource = nada, indication = null, onClick = cerrar)) {
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(Capa)
            .clickable(interactionSource = nada2, indication = null, onClick = {})
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 20.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Borde2))
            Row(Modifier.padding(top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                IconoApp(a, 44.dp, 13.dp)
                Spacer(Modifier.width(14.dp))
                Column {
                    T(a.nombre, 17, Claro, 600, lineas = 1)
                    T(if (fijada) "Fijada en el inicio" else "En la lista de apps", 13, Gris)
                }
            }
            Opcion(Picto.ABRIR, "Abrir", null, abrir)
            Opcion(if (fijada) Picto.SOLTAR else Picto.FIJAR, if (fijada) "Quitar de fijadas" else "Fijar en el inicio", null, fijar)
            Opcion(Picto.INFO, "Información de la app", "Abre la ficha de Android", info)
            if (!a.sistema) Opcion(Picto.BASURA, "Desinstalar", "Android te pide confirmar", quitar)
        }
    }
}

@Composable
private fun Opcion(dibujo: List<String>, t: String, nota: String?, al: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Linea))
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = al).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(24.dp), Alignment.Center) { Pictograma(dibujo, Claro, 21.dp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            T(t, 16, Claro, 500)
            if (nota != null) T(nota, 12, Gris, 400, Modifier.padding(top = 1.dp))
        }
    }
}

// ───────────────────── Configuración ─────────────────────

@Composable
private fun BarraArriba(titulo: String, atras: () -> Unit, accion: String? = null, alAccion: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().background(Capa)) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp)) {
            Row(Modifier.align(Alignment.CenterStart).clip(RoundedCornerShape(8.dp)).clickable(onClick = atras).padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Pictograma(Picto.ATRAS, Claro, 18.dp, grosor = 2f)
                Spacer(Modifier.width(4.dp))
                T("Atrás", 15, Claro, 500)
            }
            T(titulo, 16, Claro, 600, Modifier.align(Alignment.Center))
            if (accion != null) T(accion, 15, Claro, 700, Modifier.align(Alignment.CenterEnd).clip(RoundedCornerShape(8.dp)).clickable(onClick = alAccion).padding(horizontal = 8.dp, vertical = 12.dp))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Linea))
    }
}

private val Tarjeta = RoundedCornerShape(12.dp)
private fun Modifier.tarjeta(): Modifier = this.clip(Tarjeta).background(Capa).border(1.dp, Linea, Tarjeta)

@Composable
private fun Configuracion(nFijadas: Int, actualizar: Actualizar, alFijadas: () -> Unit, volver: () -> Unit) {
    val ctx = LocalContext.current
    var actual by remember { androidx.compose.runtime.mutableStateOf(Noche.modo(ctx)) }
    Column(Modifier.fillMaxSize().background(Fondo).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        BarraArriba("Configuración", volver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Etiqueta("APPS FIJADAS", Modifier.padding(horizontal = 4.dp))
            Row(Modifier.fillMaxWidth().tarjeta().clickable(onClick = alFijadas).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)).background(Suave), Alignment.Center) { Pictograma(Picto.FIJAR, Claro, 20.dp) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    T("Fijar y ordenar apps", 16, Claro, 500)
                    T(when (nFijadas) { 0 -> "Ninguna fijada todavía"; 1 -> "1 fijada en el inicio"; else -> "$nFijadas fijadas en el inicio" }, 13, Gris)
                }
                Pictograma(Picto.SIGUE, Gris, 16.dp, grosor = 2f)
            }
            Etiqueta("APARIENCIA", Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp))
            Row(Modifier.fillMaxWidth().tarjeta().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("auto" to "Automático", "claro" to "Claro", "oscuro" to "Oscuro").forEach { (clave, nombre) ->
                    val sel = clave == actual
                    Box(Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(8.dp)).background(if (sel) Azul else Color.Transparent).clickable {
                        if (!sel) { actual = clave; (ctx as? android.app.Activity)?.let { Noche.elegir(it, clave) } }
                    }, Alignment.Center) { T(nombre, 14, if (sel) SobreAzul else Claro, if (sel) 600 else 500) }
                }
            }
            T("Automático sigue el modo claro u oscuro del teléfono.", 13, Gris, 400, Modifier.padding(horizontal = 4.dp))
            Etiqueta("ACTUALIZAR", Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp))
            PanelActualizar(actualizar)
        }
    }
}

@Composable
private fun PanelActualizar(a: Actualizar) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val paso = a.paso
    val v = BuildConfig.VERSION_NAME
    val (titulo, nota) = when (paso) {
        Paso.Nada -> "Buscar actualización" to "Cuando haya una versión nueva, este botón se pone azul y dice Instalar."
        Paso.Buscando -> "Buscando…" to "Un momento"
        Paso.AlDia -> "Buscar actualización" to "Arena Corp está al día."
        is Paso.Hay -> "Instalar versión ${paso.version}" to "Tienes la $v"
        is Paso.FaltaPermiso -> "Dar permiso" to "Android lo pide una vez para instalar"
        is Paso.Bajando -> "Bajando…" to "${(paso.parte * 100).toInt()} %"
        Paso.Instalando -> "Instalando…" to "Se abrirá de nuevo sola"
        is Paso.FaltaCodigo -> "Buscar actualización" to "Hace falta tu código de acceso"
        is Paso.Fallo -> "Intentar de nuevo" to paso.motivo
    }
    val fuerte = paso is Paso.Hay || paso is Paso.FaltaPermiso
    val ocupado = paso is Paso.Buscando || paso is Paso.Bajando || paso is Paso.Instalando || paso is Paso.FaltaCodigo
    Column(Modifier.fillMaxWidth().tarjeta().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row {
            T("Arena Corp", 16, Claro, 500, Modifier.weight(1f).alignByBaseline())
            T("versión $v", 13, Gris, 400, Modifier.alignByBaseline())
        }
        val forma = RoundedCornerShape(12.dp)
        val base = Modifier.fillMaxWidth().height(46.dp).clip(forma)
        Row((if (fuerte) base.background(Azul) else base.border(1.dp, Linea, forma)).clickable(enabled = !ocupado) {
            when (paso) {
                is Paso.Hay -> scope.launch { a.instalar(paso) }
                is Paso.FaltaPermiso -> ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.fromParts("package", ctx.packageName, null)))
                else -> scope.launch { a.buscar() }
            }
        }, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (!fuerte) { Pictograma(Picto.ACTUALIZAR, Claro, 17.dp); Spacer(Modifier.width(8.dp)) }
            T(titulo, 15, if (fuerte) SobreAzul else Claro, 600)
        }
        if (paso is Paso.Bajando) {
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Linea)) {
                Box(Modifier.fillMaxWidth(paso.parte.coerceIn(0f, 1f)).fillMaxHeight().background(Azul))
            }
        }
        T(nota, 13, if (paso is Paso.Fallo) Rojo else Gris, 400)
        if (paso is Paso.FaltaCodigo) {
            var c by remember { mutableStateOf("") }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Fondo).border(1.dp, Linea, RoundedCornerShape(8.dp)).padding(13.dp, 11.dp)) {
                if (c.isEmpty()) T("Pega tu código de acceso…", 14, Gris, 400)
                BasicTextField(c, { c = it }, Modifier.fillMaxWidth(), textStyle = estilo(15, Claro), cursorBrush = SolidColor(Azul), singleLine = true)
            }
            Row {
                T("Crear uno", 13, Gris, 500, Modifier.clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(Actualizar.CREAR))) })
                Spacer(Modifier.weight(1f))
                T("Guardar", 13, Claro, 700, Modifier.clickable { scope.launch { a.guardarCodigo(c) } })
            }
        }
    }
}

// ───────────────────── Fijar y ordenar ─────────────────────

@Composable
private fun Fijadas(fijadasApps: List<App>, mover: (Int, Int) -> Unit, quitar: (App) -> Unit, volver: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Fondo).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        BarraArriba("Fijadas", volver, "Listo", volver)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            T("Usa las flechas para ordenarlas. Pon arriba las que más usas; aparecen primero en el inicio.", 13, Gris, 400, Modifier.padding(horizontal = 4.dp))
            Column(Modifier.fillMaxWidth().tarjeta().padding(horizontal = 14.dp, vertical = 6.dp)) {
                if (fijadasApps.isEmpty()) T("Todavía no hay apps fijadas.", 15, Gris2, 400, Modifier.padding(vertical = 16.dp))
                fijadasApps.forEachIndexed { i, a ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Linea))
                    Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconoApp(a, 34.dp, 10.dp)
                        Spacer(Modifier.width(14.dp))
                        T(a.nombre, 17, Claro, 500, Modifier.weight(1f), lineas = 1)
                        Flecha(Picto.ARRIBA, "Subir", i > 0) { mover(i, -1) }
                        Flecha(Picto.ABAJO, "Bajar", i < fijadasApps.size - 1) { mover(i, 1) }
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClickLabel = "Quitar de fijadas") { quitar(a) }, Alignment.Center) {
                            Pictograma(Picto.CERRAR, Gris, 19.dp)
                        }
                    }
                }
            }
            T("Mantén pulsada cualquier app de la lista para fijarla o quitarla de aquí.", 13, Gris, 400, Modifier.padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun Flecha(dibujo: List<String>, nombre: String, activa: Boolean, al: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(enabled = activa, onClickLabel = nombre, onClick = al), Alignment.Center) {
        Pictograma(dibujo, if (activa) Claro else Borde2, 20.dp)
    }
}

/** Cada pantalla nueva entra suave desde abajo (0.28 s), como en TClock. Va después del fondo, para que el fondo no parpadee. */
fun Modifier.entra(clave: Any?): Modifier = composed {
    val a = androidx.compose.runtime.remember(clave) { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(a) {
        a.animateTo(1f, androidx.compose.animation.core.tween(280, easing = androidx.compose.animation.core.CubicBezierEasing(.2f, .8f, .2f, 1f)))
    }
    graphicsLayer { alpha = a.value; translationY = (1f - a.value) * 6f * density }
}
