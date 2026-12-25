package com.ejemplo.blorek

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.Calendar
import java.util.concurrent.Executors
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class ActividadDiagnostico : Activity() {

    private enum class Nivel { OK, AVISO, ERROR, INFO }

    private data class Resultado(
        val titulo: String,
        val detalle: String,
        val nivel: Nivel
    )

    private lateinit var puntoResumen: View
    private lateinit var textoResumen: TextView
    private lateinit var textoResumenDetalle: TextView
    private lateinit var botonRepetir: Button
    private lateinit var contenedorResultados: LinearLayout

    private val trabajador = Executors.newSingleThreadExecutor()
    private var verificando = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Ajustes.contextoConIdioma(newBase))
    }

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_diagnostico)
        Pantalla.adaptar(this, findViewById(R.id.contenidoPantalla))
        puntoResumen = findViewById(R.id.puntoResumen)
        textoResumen = findViewById(R.id.textoResumen)
        textoResumenDetalle = findViewById(R.id.textoResumenDetalle)
        botonRepetir = findViewById(R.id.botonRepetir)
        contenedorResultados = findViewById(R.id.contenedorResultados)

        findViewById<ImageButton>(R.id.botonAtras).setOnClickListener { finish() }
        botonRepetir.setOnClickListener { ejecutarDiagnostico() }
        ejecutarDiagnostico()
    }

    private fun ejecutarDiagnostico() {
        if (verificando) return
        verificando = true
        botonRepetir.isEnabled = false
        botonRepetir.setText(R.string.diagnostico_verificando)
        textoResumen.setText(R.string.diagnostico_resumen_checking)
        textoResumenDetalle.text = ""
        puntoResumen.background = circulo(colorTema(R.attr.blorekTextoSuave))
        mostrarCargando()

        trabajador.execute {
            val resultados = ArrayList<Resultado>()
            try {
                if (!MotorBloqueo.estaCargado()) MotorBloqueo.cargar(applicationContext)
                resultados.add(comprobarModo())
                resultados.add(comprobarPausa())
                resultados.add(comprobarListas())
                resultados.add(comprobarBloqueo())
                val (resultadoRed, hayRed) = comprobarRed()
                resultados.add(resultadoRed)
                resultados.add(comprobarDns(hayRed))
            } catch (e: Exception) {
                resultados.add(
                    Resultado(
                        getString(R.string.diagnostico_resumen_error),
                        getString(R.string.diagnostico_fallo_red),
                        Nivel.ERROR
                    )
                )
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                verificando = false
                botonRepetir.isEnabled = true
                botonRepetir.setText(R.string.diagnostico_repetir)
                mostrarResultados(resultados)
            }
        }
    }

    private fun comprobarModo(): Resultado {
        val titulo = getString(R.string.diagnostico_modo_titulo)
        return when (Ajustes.modo(this)) {
            "root" -> {
                val activo = Ajustes.prefs(this).getBoolean(Ajustes.CLAVE_ROOT_ACTIVO, false)
                if (activo) {
                    Resultado(titulo, getString(R.string.diagnostico_modo_root_on), Nivel.OK)
                } else {
                    Resultado(titulo, getString(R.string.diagnostico_modo_root_off), Nivel.ERROR)
                }
            }
            "dns" -> Resultado(titulo, getString(R.string.diagnostico_modo_dns), Nivel.INFO)
            else -> {
                if (Estado.activo) {
                    Resultado(titulo, getString(R.string.diagnostico_modo_vpn_on), Nivel.OK)
                } else {
                    Resultado(titulo, getString(R.string.diagnostico_modo_vpn_off), Nivel.ERROR)
                }
            }
        }
    }

    private fun comprobarPausa(): Resultado {
        val titulo = getString(R.string.diagnostico_pausa_titulo)
        val manual = Ajustes.estaPausado(this)
        val silencio = Ajustes.enHorarioSilencio(this)
        if (manual || silencio) {
            val partes = ArrayList<String>()
            if (manual) {
                val hasta = Ajustes.pausaHasta(this)
                partes.add(
                    if (hasta > 0) {
                        getString(R.string.diagnostico_pausa_manual, formatoHoraMilisegundos(hasta))
                    } else {
                        getString(R.string.diagnostico_pausa_manual_sin_hora)
                    }
                )
            }
            if (silencio) partes.add(getString(R.string.diagnostico_pausa_horario))
            return Resultado(titulo, partes.joinToString(" · "), Nivel.AVISO)
        }
        if (Ajustes.horarioActivo(this)) {
            val detalle = getString(
                R.string.diagnostico_horario_activo,
                formatoHoraMinutos(Ajustes.horarioInicio(this)),
                formatoHoraMinutos(Ajustes.horarioFin(this))
            )
            return Resultado(titulo, detalle, Nivel.OK)
        }
        return Resultado(titulo, getString(R.string.diagnostico_horario_off), Nivel.INFO)
    }

    private fun comprobarListas(): Resultado {
        val titulo = getString(R.string.diagnostico_listas_titulo)
        val total = MotorBloqueo.total()
        return if (MotorBloqueo.hayListas(this)) {
            Resultado(titulo, getString(R.string.diagnostico_listas_ok, total), Nivel.OK)
        } else {
            Resultado(titulo, getString(R.string.diagnostico_listas_sin, total), Nivel.AVISO)
        }
    }

    private fun comprobarBloqueo(): Resultado {
        val titulo = getString(R.string.diagnostico_bloqueo_titulo)
        val anuncio = "doubleclick.net"
        val normal = "example.com"
        val anuncioBloqueado = MotorBloqueo.estaBloqueado(anuncio)
        val normalBloqueado = MotorBloqueo.estaBloqueado(normal)
        return when {
            anuncioBloqueado && !normalBloqueado -> Resultado(
                titulo,
                getString(R.string.diagnostico_bloqueo_ok),
                Nivel.OK
            )
            !anuncioBloqueado && !normalBloqueado -> Resultado(
                titulo,
                getString(R.string.diagnostico_bloqueo_ads_fail, anuncio),
                Nivel.AVISO
            )
            anuncioBloqueado -> Resultado(
                titulo,
                getString(R.string.diagnostico_bloqueo_normal_fail, normal),
                Nivel.AVISO
            )
            else -> Resultado(
                titulo,
                getString(R.string.diagnostico_bloqueo_ads_fail, anuncio) + "\n" +
                    getString(R.string.diagnostico_bloqueo_normal_fail, normal),
                Nivel.AVISO
            )
        }
    }

    private fun comprobarRed(): Pair<Resultado, Boolean> {
        val titulo = getString(R.string.diagnostico_red_titulo)
        val administrador = getSystemService(ConnectivityManager::class.java)
        val red = administrador?.activeNetwork
        val capacidades = if (red != null) administrador?.getNetworkCapabilities(red) else null
        val internet = capacidades?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val validado = capacidades?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        return when {
            !internet -> Resultado(titulo, getString(R.string.diagnostico_red_off), Nivel.ERROR) to false
            !validado -> Resultado(
                titulo,
                getString(R.string.diagnostico_red_sin_validar),
                Nivel.AVISO
            ) to true
            else -> Resultado(titulo, getString(R.string.diagnostico_red_ok), Nivel.OK) to true
        }
    }

    private fun comprobarDns(hayRed: Boolean): Resultado {
        if (Ajustes.modo(this) == "dns") return comprobarPrivateDns()
        if (!hayRed) {
            return Resultado(
                getString(R.string.diagnostico_dns_titulo),
                getString(R.string.diagnostico_dns_omitido),
                Nivel.AVISO
            )
        }
        if (Ajustes.dot(this)) return comprobarDot()
        return comprobarDnsUdp(Ajustes.dns(this))
    }

    private fun comprobarPrivateDns(): Resultado {
        val titulo = getString(R.string.diagnostico_dns_titulo)
        if (Build.VERSION.SDK_INT < 28) {
            return Resultado(titulo, getString(R.string.diagnostico_dns_privado_unknown), Nivel.AVISO)
        }
        return try {
            val modo = Settings.Global.getString(contentResolver, "private_dns_mode")
            val host = Settings.Global.getString(contentResolver, "private_dns_specifier")
            when (modo) {
                "hostname" -> {
                    if (!host.isNullOrBlank()) {
                        Resultado(
                            titulo,
                            getString(R.string.diagnostico_dns_privado_ok, host),
                            Nivel.OK
                        )
                    } else {
                        Resultado(
                            titulo,
                            getString(R.string.diagnostico_dns_privado_unknown),
                            Nivel.AVISO
                        )
                    }
                }
                "opportunistic" -> Resultado(
                    titulo,
                    getString(R.string.diagnostico_dns_privado_auto),
                    Nivel.AVISO
                )
                "off" -> Resultado(
                    titulo,
                    getString(R.string.diagnostico_dns_privado_off),
                    Nivel.ERROR
                )
                else -> Resultado(
                    titulo,
                    getString(R.string.diagnostico_dns_privado_unknown),
                    Nivel.AVISO
                )
            }
        } catch (e: Exception) {
            Resultado(titulo, getString(R.string.diagnostico_dns_privado_unknown), Nivel.AVISO)
        }
    }

    private fun comprobarDot(): Resultado {
        val titulo = getString(R.string.diagnostico_dns_titulo)
        val proveedor = ClienteDot.proveedor(Ajustes.dotProveedor(this))
        val consulta = consultaDns("example.com")
        val inicio = System.nanoTime()
        val error = probarDot(proveedor, consulta)
        return if (error == null) {
            val ms = ((System.nanoTime() - inicio) / 1_000_000L).toInt()
            Resultado(titulo, getString(R.string.diagnostico_dot_ok, proveedor.nombre, ms), Nivel.OK)
        } else {
            Resultado(titulo, getString(R.string.diagnostico_dot_fail, proveedor.nombre, error), Nivel.AVISO)
        }
    }

    private fun probarDot(proveedor: ClienteDot.Proveedor, consulta: ByteArray): String? {
        var ultimoError = getString(R.string.diagnostico_fallo_red)
        for (ip in proveedor.ips) {
            try {
                intercambiarDot(proveedor.host, ip, consulta)
                return null
            } catch (e: SocketTimeoutException) {
                ultimoError = getString(R.string.diagnostico_fallo_tiempo)
            } catch (e: Exception) {
                ultimoError = getString(R.string.diagnostico_fallo_red)
            }
        }
        return ultimoError
    }

    private fun intercambiarDot(host: String, ip: String, consulta: ByteArray) {
        var bruto: Socket? = null
        var tls: SSLSocket? = null
        try {
            bruto = Socket()
            bruto.connect(InetSocketAddress(ip, 853), 2_500)
            val fabrica = SSLSocketFactory.getDefault() as SSLSocketFactory
            tls = fabrica.createSocket(bruto, host, 853, true) as SSLSocket
            val parametros = tls.sslParameters
            parametros.endpointIdentificationAlgorithm = "HTTPS"
            tls.sslParameters = parametros
            tls.soTimeout = 3_500
            tls.startHandshake()
            val salida = tls.outputStream
            salida.write((consulta.size ushr 8) and 0xFF)
            salida.write(consulta.size and 0xFF)
            salida.write(consulta)
            salida.flush()
            val entrada = tls.inputStream
            val cabecera = leerExacto(entrada, 2)
            val largo = ((cabecera[0].toInt() and 0xFF) shl 8) or (cabecera[1].toInt() and 0xFF)
            if (largo < 12) throw IOException(respuestaInvalida)
            val respuesta = leerExacto(entrada, largo)
            if ((respuesta[3].toInt() and 0x0F) != 0) throw IOException(respuestaInvalida)
        } finally {
            try {
                tls?.close()
            } catch (_: Exception) {
            }
            try {
                bruto?.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun comprobarDnsUdp(servidor: String): Resultado {
        val titulo = getString(R.string.diagnostico_dns_titulo)
        val inicio = System.nanoTime()
        val error = probarDnsUdp(servidor)
        return if (error == null) {
            val ms = ((System.nanoTime() - inicio) / 1_000_000L).toInt()
            Resultado(titulo, getString(R.string.diagnostico_dns_ok, servidor, ms), Nivel.OK)
        } else {
            Resultado(titulo, getString(R.string.diagnostico_dns_fail, servidor, error), Nivel.AVISO)
        }
    }

    private fun probarDnsUdp(servidor: String): String? {
        val consulta = consultaDns("example.com")
        var socket: DatagramSocket? = null
        var error: String? = null
        try {
            socket = DatagramSocket()
            socket.soTimeout = 2_500
            val destino = InetAddress.getByName(servidor)
            socket.send(DatagramPacket(consulta, consulta.size, destino, 53))
            val buffer = ByteArray(512)
            val respuesta = DatagramPacket(buffer, buffer.size)
            socket.receive(respuesta)
            if (respuesta.length < 12 || (buffer[3].toInt() and 0x0F) != 0) {
                error = getString(R.string.diagnostico_fallo_red)
            }
        } catch (e: SocketTimeoutException) {
            error = getString(R.string.diagnostico_fallo_tiempo)
        } catch (e: Exception) {
            error = getString(R.string.diagnostico_fallo_red)
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
        return error
    }

    private fun consultaDns(dominio: String): ByteArray {
        val salida = ByteArrayOutputStream()
        salida.write(0x5A)
        salida.write(0x1D)
        salida.write(0x01)
        salida.write(0x00)
        salida.write(0x00)
        salida.write(0x01)
        salida.write(0x00)
        salida.write(0x00)
        salida.write(0x00)
        salida.write(0x00)
        salida.write(0x00)
        salida.write(0x00)
        for (parte in dominio.split(".")) {
            val bytes = parte.toByteArray(Charsets.US_ASCII)
            salida.write(bytes.size)
            salida.write(bytes)
        }
        salida.write(0)
        salida.write(0x00)
        salida.write(0x01)
        salida.write(0x00)
        salida.write(0x01)
        return salida.toByteArray()
    }

    private fun leerExacto(entrada: InputStream, cantidad: Int): ByteArray {
        val buffer = ByteArray(cantidad)
        var leidos = 0
        while (leidos < cantidad) {
            val leido = entrada.read(buffer, leidos, cantidad - leidos)
            if (leido < 0) throw IOException(respuestaInvalida)
            leidos += leido
        }
        return buffer
    }

    private fun mostrarCargando() {
        contenedorResultados.removeAllViews()
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        val progreso = ProgressBar(this, null, android.R.attr.progressBarStyleSmall)
        progreso.indeterminateTintList = ColorStateList.valueOf(colorTema(R.attr.blorekAcento))
        fila.addView(
            progreso,
            LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(12) }
        )
        val texto = TextView(this).apply {
            text = getString(R.string.diagnostico_verificando)
            setTextColor(colorTema(R.attr.blorekTextoSuave))
            textSize = 13f
        }
        fila.addView(texto)
        contenedorResultados.addView(fila)
    }

    private fun mostrarResultados(resultados: List<Resultado>) {
        contenedorResultados.removeAllViews()
        var errores = 0
        var avisos = 0
        for ((indice, resultado) in resultados.withIndex()) {
            when (resultado.nivel) {
                Nivel.ERROR -> errores++
                Nivel.AVISO -> avisos++
                else -> {
                }
            }
            if (indice > 0) contenedorResultados.addView(separador())
            contenedorResultados.addView(filaResultado(resultado))
        }
        val nivel = when {
            errores > 0 -> Nivel.ERROR
            avisos > 0 -> Nivel.AVISO
            else -> Nivel.OK
        }
        textoResumen.setText(
            when (nivel) {
                Nivel.ERROR -> R.string.diagnostico_resumen_error
                Nivel.AVISO -> R.string.diagnostico_resumen_warn
                else -> R.string.diagnostico_resumen_ok
            }
        )
        textoResumenDetalle.text = getString(
            R.string.diagnostico_resumen_detalle,
            resultados.size,
            errores,
            avisos
        )
        puntoResumen.background = circulo(colorNivel(nivel))
    }

    private fun filaResultado(resultado: Resultado): LinearLayout {
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(12), 0, dp(12))
        }
        val punto = View(this)
        punto.layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
            topMargin = dp(5)
            marginEnd = dp(12)
        }
        punto.background = circulo(colorNivel(resultado.nivel))
        fila.addView(punto)

        val columna = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        columna.layoutParams = LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        )
        val titulo = TextView(this).apply {
            text = resultado.titulo
            setTextColor(colorTema(R.attr.blorekTexto))
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val detalle = TextView(this).apply {
            text = resultado.detalle
            setTextColor(colorTema(R.attr.blorekTextoSuave))
            textSize = 12f
            setLineSpacing(dp(2).toFloat(), 1f)
        }
        columna.addView(titulo)
        columna.addView(detalle)
        fila.addView(columna)
        return fila
    }

    private fun separador(): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(1)
        )
        setBackgroundColor(colorTema(R.attr.blorekBorde))
    }

    private fun circulo(color: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }

    private fun colorNivel(nivel: Nivel): Int = when (nivel) {
        Nivel.OK -> getColor(R.color.verde)
        Nivel.AVISO -> getColor(R.color.naranja)
        Nivel.ERROR -> getColor(R.color.rojo)
        Nivel.INFO -> colorTema(R.attr.blorekTextoSuave)
    }

    private fun formatoHoraMilisegundos(milisegundos: Long): String {
        val calendario = Calendar.getInstance().apply { timeInMillis = milisegundos }
        return DateFormat.getTimeFormat(this).format(calendario.time)
    }

    private fun formatoHoraMinutos(minutos: Int): String {
        val calendario = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minutos / 60)
            set(Calendar.MINUTE, minutos % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return DateFormat.getTimeFormat(this).format(calendario.time)
    }

    private fun colorTema(attr: Int): Int {
        val valor = TypedValue()
        theme.resolveAttribute(attr, valor, true)
        return valor.data
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        trabajador.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val respuestaInvalida = "respuesta DNS no válida"
    }
}
