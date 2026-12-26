package com.ejemplo.blorek

import android.content.Context
import android.util.Base64
import android.util.Log
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

object CacheDns {

    private const val ETIQUETA = "BlorekCache"
    private const val PREFS_CACHE = "blorek_cache"
    private const val CLAVE_TTL = "cache_ttl"
    private const val CLAVE_MAX = "cache_max"
    private const val CLAVE_HITS = "cache_hits"
    private const val CLAVE_MISSES = "cache_misses"
    private const val CLAVE_DATOS = "cache_serializado"
    private const val MAX_RESPUESTA = 1_048_576

    private val cache = ConcurrentHashMap<String, EntradaCache>()
    @Volatile private var ttlSegundos: Int = 300
    @Volatile private var maxEntradas: Int = 1000
    @Volatile private var usarNativo = false
    private val hits = AtomicLong(0)
    private val misses = AtomicLong(0)

    data class EntradaCache(
        val respuesta: ByteArray,
        val expiracion: Long,
        val tipo: Int
    )

    fun inicializar(contexto: Context) {
        val prefs = contexto.getSharedPreferences(PREFS_CACHE, Context.MODE_PRIVATE)
        ttlSegundos = prefs.getInt(CLAVE_TTL, 300).coerceIn(30, 86400)
        maxEntradas = prefs.getInt(CLAVE_MAX, 1000).coerceIn(100, 10000)
        val hitsGuardados = prefs.getLong(CLAVE_HITS, 0)
        val missesGuardados = prefs.getLong(CLAVE_MISSES, 0)
        hits.set(hitsGuardados)
        misses.set(missesGuardados)
        cache.clear()
        cargarCache(contexto)
        val serializado = serializarCache(cache)
        if (NucleoRust.cacheInicializar(
                ttlSegundos,
                maxEntradas,
                hitsGuardados,
                missesGuardados,
                serializado
            )
        ) {
            usarNativo = true
            cache.clear()
        } else {
            usarNativo = false
        }
        Log.i(ETIQUETA, "Caché DNS: TTL=${ttlSegundos}s, max=$maxEntradas, ${tamano()} entradas")
    }

    private fun cargarCache(contexto: Context) {
        val prefs = contexto.getSharedPreferences(PREFS_CACHE, Context.MODE_PRIVATE)
        val guardado = prefs.getString(CLAVE_DATOS, null)
        if (!guardado.isNullOrEmpty()) {
            try {
                val datos = Base64.decode(guardado, Base64.DEFAULT)
                if (deserializarCache(datos)) return
            } catch (e: Exception) {
                // Probar con el formato antiguo.
            }
        }

        val claves = prefs.getStringSet("cache_keys", emptySet()) ?: emptySet()
        val ahora = System.currentTimeMillis()
        for (clave in claves) {
            val datos = prefs.getString(clave, null) ?: continue
            try {
                val partes = datos.split("|")
                if (partes.size != 3) continue
                val expiracion = partes[0].toLong()
                if (expiracion <= ahora) continue
                val respuesta = Base64.decode(partes[1], Base64.DEFAULT)
                val tipo = partes[2].toInt()
                cache[clave] = EntradaCache(respuesta, expiracion, tipo)
            } catch (e: Exception) {
                // Ignorar entradas corruptas.
            }
        }
    }

    private fun deserializarCache(datos: ByteArray): Boolean {
        if (datos.isEmpty()) return false
        val buf = ByteBuffer.wrap(datos)
        if (buf.remaining() < 4) return false
        val cantidad = buf.int
        if (cantidad < 0 || cantidad > datos.size / 18 + 1) return false
        val cargadas = HashMap<String, EntradaCache>(cantidad.coerceAtMost(1024))
        val ahora = System.currentTimeMillis()
        for (i in 0 until cantidad) {
            if (buf.remaining() < 4) return false
            val largoClave = buf.int
            if (largoClave < 0 || largoClave > 1024 || largoClave > buf.remaining()) return false
            val claveBytes = ByteArray(largoClave)
            buf.get(claveBytes)
            val clave = String(claveBytes, Charsets.UTF_8)
            if (buf.remaining() < 16) return false
            val tipo = buf.int
            val expiracion = buf.long
            val largoRespuesta = buf.int
            if (largoRespuesta < 0 || largoRespuesta > MAX_RESPUESTA ||
                largoRespuesta > buf.remaining()
            ) {
                return false
            }
            val respuesta = ByteArray(largoRespuesta)
            buf.get(respuesta)
            if (expiracion > ahora) {
                cargadas[clave] = EntradaCache(respuesta, expiracion, tipo)
            }
        }
        if (buf.hasRemaining()) return false
        cache.clear()
        cache.putAll(cargadas)
        return true
    }

    private fun serializarCache(origen: Map<String, EntradaCache>): ByteArray {
        val ahora = System.currentTimeMillis()
        val preparadas = ArrayList<Pair<ByteArray, EntradaCache>>(origen.size)
        for ((clave, entrada) in origen) {
            if (entrada.expiracion <= ahora) continue
            if (entrada.respuesta.size > MAX_RESPUESTA) continue
            val claveBytes = clave.toByteArray(Charsets.UTF_8)
            if (claveBytes.size > 1024) continue
            preparadas.add(Pair(claveBytes, entrada))
        }
        var total = 4
        for ((claveBytes, entrada) in preparadas) {
            total += 4 + claveBytes.size + 4 + 8 + 4 + entrada.respuesta.size
        }
        val buf = ByteBuffer.allocate(total)
        buf.putInt(preparadas.size)
        for ((claveBytes, entrada) in preparadas) {
            buf.putInt(claveBytes.size)
            buf.put(claveBytes)
            buf.putInt(entrada.tipo)
            buf.putLong(entrada.expiracion)
            buf.putInt(entrada.respuesta.size)
            buf.put(entrada.respuesta)
        }
        return buf.array()
    }

    fun guardarCache(contexto: Context) {
        val prefs = contexto.getSharedPreferences(PREFS_CACHE, Context.MODE_PRIVATE)
        var datos: ByteArray? = null
        var hitsActuales = hits.get()
        var missesActuales = misses.get()
        if (usarNativo) {
            val exportado = NucleoRust.cacheExportar()
            val h = NucleoRust.cacheHits()
            val m = NucleoRust.cacheMisses()
            if (exportado.ok && exportado.valor != null && h != null && m != null) {
                datos = exportado.valor
                hitsActuales = h
                missesActuales = m
            } else {
                usarNativo = false
            }
        }
        val salida = datos ?: serializarCache(cache)
        val edit = prefs.edit().clear()
        edit.putString(CLAVE_DATOS, Base64.encodeToString(salida, Base64.NO_WRAP))
        edit.putLong(CLAVE_HITS, hitsActuales)
        edit.putLong(CLAVE_MISSES, missesActuales)
        edit.putInt(CLAVE_TTL, ttlSegundos)
        edit.putInt(CLAVE_MAX, maxEntradas)
        edit.apply()
    }

    fun clave(dominio: String, tipo: Int): String =
        dominio.trim().lowercase().trimEnd('.') + "|" + tipo

    fun obtener(clave: String): ByteArray? {
        if (usarNativo) {
            val resultado = NucleoRust.cacheObtener(clave)
            if (resultado.ok) return resultado.valor
            usarNativo = false
        }
        val entrada = cache[clave]
        if (entrada == null) {
            misses.incrementAndGet()
            return null
        }
        if (entrada.expiracion <= System.currentTimeMillis()) {
            cache.remove(clave)
            misses.incrementAndGet()
            return null
        }
        hits.incrementAndGet()
        return entrada.respuesta
    }

    fun guardar(clave: String, respuesta: ByteArray, tipo: Int, ttl: Int = ttlSegundos) {
        if (respuesta.size < 12 || ttl <= 0) return
        if (usarNativo) {
            if (NucleoRust.cacheGuardar(clave, respuesta, tipo, ttl)) return
            usarNativo = false
        }
        if (cache.size >= maxEntradas) {
            val ahora = System.currentTimeMillis()
            cache.entries.removeIf { it.value.expiracion <= ahora }
            if (cache.size >= maxEntradas) {
                cache.entries.minByOrNull { it.value.expiracion }?.let { cache.remove(it.key) }
            }
        }
        val seguro = ttl.coerceIn(30, 86400)
        val expiracion = System.currentTimeMillis() + seguro * 1000L
        cache[clave] = EntradaCache(respuesta, expiracion, tipo)
    }

    fun conId(respuesta: ByteArray, id: Int): ByteArray {
        val nativa = NucleoRust.conId(respuesta, id)
        if (nativa != null) return nativa
        val copia = respuesta.copyOf()
        if (copia.size >= 2) PaqueteRed.escribirU16(copia, 0, id)
        return copia
    }

    fun setTtl(segundos: Int) {
        ttlSegundos = segundos.coerceIn(30, 86400)
        if (usarNativo && !NucleoRust.cacheConfigurar(ttlSegundos, maxEntradas)) {
            usarNativo = false
        }
    }

    fun setMaxEntradas(max: Int) {
        maxEntradas = max.coerceIn(100, 10000)
        if (usarNativo && !NucleoRust.cacheConfigurar(ttlSegundos, maxEntradas)) {
            usarNativo = false
        }
    }

    fun estadisticas(): Pair<Long, Long> {
        if (usarNativo) {
            val h = NucleoRust.cacheHits()
            val m = NucleoRust.cacheMisses()
            if (h != null && m != null) return Pair(h, m)
            usarNativo = false
        }
        return Pair(hits.get(), misses.get())
    }

    fun limpiar() {
        if (usarNativo) {
            if (NucleoRust.cacheLimpiar()) {
                cache.clear()
                hits.set(0)
                misses.set(0)
                return
            }
            usarNativo = false
        }
        cache.clear()
        hits.set(0)
        misses.set(0)
    }

    fun tamano(): Int {
        if (usarNativo) {
            val nativo = NucleoRust.cacheTamano()
            if (nativo != null) return nativo
            usarNativo = false
        }
        return cache.size
    }
}
