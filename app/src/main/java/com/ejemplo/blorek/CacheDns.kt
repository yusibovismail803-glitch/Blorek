package com.ejemplo.blorek

import android.content.Context
import android.util.Base64
import android.util.Log
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

object CacheDns {

    private const val ETIQUETA = "BlorekCache"
    private const val PREFS_CACHE = "blorek_cache"
    private const val CLAVE_TTL = "cache_ttl"
    private const val CLAVE_MAX = "cache_max"
    private const val CLAVE_HITS = "cache_hits"
    private const val CLAVE_MISSES = "cache_misses"

    private val cache = ConcurrentHashMap<String, EntradaCache>()
    @Volatile private var ttlSegundos: Int = 300
    @Volatile private var maxEntradas: Int = 1000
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
        hits.set(prefs.getLong(CLAVE_HITS, 0))
        misses.set(prefs.getLong(CLAVE_MISSES, 0))
        cargarCache(contexto)
        Log.i(ETIQUETA, "Caché DNS: TTL=${ttlSegundos}s, max=$maxEntradas, ${cache.size} entradas")
    }

    private fun cargarCache(contexto: Context) {
        val prefs = contexto.getSharedPreferences(PREFS_CACHE, Context.MODE_PRIVATE)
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

    fun guardarCache(contexto: Context) {
        val prefs = contexto.getSharedPreferences(PREFS_CACHE, Context.MODE_PRIVATE)
        val edit = prefs.edit().clear()
        val claves = mutableSetOf<String>()
        val ahora = System.currentTimeMillis()
        for ((clave, entrada) in cache) {
            if (entrada.expiracion <= ahora) continue
            val datos = entrada.expiracion.toString() + "|" +
                Base64.encodeToString(entrada.respuesta, Base64.NO_WRAP) + "|" +
                entrada.tipo
            edit.putString(clave, datos)
            claves.add(clave)
        }
        edit.putStringSet("cache_keys", claves)
        edit.putLong(CLAVE_HITS, hits.get())
        edit.putLong(CLAVE_MISSES, misses.get())
        edit.apply()
    }

    fun clave(dominio: String, tipo: Int): String =
        dominio.trim().lowercase().trimEnd('.') + "|" + tipo

    fun obtener(clave: String): ByteArray? {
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
        val copia = respuesta.copyOf()
        if (copia.size >= 2) PaqueteRed.escribirU16(copia, 0, id)
        return copia
    }

    fun setTtl(segundos: Int) {
        ttlSegundos = segundos.coerceIn(30, 86400)
    }

    fun setMaxEntradas(max: Int) {
        maxEntradas = max.coerceIn(100, 10000)
    }

    fun estadisticas(): Pair<Long, Long> = Pair(hits.get(), misses.get())

    fun limpiar() {
        cache.clear()
        hits.set(0)
        misses.set(0)
    }

    fun tamano(): Int = cache.size
}
