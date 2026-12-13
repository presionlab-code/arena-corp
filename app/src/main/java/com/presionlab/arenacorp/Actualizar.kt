package com.presionlab.arenacorp

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** En qué va la actualización. */
sealed interface Paso {
    data object Nada : Paso
    data object Buscando : Paso
    data object AlDia : Paso
    data class Hay(val version: String, val url: String, val peso: Long) : Paso
    data class FaltaPermiso(val hay: Hay) : Paso
    data class Bajando(val parte: Float) : Paso
    data object Instalando : Paso
    data class FaltaCodigo(val motivo: String? = null) : Paso
    data class Fallo(val motivo: String) : Paso
}

/**
 * Baja la versión más reciente de Arena de su repositorio privado y se la da a Android para instalarla.
 * Android solo la acepta si lleva la misma firma que la instalada.
 */
class Actualizar(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("actualizar", Context.MODE_PRIVATE)
    private val api get() = (if (BuildConfig.DEBUG) prefs.getString("api", null) else null) ?: "https://api.github.com"
    var paso by mutableStateOf<Paso>(Paso.Nada)
        private set
    private val ocupado get() = paso is Paso.Buscando || paso is Paso.Bajando || paso is Paso.Instalando

    private val respuesta = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (val r = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val extra = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                                else i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                    extra?.let { ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                PackageInstaller.STATUS_SUCCESS -> paso = Paso.AlDia
                PackageInstaller.STATUS_FAILURE_ABORTED -> paso = Paso.Fallo("No se instaló")
                PackageInstaller.STATUS_FAILURE_STORAGE -> paso = Paso.Fallo("No hay espacio en el teléfono")
                PackageInstaller.STATUS_FAILURE_CONFLICT -> paso = Paso.Fallo("La firma no coincide")
                else -> paso = Paso.Fallo("Android no la aceptó ($r)")
            }
        }
    }

    init { ctx.registerReceiver(respuesta, IntentFilter(AVISO), Context.RECEIVER_NOT_EXPORTED) }
    fun soltar() = ctx.unregisterReceiver(respuesta)

    /** La versión nueva, la primera vez que se abre Arena después de actualizarla. */
    fun recienActualizada(): String? {
        val antes = prefs.getString("version", null)
        if (antes != BuildConfig.VERSION_NAME) prefs.edit().putString("version", BuildConfig.VERSION_NAME).apply()
        return BuildConfig.VERSION_NAME.takeIf { antes != null && antes != it }
    }

    /** Al abrir el menú: lo que quedó de antes ya no vale. */
    fun olvidar() { if (!ocupado) paso = Paso.Nada }

    suspend fun guardarCodigo(c: String) {
        if (!FORMATO.matches(c.trim())) { paso = Paso.FaltaCodigo("Ese no es un código de acceso. Cópialo completo."); return }
        prefs.edit().putString("codigo", c.trim()).apply()
        buscar()
    }

    suspend fun buscar() {
        if (ocupado) return
        val codigo = prefs.getString("codigo", null) ?: run { paso = Paso.FaltaCodigo(); return }
        paso = Paso.Buscando
        paso = withContext(Dispatchers.IO) {
            runCatching {
                val con = abrir("$api/repos/$REPO/releases/latest", codigo, "application/vnd.github+json")
                try {
                    when (con.responseCode) {
                        200 -> {
                            val d = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
                            val v = d.getString("tag_name").removePrefix("v")
                            val l = d.getJSONArray("assets")
                            val apk = (0 until l.length()).map { l.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk") }
                            if (apk == null || !masNueva(v, BuildConfig.VERSION_NAME)) Paso.AlDia
                            else Paso.Hay(v, apk.getString("url"), apk.getLong("size"))
                        }
                        401 -> { prefs.edit().remove("codigo").apply(); Paso.FaltaCodigo("El código venció o no es válido.") }
                        403, 404 -> { prefs.edit().remove("codigo").apply(); Paso.FaltaCodigo("Ese código no tiene permiso para Arena.") }
                        else -> Paso.Fallo("GitHub no respondió bien (${con.responseCode})")
                    }
                } finally { con.disconnect() }
            }.getOrElse { Paso.Fallo("Sin conexión") }
        }
    }

    suspend fun instalar(hay: Paso.Hay) {
        if (ocupado) return
        // Android lo pide una sola vez; si se pide a mitad de la instalación, la cancela
        if (!ctx.packageManager.canRequestPackageInstalls()) { paso = Paso.FaltaPermiso(hay); return }
        val codigo = prefs.getString("codigo", null) ?: return
        paso = Paso.Bajando(0f)
        val motivo = withContext(Dispatchers.IO) {
            val instalador = ctx.packageManager.packageInstaller
            var id = -1
            runCatching {
                val p = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                p.setAppPackageName(ctx.packageName)
                p.setSize(hay.peso)
                // En Android 12+ ya no vuelve a preguntar; en versiones viejas pedirá confirmar (normal)
                if (Build.VERSION.SDK_INT >= 31) p.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                id = instalador.createSession(p)
                instalador.openSession(id).use { s ->
                    var con = abrir(hay.url, codigo, "application/octet-stream")
                    // GitHub manda a otro servidor (puede haber varios saltos): allí se va sin el código de acceso
                    var saltos = 0
                    while (con.responseCode in 301..308 && saltos++ < 5) {
                        val destino = con.getHeaderField("Location")
                        con.disconnect()
                        con = abrir(destino, null, "application/octet-stream")
                    }
                    if (con.responseCode != 200) error("el servidor respondió ${con.responseCode}")
                    var van = 0L
                    s.openWrite("arenacorp.apk", 0, hay.peso).use { sale ->
                        con.inputStream.use { entra ->
                            val b = ByteArray(1 shl 16)
                            while (true) {
                                val n = entra.read(b)
                                if (n < 0) break
                                sale.write(b, 0, n)
                                van += n
                                paso = Paso.Bajando(van / hay.peso.toFloat())
                            }
                        }
                        check(van == hay.peso)
                        s.fsync(sale)
                    }
                    con.disconnect()
                    paso = Paso.Instalando
                    s.commit(PendingIntent.getBroadcast(ctx, id, Intent(AVISO).setPackage(ctx.packageName), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE).intentSender)
                }
                null
            }.getOrElse { e -> if (id >= 0) runCatching { instalador.abandonSession(id) }; e.message ?: "error desconocido" }
        }
        if (motivo != null) paso = Paso.Fallo("No se pudo bajar: $motivo")
    }

    /** Al volver de dar el permiso, sigue sola. */
    suspend fun seguir() { (paso as? Paso.FaltaPermiso)?.let { if (ctx.packageManager.canRequestPackageInstalls()) instalar(it.hay) } }

    private fun abrir(url: String, codigo: String?, tipo: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 20_000
        instanceFollowRedirects = false
        setRequestProperty("Accept", tipo)
        setRequestProperty("User-Agent", "ArenaCorp")
        if (codigo != null) setRequestProperty("Authorization", "Bearer $codigo")
    }

    companion object {
        private const val REPO = "indigo2121/arena-corp"
        private const val AVISO = "com.presionlab.arenacorp.INSTALADA"
        private val FORMATO = Regex("^(github_pat_|ghp_)[A-Za-z0-9_]{20,255}$")

        /** Donde se crea el código: solo falta elegir el repositorio arena. */
        const val CREAR = "https://github.com/settings/personal-access-tokens/new?name=Arena+Corp&description=Actualizar+Arena+Corp+desde+el+celular&target_name=indigo2121&expires_in=366&contents=read"

        fun masNueva(a: String, b: String): Boolean {
            val (x, y) = listOf(a, b).map { v -> v.split(".").map { it.toIntOrNull() ?: 0 } }
            return (0 until maxOf(x.size, y.size)).map { (x.getOrElse(it) { 0 }).compareTo(y.getOrElse(it) { 0 }) }.firstOrNull { it != 0 } == 1
        }
    }
}
