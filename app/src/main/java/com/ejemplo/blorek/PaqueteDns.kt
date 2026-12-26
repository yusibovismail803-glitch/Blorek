package com.ejemplo.blorek

object PaqueteDns {

    data class Consulta(
        val id: Int,
        val flags: Int,
        val dominio: String,
        val tipo: Int,
        val clase: Int,
        val pregunta: ByteArray
    )

    fun leerConsulta(datos: ByteArray): Consulta? {
        val nativo = NucleoRust.leerConsulta(datos)
        if (nativo != null) return nativo
        if (NucleoRust.disponible()) return null
        return leerConsultaKotlin(datos)
    }

    private fun leerConsultaKotlin(datos: ByteArray): Consulta? {
        if (datos.size < 12) return null
        val id = PaqueteRed.u16(datos, 0)
        val flags = PaqueteRed.u16(datos, 2)
        if ((flags and 0x8000) != 0) return null
        val preguntas = PaqueteRed.u16(datos, 4)
        if (preguntas < 1) return null

        var pos = 12
        val nombre = StringBuilder()
        var partes = 0
        while (pos < datos.size && partes < 128) {
            val largo = datos[pos].toInt() and 0xFF
            if (largo == 0) {
                pos += 1
                break
            }
            if ((largo and 0xC0) == 0xC0) {
                if (pos + 1 >= datos.size) return null
                pos += 2
                break
            }
            if (largo > 63 || pos + 1 + largo > datos.size) return null
            if (nombre.isNotEmpty()) nombre.append('.')
            nombre.append(String(datos, pos + 1, largo, Charsets.ISO_8859_1))
            pos += 1 + largo
            partes++
        }

        if (pos + 4 > datos.size) return null
        val tipo = PaqueteRed.u16(datos, pos)
        val clase = PaqueteRed.u16(datos, pos + 2)
        pos += 4
        if (nombre.isEmpty()) return null

        val pregunta = datos.copyOfRange(12, pos)
        return Consulta(id, flags, nombre.toString(), tipo, clase, pregunta)
    }

    fun respuestaBloqueada(consulta: Consulta): ByteArray =
        NucleoRust.respuestaBloqueada(consulta) ?: respuestaBloqueadaKotlin(consulta)

    private fun respuestaBloqueadaKotlin(consulta: Consulta): ByteArray {
        val tipo = consulta.tipo
        val conIp = tipo == 1 || tipo == 28
        val longitudIp = when (tipo) {
            1 -> 4
            28 -> 16
            else -> 0
        }
        val tamano = 12 + consulta.pregunta.size + if (conIp) 12 + longitudIp else 0
        val salida = ByteArray(tamano)

        PaqueteRed.escribirU16(salida, 0, consulta.id)
        val rcode = if (conIp) 0 else 3
        val flags = 0x8000 or (consulta.flags and 0x0100) or 0x0080 or rcode
        PaqueteRed.escribirU16(salida, 2, flags)
        PaqueteRed.escribirU16(salida, 4, 1)
        PaqueteRed.escribirU16(salida, 6, if (conIp) 1 else 0)
        PaqueteRed.escribirU16(salida, 8, 0)
        PaqueteRed.escribirU16(salida, 10, 0)
        consulta.pregunta.copyInto(salida, 12)

        if (conIp) {
            var p = 12 + consulta.pregunta.size
            salida[p] = 0xC0.toByte()
            salida[p + 1] = 0x0C
            p += 2
            PaqueteRed.escribirU16(salida, p, tipo)
            p += 2
            PaqueteRed.escribirU16(salida, p, consulta.clase)
            p += 2
            salida[p] = 0
            salida[p + 1] = 0
            salida[p + 2] = 0
            salida[p + 3] = 30
            p += 4
            PaqueteRed.escribirU16(salida, p, longitudIp)
        }
        return salida
    }

    fun respuestaTruncada(respuesta: ByteArray): Boolean =
        NucleoRust.respuestaTruncada(respuesta) ?: respuestaTruncadaKotlin(respuesta)

    private fun respuestaTruncadaKotlin(respuesta: ByteArray): Boolean =
        respuesta.size >= 4 && (PaqueteRed.u16(respuesta, 2) and 0x0200) != 0

    fun ttlMinimo(respuesta: ByteArray): Int =
        NucleoRust.ttlMinimo(respuesta) ?: ttlMinimoKotlin(respuesta)

    private fun ttlMinimoKotlin(respuesta: ByteArray): Int {
        if (respuesta.size < 12) return 0
        val respuestas = PaqueteRed.u16(respuesta, 6)
        if (respuestas < 1) return 0
        val preguntas = PaqueteRed.u16(respuesta, 4)
        var pos = 12
        repeat(preguntas) {
            pos = saltarNombre(respuesta, pos) ?: return 0
            if (pos + 4 > respuesta.size) return 0
            pos += 4
        }
        var minimo = Int.MAX_VALUE
        repeat(respuestas) {
            pos = saltarNombre(respuesta, pos) ?: return 0
            if (pos + 10 > respuesta.size) return 0
            val tipo = PaqueteRed.u16(respuesta, pos)
            val ttl = leerU32(respuesta, pos + 4)
            val largo = PaqueteRed.u16(respuesta, pos + 8)
            pos += 10 + largo
            if (pos > respuesta.size) return 0
            if (tipo == 1 || tipo == 5 || tipo == 28) {
                if (ttl < minimo) minimo = ttl
            }
        }
        if (minimo == Int.MAX_VALUE) return 0
        return minimo.coerceIn(0, 86400)
    }

    private fun saltarNombre(datos: ByteArray, inicio: Int): Int? {
        var pos = inicio
        var saltos = 0
        while (pos < datos.size && saltos < 128) {
            val largo = datos[pos].toInt() and 0xFF
            if (largo == 0) return pos + 1
            if ((largo and 0xC0) == 0xC0) return pos + 2
            if (largo > 63 || pos + 1 + largo > datos.size) return null
            pos += 1 + largo
            saltos++
        }
        return null
    }

    private fun leerU32(datos: ByteArray, pos: Int): Int {
        if (pos + 4 > datos.size) return 0
        return ((datos[pos].toInt() and 0xFF) shl 24) or
            ((datos[pos + 1].toInt() and 0xFF) shl 16) or
            ((datos[pos + 2].toInt() and 0xFF) shl 8) or
            (datos[pos + 3].toInt() and 0xFF)
    }

    fun respuestaError(consulta: Consulta): ByteArray =
        NucleoRust.respuestaError(consulta) ?: respuestaErrorKotlin(consulta)

    private fun respuestaErrorKotlin(consulta: Consulta): ByteArray {
        val salida = ByteArray(12 + consulta.pregunta.size)
        PaqueteRed.escribirU16(salida, 0, consulta.id)
        val flags = 0x8000 or (consulta.flags and 0x0100) or 0x0080 or 2
        PaqueteRed.escribirU16(salida, 2, flags)
        PaqueteRed.escribirU16(salida, 4, 1)
        PaqueteRed.escribirU16(salida, 6, 0)
        PaqueteRed.escribirU16(salida, 8, 0)
        PaqueteRed.escribirU16(salida, 10, 0)
        consulta.pregunta.copyInto(salida, 12)
        return salida
    }
}
