package com.ejemplo.blorek

import android.net.Network
import android.net.VpnService
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket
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

    private val contexto: SSLContext by lazy {
        SSLContext.getInstance("TLS").apply { init(null, null, null) }
    }

    fun proveedor(id: String): Proveedor =
        PROVEEDORES.firstOrNull { it.id == id } ?: PROVEEDORES[0]

    fun consultar(
        servicio: VpnService,
        red: Network?,
        proveedor: Proveedor,
        consulta: ByteArray
    ): ByteArray? {
        for (ip in proveedor.ips) {
            var bruto: Socket? = null
            var tls: SSLSocket? = null
            try {
                val socket = Socket()
                bruto = socket
                if (!servicio.protect(socket)) continue
                try {
                    red?.bindSocket(socket)
                } catch (e: Exception) {
                    // Se usa la red por defecto.
                }
                socket.connect(InetSocketAddress(ip, 853), 2500)

                tls = contexto.socketFactory
                    .createSocket(socket, proveedor.host, 853, true) as SSLSocket
                tls.useClientMode = true
                tls.soTimeout = 3500
                val parametros = tls.sslParameters
                parametros.endpointIdentificationAlgorithm = "HTTPS"
                tls.sslParameters = parametros
                tls.startHandshake()

                val salida = tls.outputStream
                salida.write((consulta.size shr 8) and 0xFF)
                salida.write(consulta.size and 0xFF)
                salida.write(consulta)
                salida.flush()

                val entrada = tls.inputStream
                val cabecera = ByteArray(2)
                leerTodo(entrada, cabecera)
                val largo = ((cabecera[0].toInt() and 0xFF) shl 8) or
                    (cabecera[1].toInt() and 0xFF)
                if (largo <= 0) continue
                val respuesta = ByteArray(largo)
                leerTodo(entrada, respuesta)
                return respuesta
            } catch (e: Exception) {
                // Se prueba la siguiente IP del proveedor.
            } finally {
                try {
                    tls?.close()
                } catch (e: Exception) {
                    // nada
                }
                if (tls == null) {
                    try {
                        bruto?.close()
                    } catch (e: Exception) {
                        // nada
                    }
                }
            }
        }
        return null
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
