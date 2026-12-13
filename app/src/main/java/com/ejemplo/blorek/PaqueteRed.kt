package com.ejemplo.blorek

object PaqueteRed {

    data class Udp(
        val origenIp: ByteArray,
        val destinoIp: ByteArray,
        val origenPuerto: Int,
        val destinoPuerto: Int,
        val datos: ByteArray
    )

    fun leerUdp(paquete: ByteArray, longitud: Int): Udp? {
        if (longitud < 20) return null
        val version = (paquete[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null
        val ihl = (paquete[0].toInt() and 0x0F) * 4
        if (ihl < 20 || longitud < ihl + 8) return null
        val protocolo = paquete[9].toInt() and 0xFF
        if (protocolo != 17) return null
        var total = u16(paquete, 2)
        if (total == 0 || total > longitud) total = longitud
        if (total < ihl + 8) return null

        val origenIp = paquete.copyOfRange(12, 16)
        val destinoIp = paquete.copyOfRange(16, 20)
        val origenPuerto = u16(paquete, ihl)
        val destinoPuerto = u16(paquete, ihl + 2)
        var longitudUdp = u16(paquete, ihl + 4)
        if (longitudUdp < 8) longitudUdp = total - ihl
        var longitudDatos = longitudUdp - 8
        val maximoDatos = total - ihl - 8
        if (longitudDatos > maximoDatos) longitudDatos = maximoDatos
        if (longitudDatos <= 0) return null
        val datos = paquete.copyOfRange(ihl + 8, ihl + 8 + longitudDatos)
        return Udp(origenIp, destinoIp, origenPuerto, destinoPuerto, datos)
    }

    fun leerUdpIpv6(paquete: ByteArray, longitud: Int): Udp? {
        if (longitud < 40) return null
        val version = (paquete[0].toInt() ushr 4) and 0x0F
        if (version != 6) return null
        val nextHeader = paquete[6].toInt() and 0xFF
        if (nextHeader != 17) return null // UDP
        val payloadLength = u16(paquete, 4)
        if (payloadLength < 8 || longitud < 40 + payloadLength) return null

        val origenIp = paquete.copyOfRange(8, 24)
        val destinoIp = paquete.copyOfRange(24, 40)
        val origenPuerto = u16(paquete, 40)
        val destinoPuerto = u16(paquete, 42)
        val longitudUdp = u16(paquete, 44)
        if (longitudUdp < 8) return null
        var longitudDatos = longitudUdp - 8
        val maximoDatos = payloadLength - 8
        if (longitudDatos > maximoDatos) longitudDatos = maximoDatos
        if (longitudDatos <= 0) return null
        val datos = paquete.copyOfRange(48, 48 + longitudDatos)
        return Udp(origenIp, destinoIp, origenPuerto, destinoPuerto, datos)
    }

    fun construirUdp(
        origenIp: ByteArray,
        destinoIp: ByteArray,
        origenPuerto: Int,
        destinoPuerto: Int,
        datos: ByteArray
    ): ByteArray {
        val esIpv6 = origenIp.size == 16
        if (esIpv6) {
            return construirUdpIpv6(origenIp, destinoIp, origenPuerto, destinoPuerto, datos)
        }
        val longitudUdp = 8 + datos.size
        val total = 20 + longitudUdp
        val salida = ByteArray(total)
        salida[0] = 0x45
        salida[1] = 0
        escribirU16(salida, 2, total)
        escribirU16(salida, 4, 0)
        salida[6] = 0x40
        salida[7] = 0
        salida[8] = 64
        salida[9] = 17
        origenIp.copyInto(salida, 12)
        destinoIp.copyInto(salida, 16)
        escribirU16(salida, 10, checksum(salida, 0, 20))

        escribirU16(salida, 20, origenPuerto)
        escribirU16(salida, 22, destinoPuerto)
        escribirU16(salida, 24, longitudUdp)
        escribirU16(salida, 26, 0)
        datos.copyInto(salida, 28)

        var suma = checksumUdp(origenIp, destinoIp, salida, 20, longitudUdp)
        if (suma == 0) suma = 0xFFFF
        escribirU16(salida, 26, suma)
        return salida
    }

    private fun construirUdpIpv6(
        origenIp: ByteArray,
        destinoIp: ByteArray,
        origenPuerto: Int,
        destinoPuerto: Int,
        datos: ByteArray
    ): ByteArray {
        val longitudUdp = 8 + datos.size
        val total = 40 + longitudUdp
        val salida = ByteArray(total)
        // IPv6 header
        salida[0] = 0x60 // version=6, traffic class=0, flow label=0
        salida[1] = 0
        salida[2] = 0
        salida[3] = 0
        escribirU16(salida, 4, longitudUdp) // payload length
        salida[6] = 17 // next header = UDP
        salida[7] = 64 // hop limit
        origenIp.copyInto(salida, 8)
        destinoIp.copyInto(salida, 24)
        // UDP header
        escribirU16(salida, 40, origenPuerto)
        escribirU16(salida, 42, destinoPuerto)
        escribirU16(salida, 44, longitudUdp)
        escribirU16(salida, 46, 0) // checksum placeholder
        datos.copyInto(salida, 48)

        var suma = checksumUdpIpv6(origenIp, destinoIp, salida, 40, longitudUdp)
        if (suma == 0) suma = 0xFFFF
        escribirU16(salida, 46, suma)
        return salida
    }

    private fun checksum(datos: ByteArray, inicio: Int, longitud: Int): Int {
        var suma = 0L
        var i = inicio
        val fin = inicio + longitud
        while (i + 1 < fin) {
            suma += (((datos[i].toInt() and 0xFF) shl 8) or (datos[i + 1].toInt() and 0xFF)).toLong()
            i += 2
        }
        if (i < fin) suma += ((datos[i].toInt() and 0xFF) shl 8).toLong()
        while ((suma shr 16) != 0L) suma = (suma and 0xFFFF) + (suma shr 16)
        return (suma.inv() and 0xFFFF).toInt()
    }

    private fun checksumUdp(
        origenIp: ByteArray,
        destinoIp: ByteArray,
        datos: ByteArray,
        inicio: Int,
        longitud: Int
    ): Int {
        var suma = 0L
        var i = 0
        while (i + 1 < origenIp.size) {
            suma += (((origenIp[i].toInt() and 0xFF) shl 8) or (origenIp[i + 1].toInt() and 0xFF)).toLong()
            i += 2
        }
        i = 0
        while (i + 1 < destinoIp.size) {
            suma += (((destinoIp[i].toInt() and 0xFF) shl 8) or (destinoIp[i + 1].toInt() and 0xFF)).toLong()
            i += 2
        }
        suma += 17L
        suma += longitud.toLong()

        i = inicio
        val fin = inicio + longitud
        while (i + 1 < fin) {
            suma += (((datos[i].toInt() and 0xFF) shl 8) or (datos[i + 1].toInt() and 0xFF)).toLong()
            i += 2
        }
        if (i < fin) suma += ((datos[i].toInt() and 0xFF) shl 8).toLong()

        while ((suma shr 16) != 0L) suma = (suma and 0xFFFF) + (suma shr 16)
        return (suma.inv() and 0xFFFF).toInt()
    }

    private fun checksumUdpIpv6(
        origenIp: ByteArray,
        destinoIp: ByteArray,
        datos: ByteArray,
        inicio: Int,
        longitud: Int
    ): Int {
        var suma = 0L
        // IPv6 pseudo-header
        for (i in 0 until 16 step 2) {
            suma += (((origenIp[i].toInt() and 0xFF) shl 8) or (origenIp[i + 1].toInt() and 0xFF)).toLong()
        }
        for (i in 0 until 16 step 2) {
            suma += (((destinoIp[i].toInt() and 0xFF) shl 8) or (destinoIp[i + 1].toInt() and 0xFF)).toLong()
        }
        suma += longitud.toLong()
        suma += 17L // next header = UDP

        // UDP header + data
        var i = inicio
        val fin = inicio + longitud
        while (i + 1 < fin) {
            suma += (((datos[i].toInt() and 0xFF) shl 8) or (datos[i + 1].toInt() and 0xFF)).toLong()
            i += 2
        }
        if (i < fin) suma += ((datos[i].toInt() and 0xFF) shl 8).toLong()

        while ((suma shr 16) != 0L) suma = (suma and 0xFFFF) + (suma shr 16)
        return (suma.inv() and 0xFFFF).toInt()
    }

    fun u16(datos: ByteArray, pos: Int): Int =
        ((datos[pos].toInt() and 0xFF) shl 8) or (datos[pos + 1].toInt() and 0xFF)

    fun escribirU16(datos: ByteArray, pos: Int, valor: Int) {
        datos[pos] = ((valor shr 8) and 0xFF).toByte()
        datos[pos + 1] = (valor and 0xFF).toByte()
    }
}
