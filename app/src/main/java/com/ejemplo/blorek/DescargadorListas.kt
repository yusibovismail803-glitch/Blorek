package com.ejemplo.blorek

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object DescargadorListas {

    data class Fuente(
        val id: String,
        val nombreRes: Int,
        val descripcionRes: Int,
        val url: String,
        val activaPorDefecto: Boolean
    )

    val FUENTES: List<Fuente> = listOf(
        Fuente(
            "hagezi_pro",
            R.string.fuente_ads,
            R.string.fuente_ads_desc,
            "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/pro-onlydomains.txt",
            true
        ),
        Fuente(
            "hagezi_tif",
            R.string.fuente_malware,
            R.string.fuente_malware_desc,
            "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/tif.mini-onlydomains.txt",
            true
        ),
        Fuente(
            "hagezi_ultimate",
            R.string.fuente_ultimate,
            R.string.fuente_ultimate_desc,
            "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/ultimate-onlydomains.txt",
            false
        ),
        Fuente(
            "oisd",
            R.string.fuente_oisd,
            R.string.fuente_oisd_desc,
            "https://small.oisd.nl/domainswild",
            true
        ),
        Fuente(
            "adguard_dns",
            R.string.fuente_adguard,
            R.string.fuente_adguard_desc,
            "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt",
            true
        ),
        Fuente(
            "stevenblack",
            R.string.fuente_extra,
            R.string.fuente_extra_desc,
            "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
            false
        )
    )

    fun descargar(contexto: Context, url: String, destino: File): Long {
        destino.parentFile?.mkdirs()
        val carpeta = destino.absoluteFile.parentFile ?: destino.parentFile ?: File(".")
        val temporal = File(carpeta, destino.name + ".tmp." + System.nanoTime())
        val conexion = URL(url).openConnection() as HttpURLConnection
        conexion.connectTimeout = 20000
        conexion.readTimeout = 90000
        conexion.instanceFollowRedirects = true
        conexion.setRequestProperty("User-Agent", "Blorek/1.0 (Android)")
        conexion.setRequestProperty("Accept", "text/plain, */*")

        val prefs = Ajustes.prefs(contexto)
        val etag = prefs.getString("etag_${destino.name}", null)
        val lastMod = prefs.getString("lastmod_${destino.name}", null)
        etag?.let { conexion.setRequestProperty("If-None-Match", it) }
        lastMod?.let { conexion.setRequestProperty("If-Modified-Since", it) }

        try {
            val codigo = conexion.responseCode
            if (codigo == 304) {
                if (destino.isFile && destino.length() > 0L) {
                    Ajustes.marcarFuenteOk(contexto, destino.nameWithoutExtension)
                    return destino.length()
                }
                throw IOException("HTTP 304 sin archivo local")
            }
            if (codigo !in 200..299) throw IOException("HTTP $codigo")

            val edit = prefs.edit()
            conexion.getHeaderField("ETag")?.let { edit.putString("etag_${destino.name}", it) }
            conexion.getHeaderField("Last-Modified")?.let { edit.putString("lastmod_${destino.name}", it) }
            edit.apply()

            conexion.inputStream.use { entrada ->
                temporal.outputStream().use { salida ->
                    entrada.copyTo(salida)
                }
            }
            if (!temporal.isFile || temporal.length() == 0L) {
                throw IOException("Respuesta vacía")
            }
            if (destino.exists()) destino.delete()
            if (!temporal.renameTo(destino)) {
                temporal.copyTo(destino, overwrite = true)
                temporal.delete()
            }
            Ajustes.marcarFuenteOk(contexto, destino.nameWithoutExtension)
        } catch (e: Exception) {
            temporal.delete()
            Ajustes.marcarFuenteError(contexto, destino.nameWithoutExtension, e.message ?: e.javaClass.simpleName)
            throw e
        } finally {
            conexion.disconnect()
        }
        return destino.length()
    }
}
