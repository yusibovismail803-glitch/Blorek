package com.ejemplo.blorek

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CompoundButton
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.widget.SeekBar
import android.text.format.DateFormat
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Calendar

open class ActividadAjustes : Activity() {

    protected open fun esModoBloqueo(): Boolean = false

    companion object {
        private const val URL_PROYECTOS = "https://github.com/yusibovismail803-glitch?tab=repositories"
        private const val URL_REPO = "https://github.com/yusibovismail803-glitch/Blorek"
        private const val URL_PRIVACIDAD = "https://github.com/yusibovismail803-glitch/Blorek/blob/main/docs/PRIVACY.md"
    }

    private lateinit var grupoTema: RadioGroup
    private lateinit var temaSistema: RadioButton
    private lateinit var temaClaro: RadioButton
    private lateinit var temaOscuro: RadioButton
    private lateinit var grupoAcento: RadioGroup
    private lateinit var acentoVioleta: RadioButton
    private lateinit var acentoNaranja: RadioButton
    private lateinit var acentoAzul: RadioButton
    private lateinit var grupoFondo: RadioGroup
    private lateinit var grupoNavEstilo: RadioGroup
    private lateinit var selectorIntensidadFondo: SeekBar
    private lateinit var textoFondoResumen: TextView
    private lateinit var selectorIdioma: Spinner
    private lateinit var contenedorFuentes: LinearLayout
    private lateinit var selectorDns: Spinner
    private lateinit var checkDot: Switch
    private lateinit var checkDotFallback: Switch
    private lateinit var selectorDot: Spinner
    private lateinit var textoDnsResumen: TextView
    private lateinit var textoAppsCount: TextView
    private lateinit var botonElegirApps: Button
    private lateinit var textoAcerca: TextView

    private lateinit var checkIpv6: Switch
    private lateinit var checkIpBlocklist: Switch
    private lateinit var checkDohBlock: Switch
    private lateinit var checkModoPorApp: Switch
    private lateinit var botonElegirAppsFiltrar: Button
    private lateinit var checkAutoUpdate: Switch
    private lateinit var checkAutoUpdateWifi: Switch
    private lateinit var checkAutoUpdateCharging: Switch
    private lateinit var selectorAutoUpdateInterval: Spinner
    private lateinit var botonOtrosProyectos: Button
    private lateinit var botonEstrellaGithub: Button
    private lateinit var botonPoliticaPrivacidad: Button
    private lateinit var checkHorario: Switch
    private lateinit var botonHoraInicio: Button
    private lateinit var botonHoraFin: Button
    private lateinit var textoHorarioResumen: TextView

    private val opcionesDns = listOf(
        "Cloudflare · 1.1.1.1" to "1.1.1.1",
        "8.8.8.8" to "8.8.8.8",
        "Quad9 · 9.9.9.9" to "9.9.9.9",
        "AdGuard · 94.140.14.14" to "94.140.14.14"
    )

    private val opcionesDot = listOf(
        "AdGuard" to "adguard",
        "Cloudflare" to "cloudflare",
        "Quad9" to "quad9",
        "8.8.8.8" to "google",
        "NextDNS" to "nextdns"
    )

    private val intervalosAutoUpdate = listOf(
        "12h" to R.string.auto_update_12h,
        "24h" to R.string.auto_update_24h,
        "weekly" to R.string.auto_update_weekly
    )

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Ajustes.contextoConIdioma(newBase))
    }

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_ajustes)
        Pantalla.adaptar(this, findViewById(R.id.contenidoPantalla))
        enlazarVistas()
        configurarSecciones()
        Navegacion.configurar(
            this,
            if (esModoBloqueo()) Navegacion.PESTANA_BLOQUEO else Navegacion.PESTANA_AJUSTES
        )

        findViewById<ImageButton>(R.id.botonAtras).setOnClickListener { finish() }
        findViewById<Button>(R.id.botonDiagnosticoAjustes).setOnClickListener {
            startActivity(Intent(this, ActividadDiagnostico::class.java))
        }

        if (esModoBloqueo()) {
            configurarFuentes()
            configurarDns()
            configurarOpcionesAvanzadas()
            configurarApps()
            configurarAutoUpdate()
            configurarHorario()
        } else {
            configurarApariencia()
            configurarFondo()
            configurarNavEstilo()
            configurarIdioma()
            configurarAcerca()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Navegacion.retomarTransicion(this)
    }

    override fun onResume() {
        super.onResume()
        Navegacion.retomarTransicion(this)
    }

    private fun configurarSecciones() {
        val bloqueo = esModoBloqueo()
        findViewById<TextView>(R.id.tituloPantalla).setText(
            if (bloqueo) R.string.bloqueo_titulo else R.string.ajustes_titulo
        )
        val soloAjustes = listOf(
            R.id.seccionApariencia,
            R.id.seccionIdioma,
            R.id.seccionAcerca
        )
        val soloBloqueo = listOf(
            R.id.seccionFuentes,
            R.id.seccionDns,
            R.id.seccionAvanzadas,
            R.id.seccionAutoUpdate,
            R.id.seccionHorario,
            R.id.seccionApps,
            R.id.seccionDiagnostico
        )
        for (id in soloAjustes) {
            findViewById<View>(id).visibility = if (bloqueo) View.GONE else View.VISIBLE
        }
        for (id in soloBloqueo) {
            findViewById<View>(id).visibility = if (bloqueo) View.VISIBLE else View.GONE
        }
    }

    private fun enlazarVistas() {
        grupoTema = findViewById(R.id.grupoTema)
        temaSistema = findViewById(R.id.temaSistema)
        temaClaro = findViewById(R.id.temaClaro)
        temaOscuro = findViewById(R.id.temaOscuro)
        grupoAcento = findViewById(R.id.grupoAcento)
        acentoVioleta = findViewById(R.id.acentoVioleta)
        acentoNaranja = findViewById(R.id.acentoNaranja)
        acentoAzul = findViewById(R.id.acentoAzul)
        grupoFondo = findViewById(R.id.grupoFondo)
        grupoNavEstilo = findViewById(R.id.grupoNavEstilo)
        selectorIntensidadFondo = findViewById(R.id.selectorIntensidadFondo)
        textoFondoResumen = findViewById(R.id.textoFondoResumen)
        selectorIdioma = findViewById(R.id.selectorIdioma)
        contenedorFuentes = findViewById(R.id.contenedorFuentes)
        selectorDns = findViewById(R.id.selectorDns)
        checkDot = findViewById(R.id.checkDot)
        checkDotFallback = findViewById(R.id.checkDotFallback)
        selectorDot = findViewById(R.id.selectorDot)
        textoDnsResumen = findViewById(R.id.textoDnsResumen)
        textoAppsCount = findViewById(R.id.textoAppsCount)
        botonElegirApps = findViewById(R.id.botonElegirApps)
        textoAcerca = findViewById(R.id.textoAcerca)

        // Nuevas vistas
        checkIpv6 = findViewById(R.id.checkIpv6)
        checkIpBlocklist = findViewById(R.id.checkIpBlocklist)
        checkDohBlock = findViewById(R.id.checkDohBlock)
        checkModoPorApp = findViewById(R.id.checkModoPorApp)
        botonElegirAppsFiltrar = findViewById(R.id.botonElegirAppsFiltrar)
        checkAutoUpdate = findViewById(R.id.checkAutoUpdate)
        checkAutoUpdateWifi = findViewById(R.id.checkAutoUpdateWifi)
        checkAutoUpdateCharging = findViewById(R.id.checkAutoUpdateCharging)
        selectorAutoUpdateInterval = findViewById(R.id.selectorAutoUpdateInterval)
        botonOtrosProyectos = findViewById(R.id.botonOtrosProyectos)
        botonEstrellaGithub = findViewById(R.id.botonEstrellaGithub)
        botonPoliticaPrivacidad = findViewById(R.id.botonPoliticaPrivacidad)
        checkHorario = findViewById(R.id.checkHorario)
        botonHoraInicio = findViewById(R.id.botonHoraInicio)
        botonHoraFin = findViewById(R.id.botonHoraFin)
        textoHorarioResumen = findViewById(R.id.textoHorarioResumen)
    }

    private fun configurarApariencia() {
        when (Ajustes.tema(this)) {
            "claro" -> temaClaro.isChecked = true
            "oscuro" -> temaOscuro.isChecked = true
            else -> temaSistema.isChecked = true
        }
        grupoTema.setOnCheckedChangeListener { _, id ->
            val tema = when (id) {
                R.id.temaClaro -> "claro"
                R.id.temaOscuro -> "oscuro"
                else -> "sistema"
            }
            Ajustes.prefs(this).edit().putString(Ajustes.CLAVE_TEMA, tema).apply()
            Ajustes.marcarRecrear(this)
            recreate()
        }

        when (Ajustes.acento(this)) {
            "naranja" -> acentoNaranja.isChecked = true
            "azul" -> acentoAzul.isChecked = true
            else -> acentoVioleta.isChecked = true
        }
        grupoAcento.setOnCheckedChangeListener { _, id ->
            val acento = when (id) {
                R.id.acentoNaranja -> "naranja"
                R.id.acentoAzul -> "azul"
                else -> "violeta"
            }
            Ajustes.prefs(this).edit().putString(Ajustes.CLAVE_ACENTO, acento).apply()
            Ajustes.marcarRecrear(this)
            recreate()
        }
    }

    private fun configurarFondo() {
        val vistas = mapOf(
            Ajustes.FONDO_CLASICO to R.id.fondoClasico,
            Ajustes.FONDO_ESTRELLAS to R.id.fondoEstrellas,
            Ajustes.FONDO_NIEVE to R.id.fondoNieve,
            Ajustes.FONDO_AURORA to R.id.fondoAurora,
            Ajustes.FONDO_BURBUJAS to R.id.fondoBurbujas
        )
        fun aplicarResumen() {
            val actual = Ajustes.fondo(this)
            val intensidad = Ajustes.fondoIntensidad(this)
            textoFondoResumen.text = getString(
                R.string.fondo_resumen,
                Ajustes.nombreFondo(this, actual),
                intensidad
            )
            selectorIntensidadFondo.isEnabled = actual != Ajustes.FONDO_CLASICO
        }

        val inicial = Ajustes.fondo(this)
        (vistas[inicial] ?: R.id.fondoEstrellas).let { grupoFondo.check(it) }
        selectorIntensidadFondo.progress = Ajustes.fondoIntensidad(this)
        aplicarResumen()

        grupoFondo.setOnCheckedChangeListener { _, id ->
            val valor = vistas.entries.firstOrNull { it.value == id }?.key ?: Ajustes.FONDO_ESTRELLAS
            Ajustes.setFondo(this, valor)
            findViewById<FondoAnimado>(R.id.fondoAnimado)?.refrescar()
            aplicarResumen()
        }
        selectorIntensidadFondo.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                Ajustes.setFondoIntensidad(this@ActividadAjustes, progress)
                findViewById<FondoAnimado>(R.id.fondoAnimado)?.refrescar()
                aplicarResumen()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }

    private fun configurarNavEstilo() {
        val vistas = mapOf(
            Ajustes.NAV_LIQUIDO to R.id.navEstiloLiquido,
            Ajustes.NAV_CRISTAL to R.id.navEstiloCristal,
            Ajustes.NAV_NEGRO to R.id.navEstiloNegro,
            Ajustes.NAV_TEMA to R.id.navEstiloTema
        )
        val inicial = Ajustes.navEstilo(this)
        (vistas[inicial] ?: R.id.navEstiloLiquido).let { grupoNavEstilo.check(it) }
        grupoNavEstilo.setOnCheckedChangeListener { _, id ->
            val valor = vistas.entries.firstOrNull { it.value == id }?.key ?: Ajustes.NAV_LIQUIDO
            if (valor == Ajustes.navEstilo(this@ActividadAjustes)) return@setOnCheckedChangeListener
            Ajustes.setNavEstilo(this@ActividadAjustes, valor)
            Navegacion.aplicarEstilo(this@ActividadAjustes, true)
        }
    }

    private fun configurarIdioma() {
        val etiquetas = Ajustes.idiomasSoportados().map { etiqueta ->
            if (etiqueta == "sistema") getString(R.string.idioma_sistema)
            else Ajustes.nombreIdioma(etiqueta)
        }
        selectorIdioma.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            etiquetas
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val actual = Ajustes.idioma(this)
        val indice = Ajustes.idiomasSoportados().indexOf(actual).coerceAtLeast(0)
        selectorIdioma.setSelection(indice, false)
        selectorIdioma.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val etiqueta = Ajustes.idiomasSoportados()[position]
                if (etiqueta == Ajustes.idioma(this@ActividadAjustes)) return
                Ajustes.prefs(this@ActividadAjustes).edit()
                    .putString(Ajustes.CLAVE_IDIOMA, etiqueta)
                    .apply()
                Ajustes.marcarRecrear(this@ActividadAjustes)
                recreate()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                // nada
            }
        }
    }

    private fun configurarFuentes() {
        val prefs = Ajustes.prefs(this)
        contenedorFuentes.removeAllViews()
        for (fuente in DescargadorListas.FUENTES) {
            val interruptor = Switch(this)
            interruptor.layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            interruptor.text = getString(fuente.nombreRes)
            interruptor.setTextColor(colorTema(R.attr.blorekTexto))
            interruptor.thumbTintList = ColorStateList.valueOf(colorTema(R.attr.blorekAcento))
            interruptor.showText = false
            interruptor.isChecked = prefs.getBoolean(
                "fuente_" + fuente.id,
                fuente.activaPorDefecto
            )
            interruptor.setOnCheckedChangeListener { _, marcado ->
                prefs.edit().putBoolean("fuente_" + fuente.id, marcado).apply()
            }
            contenedorFuentes.addView(interruptor)
        }
    }

    private fun configurarDns() {
        selectorDns.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            opcionesDns.map { it.first }
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val actual = Ajustes.dns(this)
        val indice = opcionesDns.indexOfFirst { it.second == actual }.coerceAtLeast(0)
        selectorDns.setSelection(indice, false)
        selectorDns.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val dns = opcionesDns[position].second
                if (dns != Ajustes.dns(this@ActividadAjustes)) {
                    Ajustes.prefs(this@ActividadAjustes).edit()
                        .putString(Ajustes.CLAVE_DNS, dns)
                        .apply()
                }
                actualizarResumenDns()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        selectorDot.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            opcionesDot.map { it.first }
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val dotActual = Ajustes.dotProveedor(this)
        val indiceDot = opcionesDot.indexOfFirst { it.second == dotActual }.coerceAtLeast(0)
        selectorDot.setSelection(indiceDot, false)
        selectorDot.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val proveedor = opcionesDot[position].second
                if (proveedor != Ajustes.dotProveedor(this@ActividadAjustes)) {
                    Ajustes.prefs(this@ActividadAjustes).edit()
                        .putString(Ajustes.CLAVE_DOT_PROVEEDOR, proveedor)
                        .apply()
                }
                actualizarResumenDns()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        checkDot.isChecked = Ajustes.dot(this)
        checkDotFallback.isChecked = Ajustes.dotFallback(this)
        checkDot.setOnCheckedChangeListener { _, marcado ->
            Ajustes.prefs(this).edit().putBoolean(Ajustes.CLAVE_DOT, marcado).apply()
            selectorDot.isEnabled = marcado
            checkDotFallback.isEnabled = marcado
            actualizarResumenDns()
        }
        checkDotFallback.setOnCheckedChangeListener { _, marcado ->
            Ajustes.prefs(this).edit().putBoolean(Ajustes.CLAVE_DOT_FALLBACK, marcado).apply()
            actualizarResumenDns()
        }
        selectorDot.isEnabled = checkDot.isChecked
        checkDotFallback.isEnabled = checkDot.isChecked
        actualizarResumenDns()
    }

    private fun actualizarResumenDns() {
        val dnsLabel = opcionesDns.getOrNull(selectorDns.selectedItemPosition)?.first
            ?: opcionesDns.first().first
        val dotLabel = opcionesDot.getOrNull(selectorDot.selectedItemPosition)?.first
            ?: opcionesDot.first().first
        selectorDns.isEnabled = !checkDot.isChecked || checkDotFallback.isChecked
        textoDnsResumen.text = when {
            !checkDot.isChecked -> getString(R.string.dns_resumen_plain, dnsLabel)
            checkDotFallback.isChecked -> getString(R.string.dns_resumen_dot, dotLabel, dnsLabel)
            else -> getString(R.string.dns_resumen_dot_sin_reserva, dotLabel)
        }
    }

    private fun configurarOpcionesAvanzadas() {
        // IPv6 en VPN
        checkIpv6.isChecked = Ajustes.vpnIpv6(this)
        checkIpv6.setOnCheckedChangeListener { _, marcado ->
            Ajustes.setVpnIpv6(this, marcado)
            avisarReinicioVpn()
        }

        // Bloqueo por IP/CIDR
        checkIpBlocklist.isChecked = Ajustes.ipBlocklist(this)
        checkIpBlocklist.setOnCheckedChangeListener { _, marcado ->
            Ajustes.setIpBlocklist(this, marcado)
            BloqueadorIp.inicializar(this)
            avisarReinicioVpn()
        }

        // Bloqueo DoH/DoT
        checkDohBlock.isChecked = Ajustes.dohBlock(this)
        checkDohBlock.setOnCheckedChangeListener { _, marcado ->
            Ajustes.setDohBlock(this, marcado)
            avisarReinicioVpn()
        }

        // Modo por app
        checkModoPorApp.isChecked = Ajustes.modoPorApp(this)
        checkModoPorApp.setOnCheckedChangeListener { _, marcado ->
            Ajustes.setModoPorApp(this, marcado)
            botonElegirAppsFiltrar.isEnabled = marcado
            if (marcado) {
                botonElegirApps.text = getString(R.string.btn_select_apps)
            } else {
                botonElegirApps.text = getString(R.string.btn_apps_excluidas)
            }
            avisarReinicioVpn()
        }
        botonElegirAppsFiltrar.isEnabled = checkModoPorApp.isChecked
    }

    private fun configurarApps() {
        val excluidas = Ajustes.appsExcluidas(this)
        val filtrar = Ajustes.appsFiltrar(this)
        
        if (Ajustes.modoPorApp(this)) {
            textoAppsCount.text = getString(R.string.apps_filtrar_count, filtrar.size)
            botonElegirApps.text = getString(R.string.btn_select_apps)
        } else {
            textoAppsCount.text = getString(R.string.apps_excluidas_count, excluidas.size)
            botonElegirApps.text = getString(R.string.btn_apps_excluidas)
        }

        botonElegirApps.setOnClickListener {
            val intent = Intent(this, ActividadApps::class.java)
            if (Ajustes.modoPorApp(this)) {
                intent.putExtra("modo_filtrar", true)
            }
            startActivity(intent)
        }

        botonElegirAppsFiltrar.setOnClickListener {
            val intent = Intent(this, ActividadApps::class.java)
            intent.putExtra("modo_filtrar", true)
            startActivity(intent)
        }
    }

    private fun configurarAutoUpdate() {
        checkAutoUpdate.isChecked = Ajustes.autoUpdate(this)
        checkAutoUpdateWifi.isChecked = Ajustes.autoUpdateWifiOnly(this)
        checkAutoUpdateCharging.isChecked = Ajustes.autoUpdateChargingOnly(this)
        val aplicarEstado = {
            val activo = checkAutoUpdate.isChecked
            selectorAutoUpdateInterval.isEnabled = activo
            checkAutoUpdateWifi.isEnabled = activo
            checkAutoUpdateCharging.isEnabled = activo
        }
        checkAutoUpdate.setOnCheckedChangeListener { _, marcado ->
            Ajustes.setAutoUpdate(this, marcado)
            aplicarEstado()
        }
        checkAutoUpdateWifi.setOnCheckedChangeListener { _, marcado ->
            Ajustes.setAutoUpdateWifiOnly(this, marcado)
        }
        checkAutoUpdateCharging.setOnCheckedChangeListener { _, marcado ->
            Ajustes.setAutoUpdateChargingOnly(this, marcado)
        }
        aplicarEstado()

        selectorAutoUpdateInterval.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            intervalosAutoUpdate.map { getString(it.second) }
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val intervaloActual = Ajustes.autoUpdateInterval(this)
        val indiceIntervalo = intervalosAutoUpdate.indexOfFirst { it.first == intervaloActual }.coerceAtLeast(0)
        selectorAutoUpdateInterval.setSelection(indiceIntervalo, false)
        selectorAutoUpdateInterval.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val intervalo = intervalosAutoUpdate[position].first
                if (intervalo == Ajustes.autoUpdateInterval(this@ActividadAjustes)) return
                Ajustes.setAutoUpdateInterval(this@ActividadAjustes, intervalo)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }



    private fun configurarHorario() {
        checkHorario.isChecked = Ajustes.horarioActivo(this)
        actualizarHorario()
        checkHorario.setOnCheckedChangeListener { _, activo ->
            Ajustes.setHorarioActivo(this, activo)
            actualizarHorario()
            aplicarHorarioAlServicio()
        }
        botonHoraInicio.setOnClickListener { elegirHora(true) }
        botonHoraFin.setOnClickListener { elegirHora(false) }
    }

    private fun actualizarHorario() {
        val inicio = Ajustes.horarioInicio(this)
        val fin = Ajustes.horarioFin(this)
        botonHoraInicio.text = formatoHora(inicio)
        botonHoraFin.text = formatoHora(fin)
        textoHorarioResumen.text = when {
            !checkHorario.isChecked -> getString(R.string.horario_resumen_off)
            inicio == fin -> getString(R.string.horario_igual)
            else -> getString(
                R.string.horario_resumen,
                formatoHora(inicio),
                formatoHora(fin)
            )
        }
    }

    private fun elegirHora(esInicio: Boolean) {
        val minutos = if (esInicio) Ajustes.horarioInicio(this) else Ajustes.horarioFin(this)
        TimePickerDialog(
            this,
            { _, hora, minuto ->
                val nuevo = hora * 60 + minuto
                if (esInicio) Ajustes.setHorarioInicio(this, nuevo)
                else Ajustes.setHorarioFin(this, nuevo)
                actualizarHorario()
                aplicarHorarioAlServicio()
            },
            minutos / 60,
            minutos % 60,
            DateFormat.is24HourFormat(this)
        ).show()
    }

    private fun aplicarHorarioAlServicio() {
        if (!Estado.activo) return
        try {
            startService(
                Intent(this, ServicioBloqueo::class.java)
                    .setAction(ServicioBloqueo.ACCION_REVISAR_HORARIO)
            )
        } catch (_: Exception) {
        }
    }

    private fun formatoHora(minutos: Int): String {
        val calendario = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minutos / 60)
            set(Calendar.MINUTE, minutos % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return DateFormat.getTimeFormat(this).format(calendario.time)
    }

    private fun avisarReinicioVpn() {
        if (Estado.activo) {
            Toast.makeText(this, R.string.toast_reiniciar_vpn, Toast.LENGTH_SHORT).show()
        }
    }

    private fun colorTema(@Suppress("UNUSED_PARAMETER") attr: Int): Int {
        val tv = TypedValue()
        theme.resolveAttribute(attr, tv, true)
        return tv.data
    }

    private fun configurarAcerca() {
        val version = try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            "1.0.0"
        }
        textoAcerca.text = getString(R.string.acerca_texto, version)
        botonOtrosProyectos.setOnClickListener { abrirEnlace(URL_PROYECTOS) }
        botonEstrellaGithub.setOnClickListener { abrirEnlace(URL_REPO) }
        botonPoliticaPrivacidad.setOnClickListener { abrirEnlace(URL_PRIVACIDAD) }
    }

    private fun abrirEnlace(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, R.string.enlace_error, Toast.LENGTH_SHORT).show()
        }
    }
}