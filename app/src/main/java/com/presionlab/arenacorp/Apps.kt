package com.presionlab.arenacorp

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Process
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

class App(val nombre: String, val componente: ComponentName, val info: LauncherActivityInfo) {
    val clave get() = "${componente.packageName}/${componente.className}"
    val paquete: String get() = componente.packageName
    /** Las apps del sistema no se pueden desinstalar desde un launcher. */
    val sistema get() = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
}

fun cargarApps(ctx: Context): List<App> {
    val orden = Collator.getInstance(Locale.forLanguageTag("es"))
    return ctx.getSystemService(LauncherApps::class.java)
        .getActivityList(null, Process.myUserHandle())
        .filter { it.componentName.packageName != ctx.packageName }
        .map { App(it.label.toString(), it.componentName, it) }
        .sortedWith { a, b -> orden.compare(a.nombre, b.nombre) }
}

fun lanzar(ctx: Context, app: App) {
    runCatching {
        ctx.getSystemService(LauncherApps::class.java)
            .startMainActivity(app.componente, Process.myUserHandle(), null, null)
    }
}

/** Ficha de la app en Ajustes de Android. */
fun abrirInfo(ctx: Context, app: App) {
    runCatching {
        ctx.getSystemService(LauncherApps::class.java)
            .startAppDetailsActivity(app.componente, Process.myUserHandle(), null, null)
    }
}

/** Pide a Android que desinstale la app: el aviso para confirmar es de Android. */
fun desinstalar(ctx: Context, app: App) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.paquete, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Texto sin acentos y en minúsculas, letra por letra (mismo largo que el original), para buscar. */
fun plano(s: String) = buildString(s.length) {
    for (ch in s) append(Normalizer.normalize(ch.toString(), Normalizer.Form.NFD).firstOrNull()?.lowercaseChar() ?: ch)
}

/** Abre Rastro (escáner de red) si está instalado; devuelve false si no. */
fun abrirRastro(ctx: Context): Boolean {
    val i = ctx.packageManager.getLaunchIntentForPackage("com.presionlab.rastro") ?: return false
    ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    return true
}

fun ipWifi(ctx: Context): String? {
    val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
    @Suppress("DEPRECATION")
    val ip = wm.connectionInfo?.ipAddress ?: 0
    if (ip == 0) return null
    return "%d.%d.%d.%d".format(ip and 0xff, ip shr 8 and 0xff, ip shr 16 and 0xff, ip shr 24 and 0xff)
}

/** Nombre de la red Wi-Fi si Android lo da sin pedir ubicación (en Android 8.1 o más nuevo no lo da). */
fun redWifi(ctx: Context): String? {
    val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
    @Suppress("DEPRECATION")
    val s = wm.connectionInfo?.ssid ?: return null
    val n = s.removeSurrounding("\"")
    return if (n.isBlank() || n == "<unknown ssid>" || n.startsWith("0x")) null else n
}

fun bateria(ctx: Context): Pair<Int, Boolean> {
    val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return 0 to false
    val total = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
    return (i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / total) to
        (i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
}

class Ajustes(ctx: Context) {
    private val p = ctx.getSharedPreferences("arenacorp", Context.MODE_PRIVATE)
    var fijadas: List<String>
        get() = (p.getString("fijadas", "") ?: "").split("\n").filter { it.isNotBlank() }
        set(v) { p.edit().putString("fijadas", v.joinToString("\n")).apply() }
}
