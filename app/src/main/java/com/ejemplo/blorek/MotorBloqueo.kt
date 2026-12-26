package com.ejemplo.blorek

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object MotorBloqueo {

    @Volatile private var dominios: Set<String> = emptySet()
    @Volatile private var excepciones: Set<String> = emptySet()
    @Volatile private var negra: Set<String> = emptySet()
    @Volatile private var blanca: Set<String> = emptySet()
    @Volatile private var totalCargados = 0
    @Volatile private var cargado = false
    @Volatile private var versionReglas = 0
    private val cacheDecisiones = ConcurrentHashMap<String, Boolean>()
    private const val MAX_CACHE_DECISIONES = 2048
    private val separador = Regex("\\s+")

    private val integrados: Set<String> = setOf(
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "googletagmanager.com",
        "googletagservices.com",
        "google-analytics.com",
        "analytics.google.com",
        "adservice.google.com",
        "ads.google.com",
        "adwords.google.com",
        "2mdn.net",
        "adnxs.com",
        "adsrvr.org",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "scorecardresearch.com",
        "quantserve.com",
        "moatads.com",
        "adcolony.com",
        "applovin.com",
        "vungle.com",
        "chartboost.com",
        "ironsrc.com",
        "inmobi.com",
        "mopub.com",
        "startapp.com",
        "tapjoy.com",
        "adjust.com",
        "appsflyer.com",
        "kochava.com",
        "singular.net",
        "tenjin.io",
        "unityads.unity3d.com",
        "amazon-adsystem.com",
        "media.net",
        "adition.com",
        "smartadserver.com",
        "33across.com",
        "bidswitch.net",
        "casalemedia.com",
        "contextweb.com",
        "districtm.io",
        "emxdgt.com",
        "exelator.com",
        "gumgum.com",
        "indexww.com",
        "lijit.com",
        "loopme.me",
        "mgid.com",
        "nativeads.com",
        "onetag.com",
        "revcontent.com",
        "rhythmone.com",
        "sharethrough.com",
        "sovrn.com",
        "spotxchange.com",
        "teads.tv",
        "tremorhub.com",
        "triplelift.com",
        "videoamp.com",
        "yieldmo.com",
        "adform.net",
        "adsafeprotected.com",
        "advertising.com",
        "amobee.com",
        "undertone.com",
        "carbonads.com",
        "buysellads.com",
        "zergnet.com",
        "plista.com",
        "dable.io",
        "adroll.com",
        "retargeter.com",
        "perfectaudience.com",
        "bat.bing.com",
        "clarity.ms",
        "hotjar.com",
        "mouseflow.com",
        "crazyegg.com",
        "clicktale.net",
        "inspectlet.com",
        "smartlook.com",
        "luckyorange.com",
        "mixpanel.com",
        "amplitude.com",
        "segment.io",
        "segment.com",
        "heap.io",
        "fullstory.com",
        "newrelic.com",
        "optimizely.com",
        "comscore.com",
        "nielsen.com",
        "quantcast.com",
        "umeng.com",
        "umengcloud.com",
        "app-measurement.com",
        "mc.yandex.ru",
        "an.yandex.ru",
        "ads.yandex.ru",
        "yabs.yandex.ru",
        "ads.vk.com",
        "ad.vk.com",
        "ads.mail.ru",
        "ad.mail.ru",
        "top-fwz1.mail.ru",
        "r.mail.ru",
        "ads.tiktok.com",
        "analytics.tiktok.com",
        "adsterra.com",
        "propellerads.com",
        "popads.net",
        "popcash.net",
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.net",
        "adcash.com",
        "clickadu.com",
        "hilltopads.net",
        "ads-twitter.com",
        "ads.linkedin.com",
        "ads.pinterest.com",
        "serving-sys.com",
        "sizmek.com",
        "innovid.com",
        "extremereach.com",
        "yieldlab.net",
        "1rx.io",
        "360yield.com",
        "3lift.com",
        "ads.yahoo.com",
        "adtech.de",
        "adtechus.com",
        "yieldmanager.com",
        "brightroll.com",
        "tremorvideo.com"
    )

    fun total(): Int = totalCargados

    fun estaCargado(): Boolean = cargado

    fun hayListas(contexto: Context): Boolean {
        val carpeta = File(contexto.filesDir, "listas")
        val prefs = Ajustes.prefs(contexto)
        for (fuente in DescargadorListas.FUENTES) {
            if (!prefs.getBoolean("fuente_" + fuente.id, fuente.activaPorDefecto)) continue
            val archivo = File(carpeta, fuente.id + ".txt")
            if (archivo.isFile && archivo.length() > 0L) return true
        }
        return false
    }

    @Synchronized
    fun cargar(contexto: Context, forzar: Boolean = false) {
        if (cargado && !forzar) return
        val conjunto = HashSet<String>(integrados.size + 4096)
        conjunto.addAll(integrados)
        val permitidos = HashSet<String>()

        val carpeta = File(contexto.filesDir, "listas")
        val prefs = Ajustes.prefs(contexto)
        for (fuente in DescargadorListas.FUENTES) {
            val activa = prefs.getBoolean("fuente_" + fuente.id, fuente.activaPorDefecto)
            if (!activa) continue
            val archivo = File(carpeta, fuente.id + ".txt")
            if (!archivo.isFile || archivo.length() == 0L) continue
            try {
                archivo.bufferedReader().useLines { lineas ->
                    lineas.forEach { linea -> anadirLinea(linea, conjunto, permitidos) }
                }
            } catch (e: Exception) {
                // Un archivo dañado no debe impedir usar el resto de listas.
            }
        }

        dominios = conjunto
        excepciones = permitidos
        totalCargados = conjunto.size
        recargarReglas(contexto)
        NucleoRust.cargarDominios(dominios, excepciones)
        cargado = true
    }

    fun recargarReglas(contexto: Context) {
        val prefs = Ajustes.prefs(contexto)
        blanca = normalizar(prefs.getStringSet(Ajustes.CLAVE_BLANCA, emptySet()))
        negra = normalizar(prefs.getStringSet(Ajustes.CLAVE_NEGRA, emptySet()))
        versionReglas++
        cacheDecisiones.clear()
        NucleoRust.actualizarUsuario(blanca, negra)
    }

    private fun normalizar(origen: Set<String>?): Set<String> {
        if (origen.isNullOrEmpty()) return emptySet()
        val salida = HashSet<String>(origen.size)
        for (d in origen) {
            val limpio = d.trim().lowercase().trimEnd('.')
            if (limpio.isNotEmpty()) salida.add(limpio)
        }
        return salida
    }

    private val dominiosProtegidos: Set<String> = setOf(
        "google.com",
        "googleapis.com",
        "googleapis.cn",
        "gstatic.com",
        "googleusercontent.com",
        "googlevideo.com",
        "gvt1.com",
        "gvt2.com",
        "gvt3.com",
        "youtube.com",
        "youtube-nocookie.com",
        "youtu.be",
        "yt.be",
        "ytimg.com",
        "ggpht.com",
        "tiktok.com",
        "tiktokv.com",
        "tiktokcdn.com",
        "tiktokcdn-us.com",
        "tiktokv.us",
        "tiktokw.us",
        "tiktokce.com",
        "ttwstatic.com",
        "musical.ly",
        "muscdn.com",
        "byteoversea.com",
        "ibytedtos.com",
        "ibyteimg.com",
        "byteimg.com",
        "byteacctimg.com",
        "bytedance.com",
        "bytedance.net",
        "isnssdk.com",
        "snssdk.com",
        "pstatp.com",
        "bytecdn.com",
        "amemv.com"
    )

    fun estaBloqueado(host: String): Boolean {
        val nativo = NucleoRust.estaBloqueado(host)
        if (nativo != null) return nativo
        val h = normalizarHost(host)
        if (h.isEmpty()) return false
        cacheDecisiones[h]?.let { return it }
        val version = versionReglas
        val resultado = decidir(h)
        if (version == versionReglas) {
            if (cacheDecisiones.size >= MAX_CACHE_DECISIONES) cacheDecisiones.clear()
            cacheDecisiones[h] = resultado
        }
        return resultado
    }

    private fun decidir(h: String): Boolean {
        if (esProtegidoNormalizado(h)) return false
        if (coincide(h, blanca)) return false
        if (coincide(h, negra)) return true
        if (coincide(h, excepciones)) return false
        return coincide(h, dominios)
    }

    fun enBlanca(host: String): Boolean {
        val h = normalizarHost(host)
        return h.isNotEmpty() && coincide(h, blanca)
    }

    fun esProtegido(host: String): Boolean {
        val h = normalizarHost(host)
        return h.isNotEmpty() && esProtegidoNormalizado(h)
    }

    private fun esProtegidoNormalizado(h: String): Boolean {
        if (h == "google" || h.startsWith("google.") || h.contains(".google.")) return true
        if (dominiosProtegidos.contains(h)) return true
        var punto = h.indexOf('.')
        while (punto >= 0) {
            if (dominiosProtegidos.contains(h.substring(punto + 1))) return true
            punto = h.indexOf('.', punto + 1)
        }
        return false
    }

    fun enNegra(host: String): Boolean {
        val h = normalizarHost(host)
        return h.isNotEmpty() && coincide(h, negra)
    }

    fun coincide(host: String): Boolean {
        val h = normalizarHost(host)
        return h.isNotEmpty() && coincide(h, dominios)
    }

    private fun normalizarHost(host: String): String =
        host.trim().lowercase().trimEnd('.')

    private fun coincide(host: String, conjunto: Set<String>): Boolean {
        if (conjunto.isEmpty()) return false
        if (conjunto.contains(host)) return true
        var punto = host.indexOf('.')
        while (punto >= 0) {
            val sufijo = host.substring(punto + 1)
            if (conjunto.contains(sufijo)) return true
            punto = host.indexOf('.', punto + 1)
        }
        return false
    }

    private fun anadirLinea(
        lineaOriginal: String,
        destino: MutableSet<String>,
        permitidos: MutableSet<String>
    ) {
        var linea = lineaOriginal.trim()
        if (linea.isEmpty()) return
        if (linea.startsWith("!") || linea.startsWith("#")) return
        if (linea.contains("##") || linea.contains("#@#") || linea.contains("#?#")) return
        if (linea.startsWith("/") && linea.endsWith("/")) return

        if (linea.startsWith("@@")) {
            val dominio = extraerDominioRegla(linea.removePrefix("@@"), true)
            if (dominio != null) anadirDominio(dominio, permitidos)
            return
        }
        if (linea.startsWith("||")) {
            val dominio = extraerDominioRegla(linea.removePrefix("||"), false)
            if (dominio != null) anadirDominio(dominio, destino)
            return
        }
        if (linea.startsWith("|")) return

        val almohadilla = linea.indexOf('#')
        if (almohadilla >= 0) linea = linea.substring(0, almohadilla).trim()
        if (linea.isEmpty()) return

        val partes = linea.split(separador)
        if (partes.size >= 2 && esDireccionHosts(partes[0])) {
            for (i in 1 until partes.size) anadirDominio(partes[i], destino)
        } else if (partes.size == 1 && !partes[0].contains('$')) {
            anadirDominio(partes[0], destino)
        }
    }

    private fun extraerDominioRegla(regla: String, esExcepcion: Boolean): String? {
        var texto = regla.trim()
        if (texto.isEmpty()) return null
        val finHost = texto.indexOf('^')
        if (finHost >= 0) {
            val resto = texto.substring(finHost + 1)
            if (resto.isNotEmpty()) {
                if (!esExcepcion || !resto.startsWith("$")) return null
            }
            texto = texto.substring(0, finHost)
        }
        val modificador = texto.indexOf('$')
        if (modificador >= 0) texto = texto.substring(0, modificador)
        if (texto.contains('/')) return null
        return texto
    }

    private fun anadirDominio(origen: String, destino: MutableSet<String>) {
        var d = origen.trim().lowercase().trimEnd('.')
        if (d.startsWith("*.")) d = d.substring(2)
        if (d.startsWith(".")) d = d.substring(1)
        if (esDominio(d) && d != "localhost") destino.add(d)
    }

    private fun esDireccionHosts(texto: String): Boolean =
        texto == "0.0.0.0" || texto == "127.0.0.1" || texto == "::" || texto == "::1"

    private fun esDominio(texto: String): Boolean {
        if (texto.isEmpty() || texto.length > 253) return false
        if (!texto.contains('.')) return false
        if (texto.startsWith('.') || texto.endsWith('.') || texto.contains("..")) return false
        for (c in texto) {
            val valido = c in 'a'..'z' || c in '0'..'9' || c == '.' || c == '-' || c == '_'
            if (!valido) return false
        }
        return true
    }

    fun generarHosts(contexto: Context): File {
        val archivo = File(contexto.filesDir, "hosts_blorek")
        val listaBlanca = blanca
        val listaExcepciones = excepciones
        archivo.bufferedWriter().use { escritor ->
            escritor.write("# Blorek\n")
            escritor.write("127.0.0.1 localhost\n")
            escritor.write("::1 localhost\n")
            val vistos = HashSet<String>()
            for (d in dominios) {
                if (esProtegido(d)) continue
                if (listaBlanca.isNotEmpty() && coincide(d, listaBlanca)) continue
                if (!enNegra(d) && listaExcepciones.isNotEmpty() && coincide(d, listaExcepciones)) continue
                if (vistos.add(d)) escritor.write("0.0.0.0 $d\n")
            }
            for (d in negra) {
                if (esProtegido(d)) continue
                if (listaBlanca.isNotEmpty() && coincide(d, listaBlanca)) continue
                if (vistos.add(d)) escritor.write("0.0.0.0 $d\n")
            }
        }
        return archivo
    }
}
