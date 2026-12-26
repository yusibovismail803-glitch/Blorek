package com.ejemplo.blorek

import android.content.Context
import android.util.Log
import java.net.InetAddress

object BloqueadorIp {

    private const val ETIQUETA = "BlorekIp"

    @Volatile
    private var rangos: List<Cidr> = emptyList()
    @Volatile
    private var nativoListo = false

    data class Cidr(
        val red: ByteArray,
        val prefijo: Int,
        val nombre: String
    ) {
        val esIpv6: Boolean get() = red.size == 16
    }

    fun inicializar(contexto: Context) {
        val lista = ArrayList<Cidr>()
        try {
            contexto.assets.open("ip_blocklist.txt").bufferedReader().useLines { lineas ->
                lineas.forEach { linea ->
                    lista.addAll(parsearLinea(linea))
                }
            }
        } catch (e: Exception) {
            Log.w(ETIQUETA, "No se pudo cargar ip_blocklist.txt", e)
        }
        val cargados = lista.distinctBy { it.red.contentToString() + "/" + it.prefijo }
        rangos = cargados
        nativoListo = NucleoRust.cargarRangosIp(serializarRangos(cargados))
        Log.i(ETIQUETA, "Cargados ${cargados.size} rangos IP")
    }

    fun rutas(): List<Cidr> =
        rangos.filter { it.prefijo > 0 }

    fun coincidir(ipDestino: ByteArray?): Boolean {
        if (ipDestino == null) return false
        return coincidir(ipDestino, 0, ipDestino.size)
    }

    fun coincidir(ipDestino: ByteArray, inicio: Int, longitud: Int): Boolean {
        if (inicio < 0 || longitud <= 0 || inicio.toLong() + longitud > ipDestino.size) return false
        if (nativoListo) {
            val nativo = NucleoRust.coincidirIp(ipDestino, inicio, longitud)
            if (nativo != null) return nativo
            nativoListo = false
        }
        val lista = rangos
        for (rango in lista) {
            if (rango.red.size != longitud) continue
            if (coincidePrefijo(ipDestino, inicio, rango.red, rango.prefijo)) return true
        }
        return false
    }

    private fun serializarRangos(lista: List<Cidr>): ByteArray {
        val validos = lista.filter { it.red.size == 4 || it.red.size == 16 }
        var total = 0
        for (rango in validos) total += 2 + rango.red.size
        val salida = ByteArray(total)
        var pos = 0
        for (rango in validos) {
            salida[pos++] = rango.red.size.toByte()
            rango.red.copyInto(salida, pos)
            pos += rango.red.size
            salida[pos++] = rango.prefijo.toByte()
        }
        return salida
    }

    private fun coincidePrefijo(ip: ByteArray, inicio: Int, red: ByteArray, prefijo: Int): Boolean {
        val bytesCompletos = prefijo / 8
        for (i in 0 until bytesCompletos) {
            if (ip[inicio + i] != red[i]) return false
        }
        val bitsRestantes = prefijo % 8
        if (bitsRestantes == 0) return true
        if (bytesCompletos >= red.size) return true
        val mascara = (0xFF shl (8 - bitsRestantes)) and 0xFF
        return (ip[inicio + bytesCompletos].toInt() and mascara) ==
            (red[bytesCompletos].toInt() and mascara)
    }

    private fun parsearLinea(lineaOriginal: String): List<Cidr> {
        var linea = lineaOriginal.trim()
        val comentario = linea.indexOf('#')
        if (comentario >= 0) linea = linea.substring(0, comentario).trim()
        if (linea.isEmpty()) return emptyList()

        val partes = linea.split(Regex("\\s+"))
        if (partes.isEmpty()) return emptyList()

        val primero = partes[0]
        val nombreSimple = if (partes.size > 1) partes.drop(1).joinToString(" ") else "IP"

        if (primero.contains('/')) {
            val cidr = parsearCidr(primero, nombreSimple)
            return if (cidr != null) listOf(cidr) else emptyList()
        }

        val inicio = parsearIp(primero)
        if (inicio == null) return emptyList()

        if (partes.size >= 2) {
            val fin = parsearIp(partes[1])
            if (fin != null) {
                val nombreRango = if (partes.size > 2) partes.drop(2).joinToString(" ") else "IP"
                return rangoACidrs(inicio, fin, nombreRango)
            }
        }

        val maximo = if (inicio.size == 4) 32 else 128
        return listOf(enmascarar(inicio, maximo, nombreSimple))
    }

    private fun parsearCidr(texto: String, nombre: String): Cidr? {
        val partes = texto.split('/')
        val ip = parsearIp(partes[0]) ?: return null
        val maximo = if (ip.size == 4) 32 else 128
        val prefijo = partes.getOrNull(1)?.toIntOrNull() ?: maximo
        if (prefijo !in 0..maximo) return null
        return enmascarar(ip, prefijo, nombre)
    }

    private fun enmascarar(ip: ByteArray, prefijo: Int, nombre: String): Cidr {
        val red = ip.copyOf()
        for (i in red.indices) {
            val bitsAntes = i * 8
            when {
                bitsAntes >= prefijo -> red[i] = 0
                bitsAntes + 8 <= prefijo -> Unit
                else -> {
                    val bits = prefijo - bitsAntes
                    val mascara = (0xFF shl (8 - bits)) and 0xFF
                    red[i] = (red[i].toInt() and mascara).toByte()
                }
            }
        }
        return Cidr(red, prefijo, nombre)
    }

    private fun parsearIp(texto: String): ByteArray? {
        val limpio = texto.trim()
        if (limpio.isEmpty()) return null
        val esIpv6 = limpio.contains(':')
        val valido = if (esIpv6) {
            limpio.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }
        } else {
            val partes = limpio.split('.')
            partes.size == 4 && partes.all { parte ->
                val numero = parte.toIntOrNull()
                parte.isNotEmpty() && parte.all { it.isDigit() } && numero != null && numero in 0..255
            }
        }
        if (!valido) return null
        return try {
            val bytes = InetAddress.getByName(limpio).address
            if ((esIpv6 && bytes.size == 16) || (!esIpv6 && bytes.size == 4)) bytes else null
        } catch (e: Exception) {
            null
        }
    }

    private fun rangoACidrs(inicio: ByteArray, fin: ByteArray, nombre: String): List<Cidr> {
        if (inicio.size != fin.size || inicio.size != 4) return emptyList()
        var desde = bytesALong(inicio)
        val hasta = bytesALong(fin)
        if (desde > hasta) return emptyList()
        val salida = ArrayList<Cidr>()
        while (desde <= hasta) {
            val alineados = if (desde == 0L) 32 else java.lang.Long.numberOfTrailingZeros(desde)
            val restantes = hasta - desde + 1
            val tamanoRestante = 63 - java.lang.Long.numberOfLeadingZeros(restantes)
            val tamano = minOf(alineados, tamanoRestante, 32)
            val prefijo = 32 - tamano
            salida.add(Cidr(longABytes(desde), prefijo, nombre))
            desde += 1L shl tamano
        }
        return salida
    }

    private fun bytesALong(bytes: ByteArray): Long {
        var valor = 0L
        for (b in bytes) valor = (valor shl 8) or (b.toLong() and 0xFF)
        return valor
    }

    private fun longABytes(valor: Long): ByteArray = byteArrayOf(
        ((valor ushr 24) and 0xFF).toByte(),
        ((valor ushr 16) and 0xFF).toByte(),
        ((valor ushr 8) and 0xFF).toByte(),
        (valor and 0xFF).toByte()
    )
}
