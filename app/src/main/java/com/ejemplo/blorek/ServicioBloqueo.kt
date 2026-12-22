package com.ejemplo.blorek

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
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
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap

class ServicioBloqueo : VpnService() {

    companion object {
        const val ACCION_INICIAR = "com.ejemplo.blorek.accion.INICIAR"
        const val ACCION_PARAR = "com.ejemplo.blorek.accion.PARAR"
        const val ACCION_RECARGAR = "com.ejemplo.blorek.accion.RECARGAR"
        const val ACCION_PAUSAR = "com.ejemplo.blorek.accion.PAUSAR"
        const val ACCION_REANUDAR = "com.ejemplo.blorek.accion.REANUDAR"
        const val ACCION_REVISAR_HORARIO = "com.ejemplo.blorek.accion.REVISAR_HORARIO"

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
        private const val INTERVALO_NOTIFICACION_MS = 5 * 60_000L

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

        private val rangosIpProtegidos: List<Pair<ByteArray, Int>> by lazy {
            listOf(
                "64.233.160.0" to 19,
                "66.102.0.0" to 20,
                "66.249.64.0" to 19,
                "72.14.192.0" to 19,
                "74.125.0.0" to 16,
                "108.177.0.0" to 17,
                "142.250.0.0" to 15,
                "172.217.0.0" to 16,
                "173.194.0.0" to 16,
                "192.178.0.0" to 15,
                "208.65.152.0" to 22,
                "209.85.128.0" to 17,
                "216.58.192.0" to 19,
                "216.239.32.0" to 19,
                "2.19.192.0" to 18,
                "2001:4860::" to 32,
                "2607:f8b0::" to 32,
                "2a00:1450::" to 32,
                "2404:6800::" to 32,
                "2401:fa00::" to 32
            ).mapNotNull { (texto, prefijo) ->
                try {
                    InetAddress.getByName(texto).address to prefijo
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
    @Volatile private var dotReintentarEn = 0L
    private val candadoDot = Any()
    @Volatile private var redFisica: Network? = null
    private var registroRed: ConnectivityManager.NetworkCallback? = null
    private var tun: ParcelFileDescriptor? = null
    private var hilo: Thread? = null
    private var salida: FileOutputStream? = null
    private val candadoSalida = Any()
    private var ultimaNotifConsultas = -1L
    private var ultimaNotifBloqueadas = -1L
    private var ultimaNotifPausado = false
    private var ultimaNotifPorHorario = false
    private data class SesionTcp(
        val clienteIp: ByteArray,
        val clientePuerto: Int,
        val servidorIp: ByteArray,
        val servidorPuerto: Int,
        var seqServidor: Long,
        var ackCliente: Long
    )
    private val sesionesTcp = ConcurrentHashMap<String, SesionTcp>()
    private val manejador = Handler(Looper.getMainLooper())
    private val trabajador = Executors.newSingleThreadExecutor()
    private val dnsPool = Executors.newFixedThreadPool(4)
    private val descargas = Executors.newSingleThreadExecutor()
    private val cargas = Executors.newSingleThreadExecutor()
    private val bufferDns = object : ThreadLocal<ByteArray>() {
        override fun initialValue(): ByteArray = ByteArray(MAX_DNS)
    }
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
            manejador.postDelayed(this, INTERVALO_NOTIFICACION_MS)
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

    private val reanudarPausa = Runnable {
        if (!activo) return@Runnable
        Ajustes.reanudar(this)
        Estado.pausado = false
        Estado.pausaHasta = 0L
        actualizarNotificacion()
    }

    private val comprobarHorario = object : Runnable {
        override fun run() {
            if (!activo) return
            val silencio = Ajustes.enHorarioSilencio(this@ServicioBloqueo)
            if (silencio != Estado.horarioSilencio) {
                Estado.horarioSilencio = silencio
                actualizarNotificacion()
            }
            programarComprobarHorario()
        }
    }

    private fun programarComprobarHorario() {
        manejador.removeCallbacks(comprobarHorario)
        if (!activo) return
        val ahora = System.currentTimeMillis()
        val espera = 60_000L - (ahora % 60_000L) + 250L
        manejador.postDelayed(comprobarHorario, espera)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACCION_PARAR -> {
                detener(true)
                stopSelf()
                return START_NOT_STICKY
            }
            ACCION_PAUSAR -> {
                val minutos = intent.getIntExtra("minutos", 5)
                Ajustes.pausarPor(this, minutos)
                Estado.pausado = true
                Estado.pausaHasta = Ajustes.pausaHasta(this)
                actualizarNotificacion()
                manejador.removeCallbacks(reanudarPausa)
                manejador.postDelayed(reanudarPausa, (minutos * 60_000L).coerceAtLeast(1_000L))
                return START_STICKY
            }
            ACCION_REANUDAR -> {
                Ajustes.reanudar(this)
                Estado.pausado = false
                Estado.pausaHasta = 0L
                manejador.removeCallbacks(reanudarPausa)
                actualizarNotificacion()
                return START_STICKY
            }
            ACCION_REVISAR_HORARIO -> {
                if (activo) {
                    Estado.horarioSilencio = Ajustes.enHorarioSilencio(this)
                    actualizarNotificacion()
                    programarComprobarHorario()
                    return START_STICKY
                }
                stopSelf()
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
                mostrarNotificacionInicial()
                trabajador.execute {
                    if (!activo) {
                        cargarConfiguracion()
                        iniciar()
                    }
                }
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
        Estado.pausado = Ajustes.estaPausado(this)
        Estado.horarioSilencio = Ajustes.enHorarioSilencio(this)
        Estado.pausaHasta = Ajustes.pausaHasta(this)
        dotReintentarEn = 0L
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
            stopSelf()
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
        aplicarRedSubyacente()
        registrarRed()
        salida = FileOutputStream(descriptor.fileDescriptor)
        ultimaNotifConsultas = -1L
        ultimaNotifBloqueadas = -1L
        ultimaNotifPausado = false
        ultimaNotifPorHorario = false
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
        manejador.postDelayed(actualizador, INTERVALO_NOTIFICACION_MS)
        manejador.postDelayed(autoActualizador, 60_000)
        if (Estado.pausado) {
            val restante = (Estado.pausaHasta - System.currentTimeMillis()).coerceAtLeast(1_000L)
            manejador.postDelayed(reanudarPausa, restante)
        }
        programarComprobarHorario()
    }

    private fun actualizarListasSiToca() {
        if (actualizandoListas || !Ajustes.debeActualizarListas(this) || !condicionesActualizacionOk()) return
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

    private fun condicionesActualizacionOk(): Boolean {
        return try {
            val gestor = getSystemService(ConnectivityManager::class.java)
            val red = gestor?.activeNetwork
            val capacidades = if (red != null) gestor?.getNetworkCapabilities(red) else null
            val wifi = capacidades?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
            val redOk = if (Ajustes.autoUpdateWifiOnly(this)) wifi else capacidades != null
            val cargando = if (Ajustes.autoUpdateChargingOnly(this)) estaCargando() else true
            redOk && cargando
        } catch (e: Exception) {
            false
        }
    }

    private fun estaCargando(): Boolean {
        return try {
            val intent = registerReceiver(null, android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
            val estado = intent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
            estado == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
                estado == android.os.BatteryManager.BATTERY_STATUS_FULL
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
        val host = direccion.hostAddress ?: return
        val clave = "$host/$prefijo"
        if (!vistas.add(clave)) return
        constructor.addRoute(direccion, prefijo)
    }

    private fun notificacion(): android.app.Notification {
        val pausado = Estado.pausado || Estado.horarioSilencio
        val porHorario = Estado.horarioSilencio && !Estado.pausado
        val texto = when {
            Estado.pausado -> getString(R.string.notif_pausada)
            Estado.horarioSilencio -> getString(R.string.notif_horario)
            else -> getString(
                R.string.notif_stats,
                Estado.consultas.get(),
                Estado.bloqueadas.get()
            )
        }
        return Notificaciones.activa(this, texto, pausado, porHorario)
    }

    @Synchronized
    private fun actualizarNotificacion() {
        if (!activo) return
        val consultas = Estado.consultas.get()
        val bloqueadas = Estado.bloqueadas.get()
        val pausado = Estado.pausado || Estado.horarioSilencio
        val porHorario = Estado.horarioSilencio && !Estado.pausado
        if (consultas == ultimaNotifConsultas &&
            bloqueadas == ultimaNotifBloqueadas &&
            pausado == ultimaNotifPausado &&
            porHorario == ultimaNotifPorHorario
        ) {
            return
        }
        try {
            getSystemService(NotificationManager::class.java)
                .notify(Notificaciones.ID_ACTIVA, notificacion())
            ultimaNotifConsultas = consultas
            ultimaNotifBloqueadas = bloqueadas
            ultimaNotifPausado = pausado
            ultimaNotifPorHorario = porHorario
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
        stopSelf()
    }

    private fun procesarPaquete(datos: ByteArray, longitud: Int) {
        if (longitud < 20) return
        val version = (datos[0].toInt() ushr 4) and 0x0F
        val ipInicio: Int
        val ipLongitud: Int
        val protocolo: Int
        val transporteInicio: Int

        when (version) {
            4 -> {
                val ihl = (datos[0].toInt() and 0x0F) * 4
                if (ihl < 20 || longitud < ihl + 4) return
                protocolo = datos[9].toInt() and 0xFF
                if (protocolo != 6 && protocolo != 17) return
                ipInicio = 12
                ipLongitud = 4
                transporteInicio = ihl
            }
            6 -> {
                if (longitud < 44) return
                protocolo = datos[6].toInt() and 0xFF
                if (protocolo != 6 && protocolo != 17) return
                ipInicio = 8
                ipLongitud = 16
                transporteInicio = 40
            }
            else -> return
        }

        val puertoDestino = PaqueteRed.u16(datos, transporteInicio + 2)

        if (bloqueoDoHabilitado &&
            (puertoDestino == PUERTO_DOH || puertoDestino == PUERTO_DOT) &&
            esEndpointDoh(datos, ipInicio, ipLongitud)
        ) {
            Estado.bloqueadas.incrementAndGet()
            return
        }

        if (bloqueoIpHabilitado &&
            BloqueadorIp.coincidir(datos, ipInicio, ipLongitud) &&
            !esIpGoogleYoutube(datos, ipInicio, ipLongitud)
        ) {
            Estado.bloqueadas.incrementAndGet()
            return
        }

        if (puertoDestino != PUERTO_DNS) return
        if (ipLongitud == 16 && !ipv6Habilitado) return

        if (protocolo == 17) {
            val udp = if (ipLongitud == 4) {
                PaqueteRed.leerUdp(datos, longitud)
            } else {
                PaqueteRed.leerUdpIpv6(datos, longitud)
            }
            if (udp != null) procesarDns(udp)
        } else {
            val tcp = if (ipLongitud == 4) {
                PaqueteRed.leerTcp(datos, longitud)
            } else {
                PaqueteRed.leerTcpIpv6(datos, longitud)
            }
            if (tcp != null) procesarDnsTcp(tcp)
        }
    }

    private fun esEndpointDoh(datos: ByteArray, inicio: Int, longitud: Int): Boolean {
        for (endpoint in endpointsDoh) {
            if (endpoint.ip.size != longitud) continue
            var igual = true
            for (i in 0 until longitud) {
                if (datos[inicio + i] != endpoint.ip[i]) {
                    igual = false
                    break
                }
            }
            if (igual) return true
        }
        return false
    }

    private fun procesarDns(udp: PaqueteRed.Udp) {
        val consulta = PaqueteDns.leerConsulta(udp.datos) ?: return
        Estado.consultas.incrementAndGet()

        if (Estado.pausado) {
            if (Estado.pausaHasta > 0 && System.currentTimeMillis() >= Estado.pausaHasta) {
                Ajustes.reanudar(this)
                Estado.pausado = false
                Estado.pausaHasta = 0L
                manejador.removeCallbacks(reanudarPausa)
                manejador.post { actualizarNotificacion() }
            } else {
                reenviarDns(udp, consulta)
                return
            }
        }
        if (Estado.horarioSilencio) {
            reenviarDns(udp, consulta)
            return
        }

        if (MotorBloqueo.estaBloqueado(consulta.dominio)) {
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

    private fun procesarDnsTcp(tcp: PaqueteRed.Tcp) {
        val flags = tcp.flags
        val syn = (flags and 0x02) != 0
        val fin = (flags and 0x01) != 0
        val ackFlag = (flags and 0x10) != 0
        val rst = (flags and 0x04) != 0
        val psh = (flags and 0x08) != 0
        val clave = tcp.origenIp.contentToString() + ":" + tcp.origenPuerto

        if (rst) {
            sesionesTcp.remove(clave)
            return
        }
        if (syn && !ackFlag) {
            val seqServidor = (System.nanoTime() and 0x7FFFFFFFL)
            sesionesTcp[clave] = SesionTcp(tcp.origenIp, tcp.origenPuerto, tcp.destinoIp, tcp.destinoPuerto, seqServidor + 1, tcp.seq + 1)
            enviarTcp(tcp, seqServidor, tcp.seq + 1, 0x12)
            return
        }

        val sesion = sesionesTcp[clave]
        if (fin) {
            val seq = sesion?.seqServidor ?: 0L
            val ackNum = (tcp.seq + tcp.datos.size.toLong() + 1L) and 0xFFFFFFFFL
            enviarTcp(tcp, seq, ackNum, 0x11)
            sesionesTcp.remove(clave)
            return
        }

        if (!psh || tcp.datos.isEmpty()) {
            if (ackFlag && sesion != null && tcp.datos.isEmpty()) {
                // ACK final, ignorar
            }
            return
        }

        val payload = tcp.datos
        if (payload.size < 2) return
        val largo = ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)
        if (largo <= 0 || payload.size < 2 + largo) return
        val consultaBytes = payload.copyOfRange(2, 2 + largo)
        val consulta = PaqueteDns.leerConsulta(consultaBytes) ?: return
        Estado.consultas.incrementAndGet()

        val seqServidor = sesion?.seqServidor ?: 1L
        val ackNum = (tcp.seq + tcp.datos.size.toLong()) and 0xFFFFFFFFL
        dnsPool.execute {
            if (!activo) return@execute
            val respuestaDns = resolverConsultaTcp(consulta, consultaBytes)
            val respuestaTcp = ByteArray(2 + respuestaDns.size)
            respuestaTcp[0] = ((respuestaDns.size ushr 8) and 0xFF).toByte()
            respuestaTcp[1] = (respuestaDns.size and 0xFF).toByte()
            respuestaDns.copyInto(respuestaTcp, 2)

            enviarTcp(tcp, seqServidor, ackNum, 0x10)
            enviarTcp(tcp, seqServidor, ackNum, 0x18, respuestaTcp)
            val seqFin = (seqServidor + respuestaTcp.size.toLong()) and 0xFFFFFFFFL
            enviarTcp(tcp, seqFin, ackNum, 0x11)
            sesionesTcp[clave] = SesionTcp(tcp.origenIp, tcp.origenPuerto, tcp.destinoIp, tcp.destinoPuerto, (seqFin + 1) and 0xFFFFFFFFL, ackNum)
        }
    }

    private fun resolverConsultaTcp(consulta: PaqueteDns.Consulta, pregunta: ByteArray): ByteArray {
        if (Estado.pausado) {
            if (Estado.pausaHasta > 0 && System.currentTimeMillis() >= Estado.pausaHasta) {
                Ajustes.reanudar(this)
                Estado.pausado = false
                Estado.pausaHasta = 0L
                manejador.removeCallbacks(reanudarPausa)
                manejador.post { actualizarNotificacion() }
            } else {
                return resolverConDot(pregunta) ?: PaqueteDns.respuestaError(consulta)
            }
        }
        if (Estado.horarioSilencio) {
            return resolverConDot(pregunta) ?: PaqueteDns.respuestaError(consulta)
        }
        if (MotorBloqueo.estaBloqueado(consulta.dominio)) {
            Estado.bloqueadas.incrementAndGet()
            Estado.registrar(consulta.dominio)
            return PaqueteDns.respuestaBloqueada(consulta)
        }
        val claveCache = CacheDns.clave(consulta.dominio, consulta.tipo)
        val cacheada = CacheDns.obtener(claveCache)
        if (cacheada != null) return CacheDns.conId(cacheada, consulta.id)

        val respuesta = resolverConDot(pregunta) ?: return PaqueteDns.respuestaError(consulta)
        if (!PaqueteDns.respuestaTruncada(respuesta)) {
            val ttl = PaqueteDns.ttlMinimo(respuesta)
            if (ttl > 0) CacheDns.guardar(claveCache, respuesta, consulta.tipo, ttl)
        }
        return respuesta
    }

    private fun enviarTcp(tcp: PaqueteRed.Tcp, seq: Long, ack: Long, flags: Int, datos: ByteArray = ByteArray(0)) {
        val paquete = PaqueteRed.construirTcp(
            tcp.destinoIp,
            tcp.origenIp,
            tcp.destinoPuerto,
            tcp.origenPuerto,
            seq,
            ack,
            flags,
            datos
        )
        escribirTun(paquete)
    }

    private fun reenviarDns(udp: PaqueteRed.Udp, consulta: PaqueteDns.Consulta) {
        val pregunta = udp.datos
        dnsPool.execute {
            if (!activo) return@execute
            val respuesta = resolverConDot(pregunta)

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

    private fun resolverConDot(pregunta: ByteArray): ByteArray? {
        var respuesta: ByteArray? = null
        val dotActivo = Ajustes.dot(this)
        if (dotActivo && System.currentTimeMillis() >= dotReintentarEn) {
            val proveedorId = Ajustes.dotProveedor(this)
            val proveedor = ClienteDot.proveedor(proveedorId)
            respuesta = ClienteDot.consultar(this, redFisica, proveedor, pregunta)
            if (respuesta == null) {
                synchronized(candadoDot) {
                    dotReintentarEn = System.currentTimeMillis() + 60_000L
                }
                val detalle = if (Ajustes.dotFallback(this)) {
                    "cayendo a DNS normal 60 s"
                } else {
                    "reintento en 60 s sin DNS normal"
                }
                Log.i(ETIQUETA, "DoT falló para $proveedorId, $detalle")
            }
        }
        if (respuesta == null && (!dotActivo || Ajustes.dotFallback(this))) {
            respuesta = consultarDnsNormal(pregunta)
        }
        return respuesta
    }

    private fun consultarDnsNormal(pregunta: ByteArray): ByteArray? {
        return consultarServidorDns(Ajustes.dns(this), pregunta)
    }

    private fun consultarServidorDns(texto: String, pregunta: ByteArray): ByteArray? {
        try {
            val servidor = InetAddress.getByName(texto)
            val socket = DatagramSocket()
            try {
                if (!protect(socket)) return null
                try {
                    redFisica?.bindSocket(socket)
                } catch (e: Exception) {
                    // Se usa la red por defecto.
                }
                socket.soTimeout = TIEMPO_DNS_MS
                val paquete = DatagramPacket(pregunta, pregunta.size, servidor, PUERTO_DNS)
                socket.send(paquete)
                val buffer = bufferDns.get() ?: ByteArray(MAX_DNS)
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

    private fun aplicarRedSubyacente() {
        ClienteDot.limpiar()
        try {
            val red = redFisica
            setUnderlyingNetworks(if (red != null) arrayOf(red) else null)
        } catch (e: Exception) {
            Log.w(ETIQUETA, "No se pudo fijar la red subyacente", e)
        }
    }

    private fun registrarRed() {
        if (registroRed != null) return
        try {
            val gestor = getSystemService(ConnectivityManager::class.java) ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val activa = try {
                        gestor.activeNetwork ?: network
                    } catch (e: Exception) {
                        network
                    }
                    if (activa != redFisica) {
                        redFisica = activa
                        dotReintentarEn = 0L
                        if (activo) aplicarRedSubyacente()
                    }
                }

                override fun onLost(network: Network) {
                    if (redFisica != network) return
                    val activa = try {
                        gestor.activeNetwork?.takeIf { it != network }
                    } catch (e: Exception) {
                        null
                    }
                    redFisica = activa
                    dotReintentarEn = 0L
                    if (activo) aplicarRedSubyacente()
                }
            }
            val solicitud = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            gestor.registerNetworkCallback(solicitud, callback)
            registroRed = callback
        } catch (e: Exception) {
            Log.w(ETIQUETA, "No se pudo vigilar la red", e)
        }
    }

    private fun quitarRegistroRed() {
        val callback = registroRed ?: return
        registroRed = null
        try {
            getSystemService(ConnectivityManager::class.java)
                ?.unregisterNetworkCallback(callback)
        } catch (e: Exception) {
            // nada
        }
    }

    @Synchronized
    private fun detenidoLimpio() {
        if (!activo) return
        activo = false
        Estado.activo = false
        Estado.pausado = false
        Estado.horarioSilencio = false
        Estado.pausaHasta = 0L
        quitarRegistroRed()
        manejador.removeCallbacks(actualizador)
        manejador.removeCallbacks(autoActualizador)
        manejador.removeCallbacks(reanudarPausa)
        manejador.removeCallbacks(comprobarHorario)
        hilo = null
        ClienteDot.limpiar()
        CacheDns.guardarCache(this)
        ultimaNotifConsultas = -1L
        ultimaNotifBloqueadas = -1L
        ultimaNotifPausado = false
        ultimaNotifPorHorario = false
        try {
            salida?.close()
        } catch (e: Exception) {
            // nada
        }
        salida = null
        try {
            tun?.close()
        } catch (e: Exception) {
            // nada
        }
        tun = null
        sesionesTcp.clear()
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (e: Exception) {
            // nada
        }
        Notificaciones.quitarActiva(this)
        Notificaciones.mostrarApagada(this)
    }

    private fun detener(notificacion: Boolean) {
        solicitado = false
        Ajustes.reanudar(this)
        manejador.removeCallbacks(reanudarPausa)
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
        ClienteDot.limpiar()
        trabajador.shutdown()
        dnsPool.shutdownNow()
        descargas.shutdownNow()
        cargas.shutdownNow()
        manejador.removeCallbacks(actualizador)
        manejador.removeCallbacks(autoActualizador)
    }

    private fun esIpGoogleYoutube(datos: ByteArray, inicio: Int, longitud: Int): Boolean {
        for ((red, prefijo) in rangosIpProtegidos) {
            if (red.size != longitud) continue
            if (coincidePrefijoIp(datos, inicio, red, prefijo)) return true
        }
        return false
    }

    private fun coincidePrefijoIp(
        datos: ByteArray,
        inicio: Int,
        red: ByteArray,
        prefijo: Int
    ): Boolean {
        val bytesCompletos = prefijo / 8
        for (i in 0 until bytesCompletos) {
            if (datos[inicio + i] != red[i]) return false
        }
        val bitsRestantes = prefijo % 8
        if (bitsRestantes == 0) return true
        if (bytesCompletos >= red.size) return true
        val mascara = (0xFF shl (8 - bitsRestantes)) and 0xFF
        return (datos[inicio + bytesCompletos].toInt() and mascara) ==
            (red[bytesCompletos].toInt() and mascara)
    }
}
