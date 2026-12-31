package com.ejemplo.blorek

import android.util.Log

object NucleoRust {

    private const val ETIQUETA = "BlorekRust"
    private const val BIBLIOTECA = "blorek_core"

    class Resultado<out T>(val ok: Boolean, val valor: T)

    @Volatile private var activo = true

    private val cargada: Boolean by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        try {
            System.loadLibrary(BIBLIOTECA)
            true
        } catch (t: Throwable) {
            Log.w(ETIQUETA, "No se pudo cargar lib$BIBLIOTECA; se usará Kotlin", t)
            false
        }
    }

    fun disponible(): Boolean = activo && cargada

    private fun fallo(t: Throwable) {
        if (activo) {
            activo = false
            Log.w(ETIQUETA, "Fallo en el núcleo nativo; se usará Kotlin", t)
        }
    }

    fun cargarDominios(dominios: Set<String>, excepciones: Set<String>): Boolean {
        if (!disponible()) return false
        return try {
            val ok = nativaCargarDominios(dominios.joinToString("\n"), excepciones.joinToString("\n"))
            if (!ok) fallo(IllegalStateException("nativaCargarDominios devolvió false"))
            ok
        } catch (t: Throwable) {
            fallo(t)
            false
        }
    }

    fun actualizarUsuario(blanca: Set<String>, negra: Set<String>): Boolean {
        if (!disponible()) return false
        return try {
            val ok = nativaActualizarUsuario(blanca.joinToString("\n"), negra.joinToString("\n"))
            if (!ok) fallo(IllegalStateException("nativaActualizarUsuario devolvió false"))
            ok
        } catch (t: Throwable) {
            fallo(t)
            false
        }
    }

    fun estaBloqueado(host: String): Boolean? {
        if (!disponible()) return null
        return try {
            nativaEstaBloqueado(host)
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    fun cacheInicializar(
        ttl: Int,
        max: Int,
        hits: Long,
        misses: Long,
        datos: ByteArray
    ): Boolean {
        if (!disponible()) return false
        return try {
            nativaCacheInicializar(ttl, max, hits, misses, datos)
        } catch (t: Throwable) {
            fallo(t)
            false
        }
    }

    fun cacheObtener(clave: String): Resultado<ByteArray?> {
        if (!disponible()) return Resultado(false, null)
        return try {
            Resultado(true, nativaCacheObtener(clave))
        } catch (t: Throwable) {
            fallo(t)
            Resultado(false, null)
        }
    }

    fun cacheGuardar(clave: String, respuesta: ByteArray, tipo: Int, ttl: Int): Boolean {
        if (!disponible()) return false
        return try {
            nativaCacheGuardar(clave, respuesta, tipo, ttl)
            true
        } catch (t: Throwable) {
            fallo(t)
            false
        }
    }

    fun cacheConfigurar(ttl: Int, max: Int): Boolean {
        if (!disponible()) return false
        return try {
            nativaCacheConfigurar(ttl, max)
            true
        } catch (t: Throwable) {
            fallo(t)
            false
        }
    }

    fun cacheExportar(): Resultado<ByteArray?> {
        if (!disponible()) return Resultado(false, null)
        return try {
            Resultado(true, nativaCacheExportar())
        } catch (t: Throwable) {
            fallo(t)
            Resultado(false, null)
        }
    }

    fun cacheHits(): Long? {
        if (!disponible()) return null
        return try {
            nativaCacheHits()
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    fun cacheMisses(): Long? {
        if (!disponible()) return null
        return try {
            nativaCacheMisses()
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    fun cacheLimpiar(): Boolean {
        if (!disponible()) return false
        return try {
            nativaCacheLimpiar()
            true
        } catch (t: Throwable) {
            fallo(t)
            false
        }
    }

    fun cacheTamano(): Int? {
        if (!disponible()) return null
        return try {
            nativaCacheTamano()
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    private external fun nativaCargarDominios(dominios: String, excepciones: String): Boolean
    private external fun nativaActualizarUsuario(blanca: String, negra: String): Boolean
    private external fun nativaEstaBloqueado(host: String): Boolean
    private external fun nativaCacheInicializar(
        ttl: Int,
        max: Int,
        hits: Long,
        misses: Long,
        datos: ByteArray
    ): Boolean
    private external fun nativaCacheObtener(clave: String): ByteArray?
    private external fun nativaCacheGuardar(clave: String, respuesta: ByteArray, tipo: Int, ttl: Int)
    private external fun nativaCacheConfigurar(ttl: Int, max: Int)
    private external fun nativaCacheExportar(): ByteArray?
    private external fun nativaCacheHits(): Long
    private external fun nativaCacheMisses(): Long
    private external fun nativaCacheLimpiar()
    private external fun nativaCacheTamano(): Int
}
