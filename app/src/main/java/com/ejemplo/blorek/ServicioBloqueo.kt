package com.ejemplo.blorek

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class ServicioBloqueo : VpnService() {

    companion object {
        const val ACCION_INICIAR = "com.ejemplo.blorek.accion.INICIAR"
        const val ACCION_PARAR = "com.ejemplo.blorek.accion.PARAR"
        const val ACCION_RECARGAR = "com.ejemplo.blorek.accion.RECARGAR"

        private const val ETIQUETA = "Blorek"
        private const val IP_LOCAL = "10.101.0.2"
        private const val IP_DNS = "10.101.0.1"
        private const val IP_LOCAL_V6 = "fd00::2"
        private const val IP_DNS_V6 = "fd00::1"
        private const val PUERTO_DNS = 53
        private const val PUERTO_DOH = 443
        private const val PUERTO_DOT = 853
        private const val TIEMPO_DNS_MS = 2500
        private const val MAX_DNS = 65535

        private data class Endpoint(val ip: ByteArray, val esIpv6: Boolean)

        private val resolversConocidos = listOf(
            "1.1.1.1", "1.0.0.1",
            "8.8.8.8", "8.8.4.4",
            "9.9.9.9", "149.112.112.112",
            "45.90.28.0", "45.90.30.0",
            "94.140.14.14", "94.140.15.15",
            "208.67.222.222", "208.67.220.220",
            "185.222.222.222", "185.184.222.222",
            "2606:4700:4700::1111", "2606:4700:4700::1001",
            "2620:fe::fe", "2620:fe::9",
            "2001:4860:4860::8888", "2001:4860:4860::8844",
            "2a10:50c0::ad1:ff", "2a10:50c0::ad2:ff"
        )

        private val endpointsDoh: List<Endpoint> by lazy {
            resolversConocidos.mapNotNull { texto ->
                try {
                    val ip = InetAddress.getByName(texto).address
                    Endpoint(ip, ip.size == 16)
                } catch (e: Exception) {
                    null
                }
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Ajustes.contextoConIdioma(newBase))
    }

    @Volatile private var activo = false
    @Volatile private var solicitado = false
    @Volatile private var dotDisponible = true
    @Volatile private var dotConfig: String? = null
    private val candadoDot = Any()
    private var dotEnPrueba = false
    private var redFisica: Network? = null
    private var tun: ParcelFileDescriptor? = null
    private var hilo: Thread? = null
    private var ejecutor: ExecutorService? = null
    private var salida: FileOutputStream? = null
    private val candadoSalida = Any()
    private val manejador = Handler(Looper.getMainLooper())
    private val trabajador = Executors.newSingleThreadExecutor()
    private val dnsPool = Executors.newFixedThreadPool(4)
    private val descargas = Executors.newSingleThreadExecutor()
    private val cargas = Executors.newSingleThreadExecutor()
    @Volatile private var actualizandoListas = false

    @Volatile private var ipv6Habilitado = false
    @Volatile private var bloqueoIpHabilitado = true
    @Volatile private var bloqueoDoHabilitado = false
    @Volatile private var modoPorApp = false
    @Volatile private var appsFiltrar: Set<String> = emptySet()

    private val actualizador = object : Runnable {
        override fun run() {
            if (!activo) return
            actualizarNotificacion()
            manejador.postDelayed(this, 4000)
        }
    }

    private val autoActualizador = object : Runnable {
        override fun run() {
            if (!activo) return
            actualizarListasSiToca()
            val espera = Ajustes.intervaloActualizacionMs(this@ServicioBloqueo)
                .coerceAtLeast(6L * 60 * 60 * 1000)
            manejador.postDelayed(this, espera)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACCION_PARAR -> {
                detener(true)
                return START_NOT_STICKY
            }
            ACCION_RECARGAR -> {
                trabajador.execute {
                    CacheDns.guardarCache(this)
                    MotorBloqueo.recargarReglas(this)
                    MotorBloqueo.cargar(this, true)
                    BloqueadorIp.inicializar(this)
                    CacheDns.inicializar(this)
                    if (!activo) stopSelf()
                }
                return START_STICKY
            }
            else -> {
                solicitado = true
                cargarConfiguracion()
                mostrarNotificacionInicial()
                trabajador.execute { iniciar() }
            }
        }
        return START_STICKY
    }

    private fun cargarConfiguracion() {
        ipv6Habilitado = Ajustes.vpnIpv6(this)
        bloqueoIpHabilitado = Ajustes.ipBlocklist(this)
        bloqueoDoHabilitado = Ajustes.dohBlock(this)
        modoPorApp = Ajustes.modoPorApp(this)
        appsFiltrar = if (modoPorApp) Ajustes.appsFiltrar(this) else emptySet()
        BloqueadorIp.inicializar(this)
        CacheDns.inicializar(this)
        MotorBloqueo.recargarReglas(this)
    }

    private fun mostrarNotificacionInicial() {
        Notificaciones.crearCanal(this)
        Notificaciones.quitarApagada(this)
        try {
            startForeground(
                Notificaciones.ID_ACTIVA,
                Notificaciones.activa(this, getString(R.string.notif_stats, 0, 0))
            )
        } catch (e: Exception) {
            Log.w(ETIQUETA, "No se pudo mostrar la notificación", e)
        }
    }

    private fun iniciar() {
        if (activo || !solicitado) return

        if (!solicitado) return
        Estado.reiniciarContadores()
        dotDisponible = true
        dotConfig = null
        dotEnPrueba = false
        redFisica = try {
            getSystemService(ConnectivityManager::class.java)?.activeNetwork
        } catch (e: Exception) {
            null
        }

        val constructor = Builder()
            .setSession(ETIQUETA)
            .setMtu(1500)
            .setBlocking(true)
            .addAddress(IP_LOCAL, 24)
            .addDnsServer(IP_DNS)

        val rutas = HashSet<String>()
        agregarRuta(constructor, rutas, IP_DNS, 32)

        if (ipv6Habilitado) {
            try {
                constructor.addAddress(IP_LOCAL_V6, 64)
                constructor.addDnsServer(IP_DNS_V6)
                agregarRuta(constructor, rutas, IP_DNS_V6, 128)
            } catch (e: Exception) {
                Log.w(ETIQUETA, "IPv6 no soportado en este dispositivo", e)
            }
        }

        if (bloqueoIpHabilitado) {
            for (rango in BloqueadorIp.rutas()) {
                if (rango.red.size == 16 && !ipv6Habilitado) continue
                try {
                    agregarRuta(
                        constructor,
                        rutas,
                        InetAddress.getByAddress(rango.red),
                        rango.prefijo
                    )
                } catch (e: Exception) {
                    Log.w(ETIQUETA, "No se pudo añadir ruta ${rango.nombre}", e)
                }
            }
        }

        if (bloqueoDoHabilitado) {
            for (endpoint in endpointsDoh) {
                if (endpoint.esIpv6 && !ipv6Habilitado) continue
                try {
                    agregarRuta(
                        constructor,
                        rutas,
                        InetAddress.getByAddress(endpoint.ip),
                        if (endpoint.esIpv6) 128 else 32
                    )
                } catch (e: Exception) {
                    Log.w(ETIQUETA, "No se pudo añadir ruta DoH/DoT", e)
                }
            }
        }

        if (modoPorApp) {
            for (paquete in appsFiltrar) {
                if (paquete == packageName) continue
                try {
                    constructor.addAllowedApplication(paquete)
                } catch (e: Exception) {
                    Log.w(ETIQUETA, "App no disponible para filtro: $paquete", e)
                }
            }
        } else {
            try {
                constructor.addDisallowedApplication(packageName)
            } catch (e: Exception) {
                Log.w(ETIQUETA, "No se pudo excluir la propia app", e)
            }

            for (paquete in Ajustes.appsExcluidas(this)) {
                if (paquete == packageName) continue
                try {
                    constructor.addDisallowedApplication(paquete)
                } catch (e: Exception) {
                    Log.w(ETIQUETA, "App no disponible: $paquete", e)
                }
            }
        }

        val descriptor = try {
            constructor.establish()
        } catch (e: Exception) {
            Log.e(ETIQUETA, "establish() falló", e)
            null
        }
        if (descriptor == null) {
            Estado.ultimoError = getString(R.string.err_vpn)
            Estado.activo = false
            detener(false)
            return
        }

        if (!solicitado) {
            try {
                descriptor.close()
            } catch (e: Exception) {
                // nada
            }
            return
        }

        tun = descriptor
        try {
            val red = redFisica
            setUnderlyingNetworks(if (red != null) arrayOf(red) else null)
        } catch (e: Exception) {
            // nada
        }
        salida = FileOutputStream(descriptor.fileDescriptor)
        ejecutor = Executors.newFixedThreadPool(8)
        activo = true
        Estado.activo = true
        Estado.ultimoError = null
        Estado.modo = Ajustes.modo(this)

        hilo = Thread { bucle(descriptor) }.also {
            it.name = "blorek-dns"
            it.isDaemon = true
            it.start()
        }
        if (!MotorBloqueo.estaCargado()) {
            cargas.execute { MotorBloqueo.cargar(this) }
        }
        actualizarNotificacion()
        manejador.postDelayed(actualizador, 4000)
        manejador.postDelayed(autoActualizador, 60_000)
    }

    private fun actualizarListasSiToca() {
        if (actualizandoListas || !Ajustes.debeActualizarListas(this) || !esWifi()) return
        actualizandoListas = true
        descargas.execute {
            val carpeta = File(filesDir, "listas")
            carpeta.mkdirs()
            val prefs = Ajustes.prefs(this)
            var cargadas = 0
            for (fuente in DescargadorListas.FUENTES) {
                if (!prefs.getBoolean("fuente_" + fuente.id, fuente.activaPorDefecto)) continue
                try {
                    DescargadorListas.descargar(this, fuente.url, File(carpeta, fuente.id + ".txt"))
                    cargadas++
                } catch (e: Exception) {
                    Log.w(ETIQUETA, "Autoactualización falló: ${fuente.id}", e)
                }
            }
            if (cargadas > 0) {
                Ajustes.marcarListasActualizadas(this)
                MotorBloqueo.cargar(this, true)
            }
            actualizandoListas = false
        }
    }

    private fun esWifi(): Boolean {
        return try {
            val gestor = getSystemService(ConnectivityManager::class.java)
            val red = gestor?.activeNetwork
            val capacidades = if (red != null) gestor?.getNetworkCapabilities(red) else null
            capacidades?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
        } catch (e: Exception) {
            false
        }
    }

    private fun agregarRuta(
        constructor: Builder,
        vistas: MutableSet<String>,
        direccion: String,
        prefijo: Int
    ) {
        try {
            agregarRuta(constructor, vistas, InetAddress.getByName(direccion), prefijo)
        } catch (e: Exception) {
            Log.w(ETIQUETA, "No se pudo resolver $direccion", e)
        }
    }

    private fun agregarRuta(
        constructor: Builder,
        vistas: MutableSet<String>,
        direccion: InetAddress,
        prefijo: Int
    ) {
        if (prefijo <= 0) return
        val clave = direccion.hostAddress + "/" + prefijo
        if (!vistas.add(clave)) return
        constructor.addRoute(direccion, prefijo)
    }

    private fun notificacion(): android.app.Notification {
        val texto = getString(
            R.string.notif_stats,
            Estado.consultas.get(),
            Estado.bloqueadas.get()
        )
        return Notificaciones.activa(this, texto)
    }

    private fun actualizarNotificacion() {
        if (!activo) return
        try {
            getSystemService(NotificationManager::class.java)
                .notify(Notificaciones.ID_ACTIVA, notificacion())
        } catch (e: Exception) {
            // nada
        }
    }

    private fun bucle(descriptor: ParcelFileDescriptor) {
        val entrada = FileInputStream(descriptor.fileDescriptor)
        val buffer = ByteArray(32768)

        while (activo) {
            try {
                val leidos = entrada.read(buffer)
                if (leidos <= 0) {
                    if (!activo) break
                    Thread.sleep(10)
                    continue
                }
                procesarPaquete(buffer, leidos)
            } catch (e: InterruptedException) {
                break
            } catch (e: IOException) {
                if (activo) Log.w(ETIQUETA, "Error leyendo túnel", e)
                break
            } catch (e: Exception) {
                if (activo) Log.w(ETIQUETA, "Error en bucle VPN", e)
            }
        }

        try {
            entrada.close()
        } catch (e: Exception) {
            // nada
        }
        detenidoLimpio()
    }

    private fun procesarPaquete(datos: ByteArray, longitud: Int) {
        val ipDestino = extraerIpDestino(datos, longitud) ?: return
        val puertoDestino = extraerPuertoDestino(datos, longitud)

        if (bloqueoDoHabilitado && esEndpointDoh(ipDestino, puertoDestino)) {
            Estado.bloqueadas.incrementAndGet()
            return
        }

        if (bloqueoIpHabilitado && BloqueadorIp.coincidir(ipDestino)) {
            Estado.bloqueadas.incrementAndGet()
            return
        }

        val udp = when (ipDestino.size) {
            4 -> PaqueteRed.leerUdp(datos, longitud)
            16 -> if (ipv6Habilitado) PaqueteRed.leerUdpIpv6(datos, longitud) else null
            else -> null
        } ?: return

        if (udp.destinoPuerto != PUERTO_DNS) return
        procesarDns(udp)
    }

    private fun esEndpointDoh(ipDestino: ByteArray, puertoDestino: Int): Boolean {
        if (puertoDestino != PUERTO_DOH && puertoDestino != PUERTO_DOT) return false
        return endpointsDoh.any { it.ip.contentEquals(ipDestino) }
    }

    private fun extraerIpDestino(datos: ByteArray, longitud: Int): ByteArray? {
        if (longitud < 20) return null
        val version = (datos[0].toInt() ushr 4) and 0x0F
        return when (version) {
            4 -> {
                val ihl = (datos[0].toInt() and 0x0F) * 4
                if (ihl < 20 || longitud < ihl) return null
                datos.copyOfRange(16, 20)
            }
            6 -> {
                if (longitud < 40) return null
                datos.copyOfRange(24, 40)
            }
            else -> null
        }
    }

    private fun extraerPuertoDestino(datos: ByteArray, longitud: Int): Int {
        if (longitud < 20) return -1
        val version = (datos[0].toInt() ushr 4) and 0x0F
        return when (version) {
            4 -> {
                val ihl = (datos[0].toInt() and 0x0F) * 4
                if (ihl < 20 || longitud < ihl + 4) return -1
                val protocolo = datos[9].toInt() and 0xFF
                if (protocolo != 6 && protocolo != 17) return -1
                PaqueteRed.u16(datos, ihl + 2)
            }
            6 -> {
                if (longitud < 44) return -1
                val nextHeader = datos[6].toInt() and 0xFF
                if (nextHeader != 6 && nextHeader != 17) return -1
                PaqueteRed.u16(datos, 42)
            }
            else -> -1
        }
    }

    private fun procesarDns(udp: PaqueteRed.Udp) {
        val consulta = PaqueteDns.leerConsulta(udp.datos) ?: return
        Estado.consultas.incrementAndGet()

        if (MotorBloqueo.enBlanca(consulta.dominio)) {
            reenviarDns(udp, consulta)
            return
        }

        if (MotorBloqueo.enNegra(consulta.dominio)) {
            Estado.bloqueadas.incrementAndGet()
            Estado.registrar(consulta.dominio)
            enviarBloqueada(udp, consulta)
            return
        }

        if (MotorBloqueo.coincide(consulta.dominio)) {
            Estado.bloqueadas.incrementAndGet()
            Estado.registrar(consulta.dominio)
            enviarBloqueada(udp, consulta)
            return
        }

        val claveCache = CacheDns.clave(consulta.dominio, consulta.tipo)
        val cacheada = CacheDns.obtener(claveCache)
        if (cacheada != null) {
            enviarRespuesta(udp, CacheDns.conId(cacheada, consulta.id))
            return
        }

        reenviarDns(udp, consulta)
    }

    private fun reenviarDns(udp: PaqueteRed.Udp, consulta: PaqueteDns.Consulta) {
        val pregunta = udp.datos
        dnsPool.execute {
            if (!activo) return@execute
            var respuesta: ByteArray? = null

            val dotActivo = Ajustes.dot(this@ServicioBloqueo)
            if (dotActivo && dotDisponible && !dotEnPrueba) {
                val proveedorId = Ajustes.dotProveedor(this@ServicioBloqueo)
                val proveedor = ClienteDot.proveedor(proveedorId)
                respuesta = ClienteDot.consultar(this@ServicioBloqueo, redFisica, proveedor, pregunta)
                if (respuesta == null) {
                    synchronized(candadoDot) {
                        if (dotDisponible) {
                            dotDisponible = false
                            dotConfig = proveedorId
                            Log.i(ETIQUETA, "DoT falló para $proveedorId, cayendo a DNS normal")
                        }
                    }
                }
            }

            if (respuesta == null) {
                respuesta = consultarDnsNormal(pregunta)
            }

            if (respuesta != null) {
                if (!PaqueteDns.respuestaTruncada(respuesta)) {
                    val ttl = PaqueteDns.ttlMinimo(respuesta)
                    if (ttl > 0) {
                        val claveCache = CacheDns.clave(consulta.dominio, consulta.tipo)
                        CacheDns.guardar(claveCache, respuesta, consulta.tipo, ttl)
                    }
                }
                enviarRespuesta(udp, respuesta)
            } else {
                enviarError(udp, consulta)
            }
        }
    }

    private fun consultarDnsNormal(pregunta: ByteArray): ByteArray? {
        val servidores = linkedSetOf(Ajustes.dns(this), "1.1.1.1", "8.8.8.8")
        for (texto in servidores) {
            try {
                val servidor = InetAddress.getByName(texto)
                val socket = DatagramSocket()
                try {
                    if (!protect(socket)) continue
                    try {
                        redFisica?.bindSocket(socket)
                    } catch (e: Exception) {
                        // Se usa la red por defecto.
                    }
                    socket.soTimeout = TIEMPO_DNS_MS
                    val paquete = DatagramPacket(pregunta, pregunta.size, servidor, PUERTO_DNS)
                    socket.send(paquete)
                    val buffer = ByteArray(MAX_DNS)
                    val respuestaPaquete = DatagramPacket(buffer, buffer.size)
                    socket.receive(respuestaPaquete)
                    val respuesta = buffer.copyOfRange(0, respuestaPaquete.length)
                    if (!PaqueteDns.respuestaTruncada(respuesta)) return respuesta
                    val completa = consultarDnsTcp(pregunta, servidor)
                    if (completa != null) return completa
                } finally {
                    socket.close()
                }
            } catch (e: Exception) {
                // Probar el siguiente servidor.
            }
        }
        return null
    }

    private fun consultarDnsTcp(pregunta: ByteArray, servidor: InetAddress): ByteArray? {
        val socket = Socket()
        try {
            if (!protect(socket)) return null
            try {
                redFisica?.bindSocket(socket)
            } catch (e: Exception) {
                // Se usa la red por defecto.
            }
            socket.soTimeout = TIEMPO_DNS_MS
            socket.connect(InetSocketAddress(servidor, PUERTO_DNS), TIEMPO_DNS_MS)

            val salida = socket.getOutputStream()
            salida.write((pregunta.size ushr 8) and 0xFF)
            salida.write(pregunta.size and 0xFF)
            salida.write(pregunta)
            salida.flush()

            val entrada = socket.getInputStream()
            val cabecera = ByteArray(2)
            leerTodo(entrada, cabecera)
            val largo = ((cabecera[0].toInt() and 0xFF) shl 8) or
                (cabecera[1].toInt() and 0xFF)
            if (largo <= 0) return null
            val respuesta = ByteArray(largo)
            leerTodo(entrada, respuesta)
            return respuesta
        } catch (e: Exception) {
            return null
        } finally {
            try {
                socket.close()
            } catch (e: Exception) {
                // nada
            }
        }
    }

    private fun leerTodo(entrada: InputStream, destino: ByteArray) {
        var leidos = 0
        while (leidos < destino.size) {
            val n = entrada.read(destino, leidos, destino.size - leidos)
            if (n < 0) throw IOException("fin de flujo DNS")
            leidos += n
        }
    }

    private fun enviarRespuesta(udp: PaqueteRed.Udp, respuesta: ByteArray) {
        val paquete = PaqueteRed.construirUdp(
            udp.destinoIp, udp.origenIp,
            udp.destinoPuerto, udp.origenPuerto,
            respuesta
        )
        escribirTun(paquete)
    }

    private fun enviarBloqueada(udp: PaqueteRed.Udp, consulta: PaqueteDns.Consulta) {
        enviarRespuesta(udp, PaqueteDns.respuestaBloqueada(consulta))
    }

    private fun enviarError(udp: PaqueteRed.Udp, consulta: PaqueteDns.Consulta) {
        enviarRespuesta(udp, PaqueteDns.respuestaError(consulta))
    }

    private fun escribirTun(datos: ByteArray) {
        synchronized(candadoSalida) {
            try {
                salida?.write(datos)
            } catch (e: IOException) {
                if (activo) Log.w(ETIQUETA, "Error escribiendo en el túnel", e)
            }
        }
    }

    private fun detenidoLimpio() {
        activo = false
        Estado.activo = false
        manejador.removeCallbacks(actualizador)
        manejador.removeCallbacks(autoActualizador)
        hilo = null
        CacheDns.guardarCache(this)
        try {
            salida?.close()
        } catch (e: Exception) {
            // nada
        }
        salida = null
        try {
            ejecutor?.shutdownNow()
        } catch (e: Exception) {
            // nada
        }
        ejecutor = null
        try {
            tun?.close()
        } catch (e: Exception) {
            // nada
        }
        tun = null
        try {
            stopForeground(true)
        } catch (e: Exception) {
            // nada
        }
        Notificaciones.quitarActiva(this)
        Notificaciones.mostrarApagada(this)
    }

    private fun detener(notificacion: Boolean) {
        solicitado = false
        CacheDns.guardarCache(this)
        if (activo) {
            detenidoLimpio()
        } else if (notificacion) {
            Notificaciones.quitarActiva(this)
            Notificaciones.mostrarApagada(this)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        detener(false)
        trabajador.shutdown()
        dnsPool.shutdownNow()
        descargas.shutdownNow()
        cargas.shutdownNow()
        manejador.removeCallbacks(actualizador)
        manejador.removeCallbacks(autoActualizador)
    }
}
