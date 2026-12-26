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

    fun leerConsulta(datos: ByteArray): PaqueteDns.Consulta? {
        if (!disponible()) return null
        return try {
            val descriptor = nativaLeerConsulta(datos)
            if (descriptor == null) null else decodificarConsulta(descriptor, datos)
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    private fun decodificarConsulta(descriptor: ByteArray, datos: ByteArray): PaqueteDns.Consulta? {
        if (descriptor.size < 16) return null
        val id = u16(descriptor, 0)
        val flags = u16(descriptor, 2)
        val tipo = u16(descriptor, 4)
        val clase = u16(descriptor, 6)
        val largoPregunta = i32(descriptor, 8)
        val largoDominio = i32(descriptor, 12)
        if (largoPregunta < 0 || largoDominio <= 0) return null
        if (largoDominio > descriptor.size - 16) return null
        if (largoPregunta > datos.size - 12) return null
        val dominio = String(descriptor, 16, largoDominio, Charsets.ISO_8859_1)
        val pregunta = datos.copyOfRange(12, 12 + largoPregunta)
        return PaqueteDns.Consulta(id, flags, dominio, tipo, clase, pregunta)
    }

    fun respuestaBloqueada(consulta: PaqueteDns.Consulta): ByteArray? {
        if (!disponible()) return null
        return try {
            nativaRespuestaBloqueada(
                consulta.id,
                consulta.flags,
                consulta.tipo,
                consulta.clase,
                consulta.pregunta
            )
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    fun respuestaError(consulta: PaqueteDns.Consulta): ByteArray? {
        if (!disponible()) return null
        return try {
            nativaRespuestaError(consulta.id, consulta.flags, consulta.pregunta)
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    fun respuestaTruncada(respuesta: ByteArray): Boolean? {
        if (!disponible()) return null
        return try {
            nativaRespuestaTruncada(respuesta)
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    fun ttlMinimo(respuesta: ByteArray): Int? {
        if (!disponible()) return null
        return try {
            nativaTtlMinimo(respuesta)
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    fun conId(respuesta: ByteArray, id: Int): ByteArray? {
        if (!disponible()) return null
        return try {
            nativaConId(respuesta, id)
        } catch (t: Throwable) {
            fallo(t)
            null
        }
    }

    fun cargarRangosIp(datos: ByteArray): Boolean {
        if (!disponible()) return false
        return try {
            val ok = nativaCargarRangosIp(datos)
            if (!ok) fallo(IllegalStateException("nativaCargarRangosIp devolvió false"))
            ok
        } catch (t: Throwable) {
            fallo(t)
            false
        }
    }

    fun coincidirIp(paquete: ByteArray, inicio: Int, longitud: Int): Boolean? {
        if (!disponible()) return null
        return try {
            nativaCoincidirIp(paquete, inicio, longitud)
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

    private fun u16(datos: ByteArray, pos: Int): Int =
        ((datos[pos].toInt() and 0xFF) shl 8) or (datos[pos + 1].toInt() and 0xFF)

    private fun i32(datos: ByteArray, pos: Int): Int =
        ((datos[pos].toInt() and 0xFF) shl 24) or
            ((datos[pos + 1].toInt() and 0xFF) shl 16) or
            ((datos[pos + 2].toInt() and 0xFF) shl 8) or
            (datos[pos + 3].toInt() and 0xFF)

    private external fun nativaCargarDominios(dominios: String, excepciones: String): Boolean
    private external fun nativaActualizarUsuario(blanca: String, negra: String): Boolean
    private external fun nativaEstaBloqueado(host: String): Boolean
    private external fun nativaLeerConsulta(datos: ByteArray): ByteArray?
    private external fun nativaRespuestaBloqueada(
        id: Int,
        flags: Int,
        tipo: Int,
        clase: Int,
        pregunta: ByteArray
    ): ByteArray?

    private external fun nativaRespuestaError(id: Int, flags: Int, pregunta: ByteArray): ByteArray?
    private external fun nativaRespuestaTruncada(respuesta: ByteArray): Boolean
    private external fun nativaTtlMinimo(respuesta: ByteArray): Int
    private external fun nativaConId(respuesta: ByteArray, id: Int): ByteArray?
    private external fun nativaCargarRangosIp(datos: ByteArray): Boolean
    private external fun nativaCoincidirIp(paquete: ByteArray, inicio: Int, longitud: Int): Boolean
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
