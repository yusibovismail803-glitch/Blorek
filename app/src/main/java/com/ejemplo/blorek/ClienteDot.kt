package com.ejemplo.blorek

import android.net.Network
import android.net.VpnService
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.ArrayDeque
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket

object ClienteDot {

    data class Proveedor(
        val id: String,
        val nombre: String,
        val host: String,
        val ips: List<String>
    )

    val PROVEEDORES: List<Proveedor> = listOf(
        Proveedor(
            "adguard",
            "AdGuard DNS",
            "dns.adguard-dns.com",
            listOf("94.140.14.14", "94.140.15.15")
        ),
        Proveedor(
            "cloudflare",
            "Cloudflare",
            "cloudflare-dns.com",
            listOf("1.1.1.1", "1.0.0.1")
        ),
        Proveedor(
            "quad9",
            "Quad9",
            "dns.quad9.net",
            listOf("9.9.9.9", "149.112.112.112")
        ),
        Proveedor(
            "google",
            "8.8.8.8",
            "dns.google",
            listOf("8.8.8.8", "8.8.4.4")
        ),
        Proveedor(
            "nextdns",
            "NextDNS",
            "dns.nextdns.io",
            listOf("45.90.28.0", "45.90.30.0")
        )
    )

    private const val PUERTO_DOT = 853
    private const val TIEMPO_CONEXION_MS = 2500
    private const val TIEMPO_LECTURA_MS = 3500
    private const val MAX_CONEXIONES = 4

    private class Conexion(
        val socket: SSLSocket,
        val salida: OutputStream,
        val entrada: InputStream
    )

    private val contexto: SSLContext by lazy {
        SSLContext.getInstance("TLS").apply { init(null, null, null) }
    }
    private val candado = Any()
    private val disponibles = ArrayDeque<Conexion>()
    private var proveedorActual: String? = null
    private var redActual: Network? = null

    fun proveedor(id: String): Proveedor =
        PROVEEDORES.firstOrNull { it.id == id } ?: PROVEEDORES[0]

    fun consultar(
        servicio: VpnService,
        red: Network?,
        proveedor: Proveedor,
        consulta: ByteArray
    ): ByteArray? {
        for (ip in proveedor.ips) {
            val reutilizada = tomarConexion(proveedor, red)
            if (reutilizada != null) {
                try {
                    val respuesta = intercambiar(reutilizada, consulta)
                    devolverConexion(reutilizada, proveedor, red)
                    return respuesta
                } catch (e: Exception) {
                    cerrarConexion(reutilizada)
                }
            }

            val nueva = crearConexion(servicio, red, proveedor, ip) ?: continue
            try {
                val respuesta = intercambiar(nueva, consulta)
                devolverConexion(nueva, proveedor, red)
                return respuesta
            } catch (e: Exception) {
                cerrarConexion(nueva)
            }
        }
        return null
    }

    fun limpiar() {
        val aCerrar: List<Conexion>
        synchronized(candado) {
            aCerrar = ArrayList(disponibles)
            disponibles.clear()
            proveedorActual = null
            redActual = null
        }
        for (conexion in aCerrar) cerrarConexion(conexion)
    }

    private fun tomarConexion(proveedor: Proveedor, red: Network?): Conexion? {
        var aCerrar: List<Conexion>? = null
        var resultado: Conexion? = null
        synchronized(candado) {
            if (proveedorActual != proveedor.id || redActual != red) {
                if (disponibles.isNotEmpty()) {
                    aCerrar = ArrayList(disponibles)
                    disponibles.clear()
                }
                proveedorActual = proveedor.id
                redActual = red
            }
            while (disponibles.isNotEmpty()) {
                val conexion = disponibles.removeLast()
                if (!conexion.socket.isClosed) {
                    resultado = conexion
                    break
                }
            }
        }
        aCerrar?.forEach { cerrarConexion(it) }
        return resultado
    }

    private fun devolverConexion(conexion: Conexion, proveedor: Proveedor, red: Network?) {
        var cerrar = false
        synchronized(candado) {
            if (conexion.socket.isClosed ||
                proveedorActual != proveedor.id ||
                redActual != red ||
                disponibles.size >= MAX_CONEXIONES
            ) {
                cerrar = true
            } else {
                disponibles.addLast(conexion)
            }
        }
        if (cerrar) cerrarConexion(conexion)
    }

    private fun crearConexion(
        servicio: VpnService,
        red: Network?,
        proveedor: Proveedor,
        ip: String
    ): Conexion? {
        var bruto: Socket? = null
        var tls: SSLSocket? = null
        try {
            val socket = Socket()
            bruto = socket
            if (!servicio.protect(socket)) {
                socket.close()
                return null
            }
            try {
                red?.bindSocket(socket)
            } catch (e: Exception) {
                // Se usa la red por defecto.
            }
            socket.connect(InetSocketAddress(ip, PUERTO_DOT), TIEMPO_CONEXION_MS)

            tls = contexto.socketFactory
                .createSocket(socket, proveedor.host, PUERTO_DOT, true) as SSLSocket
            tls.useClientMode = true
            tls.soTimeout = TIEMPO_LECTURA_MS
            val parametros = tls.sslParameters
            parametros.endpointIdentificationAlgorithm = "HTTPS"
            tls.sslParameters = parametros
            tls.startHandshake()

            return Conexion(tls, tls.outputStream, tls.inputStream)
        } catch (e: Exception) {
            try {
                tls?.close()
            } catch (error: Exception) {
                // nada
            }
            if (tls == null) {
                try {
                    bruto?.close()
                } catch (error: Exception) {
                    // nada
                }
            }
            return null
        }
    }

    private fun intercambiar(conexion: Conexion, consulta: ByteArray): ByteArray {
        val mensaje = ByteArray(consulta.size + 2)
        mensaje[0] = ((consulta.size ushr 8) and 0xFF).toByte()
        mensaje[1] = (consulta.size and 0xFF).toByte()
        consulta.copyInto(mensaje, 2)
        conexion.salida.write(mensaje)
        conexion.salida.flush()

        val cabecera = ByteArray(2)
        leerTodo(conexion.entrada, cabecera)
        val largo = ((cabecera[0].toInt() and 0xFF) shl 8) or
            (cabecera[1].toInt() and 0xFF)
        if (largo <= 0) throw IOException("respuesta DNS vacía")
        val respuesta = ByteArray(largo)
        leerTodo(conexion.entrada, respuesta)
        return respuesta
    }

    private fun cerrarConexion(conexion: Conexion) {
        try {
            conexion.socket.close()
        } catch (e: Exception) {
            // nada
        }
    }

    private fun leerTodo(entrada: InputStream, destino: ByteArray) {
        var leidos = 0
        while (leidos < destino.size) {
            val n = entrada.read(destino, leidos, destino.size - leidos)
            if (n < 0) throw IOException("fin de flujo")
            leidos += n
        }
    }
}
