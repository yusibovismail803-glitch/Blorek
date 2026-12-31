package com.ejemplo.blorek

import android.util.Log

object NucleoCpp {

    private const val ETIQUETA = "BlorekCpp"
    private const val BIBLIOTECA = "blorek_cpp"

    @Volatile private var activo = true

    private val cargada: Boolean by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        try {
            System.loadLibrary(BIBLIOTECA)
            true
        } catch (t: Throwable) {
            Log.w(ETIQUETA, "No se pudo cargar lib$BIBLIOTECA; se usará el respaldo", t)
            false
        }
    }

    fun disponible(): Boolean = activo && cargada

    private fun fallo(t: Throwable) {
        if (activo) {
            activo = false
            Log.w(ETIQUETA, "Fallo en el núcleo C++; se usará el respaldo", t)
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

    private fun u16(datos: ByteArray, pos: Int): Int =
        ((datos[pos].toInt() and 0xFF) shl 8) or (datos[pos + 1].toInt() and 0xFF)

    private fun i32(datos: ByteArray, pos: Int): Int =
        ((datos[pos].toInt() and 0xFF) shl 24) or
            ((datos[pos + 1].toInt() and 0xFF) shl 16) or
            ((datos[pos + 2].toInt() and 0xFF) shl 8) or
            (datos[pos + 3].toInt() and 0xFF)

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
}
