package com.ejemplo.blorek

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.concurrent.Executors

class ActividadPrincipal : Activity() {

    companion object {
        private const val PETICION_VPN = 1001
        private const val PETICION_NOTIFICACIONES = 1002
    }

    private lateinit var punto: View
    private lateinit var estadoTitulo: TextView
    private lateinit var numConsultas: TextView
    private lateinit var numBloqueadas: TextView
    private lateinit var numPorcentaje: TextView
    private lateinit var botonPrincipal: BotonEncendido
    private lateinit var grupoModo: RadioGroup
    private lateinit var modoVpn: RadioButton
    private lateinit var modoDns: RadioButton
    private lateinit var modoRoot: RadioButton
    private lateinit var textoModo: TextView
    private lateinit var textoRoot: TextView
    private lateinit var textoListas: TextView
    private lateinit var botonActualizar: Button
    private lateinit var botonDiagnostico: Button
    private lateinit var botonPerfiles: Button
    private lateinit var textoRegistro: TextView
    private lateinit var botonLimpiar: Button


    private val manejador = Handler(Looper.getMainLooper())
    private val trabajador = Executors.newSingleThreadExecutor()
    private var rootDisponible = false
    private var actualizandoListas = false
    private var cargandoListas = false
    private var autoListasIntentado = false

    private val refrescar = object : Runnable {
        override fun run() {
            pintarEstado()
            manejador.postDelayed(this, 3000)
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Ajustes.contextoConIdioma(newBase))
    }

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        Estado.modo = Ajustes.modo(this)
        setContentView(R.layout.actividad_principal)
        Pantalla.adaptar(this, findViewById(R.id.contenidoPantalla))
        enlazarVistas()
        Navegacion.configurar(this, Navegacion.PESTANA_PRINCIPAL)
        configurar()
        if (!MotorBloqueo.estaCargado()) cargarListasEnSegundoPlano()
        detectarRoot()
        mostrarIntroSiHaceFalta()
        autoDescargarSiHaceFalta()
    }

    private fun enlazarVistas() {
        punto = findViewById(R.id.puntoEstado)
        estadoTitulo = findViewById(R.id.estadoTitulo)
        numConsultas = findViewById(R.id.numConsultas)
        numBloqueadas = findViewById(R.id.numBloqueadas)
        numPorcentaje = findViewById(R.id.numPorcentaje)
        botonPrincipal = findViewById(R.id.botonPrincipal)
        grupoModo = findViewById(R.id.grupoModo)
        modoVpn = findViewById(R.id.modoVpn)
        modoDns = findViewById(R.id.modoDns)
        modoRoot = findViewById(R.id.modoRoot)
        textoModo = findViewById(R.id.textoModo)
        textoRoot = findViewById(R.id.textoRoot)
        textoListas = findViewById(R.id.textoListas)
        botonActualizar = findViewById(R.id.botonActualizar)
        botonDiagnostico = findViewById(R.id.botonDiagnostico)
        botonPerfiles = findViewById(R.id.botonPerfiles)
        textoRegistro = findViewById(R.id.textoRegistro)
        botonLimpiar = findViewById(R.id.botonLimpiar)

    }

    private fun configurar() {
        when (Ajustes.modo(this)) {
            "dns" -> modoDns.isChecked = true
            "root" -> modoRoot.isChecked = true
            else -> modoVpn.isChecked = true
        }
        grupoModo.setOnCheckedChangeListener { _, id -> cambiarModo(id) }

        botonPrincipal.setOnClickListener { alPulsarPrincipal() }
        botonActualizar.setOnClickListener { actualizarListas() }
        botonDiagnostico.setOnClickListener {
            startActivity(Intent(this, ActividadDiagnostico::class.java))
        }
        botonPerfiles.setOnClickListener {
            startActivity(Intent(this, ActividadPerfiles::class.java))
        }
        botonLimpiar.setOnClickListener {
            Estado.limpiarRecientes()
            pintarEstado()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (Ajustes.consumirRecrear(this)) {
            Navegacion.conservarTransicionParaRecrear(this)
            recreate()
            return
        }
        Ajustes.consumirAppsCambiadas(this)
        MotorBloqueo.recargarReglas(this)
        if (!MotorBloqueo.estaCargado()) cargarListasEnSegundoPlano()
        autoListasIntentado = false
        autoDescargarSiHaceFalta()
        Navegacion.aplicarEstilo(this, true)
        Navegacion.retomarTransicion(this)
        findViewById<FondoAnimado>(R.id.fondoAnimado)?.refrescar()
        pintarEstado()
        manejador.removeCallbacks(refrescar)
        manejador.post(refrescar)
    }

    override fun onPause() {
        manejador.removeCallbacks(refrescar)
        super.onPause()
    }

    override fun onDestroy() {
        manejador.removeCallbacks(refrescar)
        trabajador.shutdownNow()
        super.onDestroy()
    }

    private fun alPulsarPrincipal() {
        when (Ajustes.modo(this)) {
            "dns" -> abrirPrivateDns()
            "root" -> alternarRoot()
            else -> {
                if (Estado.activo) detenerVpn() else iniciarVpn()
            }
        }
    }

    private fun iniciarVpn() {
        val preparar = VpnService.prepare(this)
        if (preparar != null) {
            startActivityForResult(preparar, PETICION_VPN)
        } else {
            Ajustes.prefs(this).edit().putBoolean(Ajustes.CLAVE_CONSENTIDO, true).apply()
            lanzarServicioVpn()
        }
    }

    private fun lanzarServicioVpn() {
        Ajustes.prefs(this).edit().putBoolean(Ajustes.CLAVE_CONSENTIDO, true).apply()
        Estado.ultimoError = null
        val servicio = Intent(this, ServicioBloqueo::class.java)
            .setAction(ServicioBloqueo.ACCION_INICIAR)
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(servicio)
            } else {
                startService(servicio)
            }
        } catch (e: Exception) {
            Toast.makeText(this, R.string.toast_sin_permiso_vpn, Toast.LENGTH_LONG).show()
        }
        pedirPermisoNotificaciones()
    }

    private fun detenerVpn() {
        try {
            startService(
                Intent(this, ServicioBloqueo::class.java)
                    .setAction(ServicioBloqueo.ACCION_PARAR)
            )
        } catch (e: Exception) {
            // nada
        }
    }

    private fun pedirPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                PETICION_NOTIFICACIONES
            )
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == PETICION_VPN) {
            if (resultCode == RESULT_OK) {
                Ajustes.prefs(this).edit().putBoolean(Ajustes.CLAVE_CONSENTIDO, true).apply()
                lanzarServicioVpn()
            } else {
                Toast.makeText(this, R.string.toast_sin_permiso_vpn, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun cambiarModo(id: Int) {
        val nuevo = when (id) {
            R.id.modoDns -> "dns"
            R.id.modoRoot -> "root"
            else -> "vpn"
        }
        if (nuevo == Ajustes.modo(this)) {
            pintarEstado()
            return
        }
        if (Estado.activo) detenerVpn()
        if (Ajustes.prefs(this).getBoolean(Ajustes.CLAVE_ROOT_ACTIVO, false)) {
            restaurarRoot()
        }
        Estado.modo = nuevo
        Estado.ultimoError = null
        Ajustes.prefs(this).edit().putString(Ajustes.CLAVE_MODO, nuevo).apply()
        pintarEstado()
        if (nuevo == "dns") abrirPrivateDns()
    }

    private fun elegirFondo() {
        val fondos = Ajustes.fondosDisponibles()
        val nombres = fondos.map { Ajustes.nombreFondo(this, it) }.toTypedArray()
        val actual = fondos.indexOf(Ajustes.fondo(this)).coerceAtLeast(0)
        AlertDialog.Builder(this)
            .setTitle(R.string.fondo_titulo)
            .setSingleChoiceItems(nombres, actual) { dialog, cual ->
                Ajustes.setFondo(this, fondos[cual])
                findViewById<FondoAnimado>(R.id.fondoAnimado)?.refrescar()
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun descripcionModo(modo: String): String = when (modo) {
        "dns" -> getString(R.string.desc_dns)
        "root" -> getString(R.string.desc_root)
        else -> getString(R.string.desc_vpn)
    }

    private fun pintarEstado() {
        val modo = Ajustes.modo(this)
        Estado.modo = modo
        val rootActivo = Ajustes.prefs(this).getBoolean(Ajustes.CLAVE_ROOT_ACTIVO, false)
        val activo = when (modo) {
            "vpn" -> Estado.activo
            "root" -> rootActivo
            else -> false
        }
        punto.setBackgroundResource(if (activo) R.drawable.punto_activo else R.drawable.punto_inactivo)
        val textoEstado = when {
            modo == "root" && rootActivo -> getString(R.string.estado_root)
            modo == "vpn" && activo && Estado.pausado -> getString(R.string.estado_pausado)
            activo -> getString(R.string.estado_on)
            else -> getString(R.string.estado_off)
        }
        estadoTitulo.text = textoEstado

        botonPrincipal.encendido = activo
        botonPrincipal.text = when {
            modo == "dns" -> getString(R.string.btn_private_dns)
            modo == "root" && rootActivo -> getString(R.string.btn_root_off)
            modo == "root" -> getString(R.string.btn_root_on)
            activo -> getString(R.string.btn_off)
            else -> getString(R.string.btn_on)
        }

        textoModo.text = descripcionModo(modo)

        if (modo == "root") {
            textoRoot.visibility = View.VISIBLE
            textoRoot.text = if (rootDisponible) getString(R.string.root_si) else getString(R.string.root_no)
            textoRoot.setTextColor(getColor(if (rootDisponible) R.color.verde else R.color.rojo))
        } else {
            textoRoot.visibility = View.GONE
        }

        val consultas = Estado.consultas.get()
        val bloqueadas = Estado.bloqueadas.get()
        val porcentaje = if (consultas > 0) (bloqueadas * 100.0 / consultas) else 0.0
        numConsultas.text = consultas.toString()
        numBloqueadas.text = bloqueadas.toString()
        numPorcentaje.text = getString(
            R.string.porcentaje_bloqueadas,
            String.format(java.util.Locale.getDefault(), "%.1f%%", porcentaje)
        )

        textoListas.text = if (MotorBloqueo.hayListas(this)) {
            getString(R.string.listas_info, MotorBloqueo.total())
        } else {
            getString(R.string.listas_sin_descargar)
        }

        val recientes = Estado.recientes()
        textoRegistro.text = if (recientes.isEmpty()) {
            getString(R.string.registro_vacio)
        } else {
            recientes.take(15).joinToString("\n") {
                if (it.veces > 1) "• ${it.dominio} ×${it.veces}" else "• ${it.dominio}"
            }
        }
    }

    private fun cargarListasEnSegundoPlano() {
        if (cargandoListas) return
        cargandoListas = true
        trabajador.execute {
            MotorBloqueo.cargar(this)
            runOnUiThread {
                cargandoListas = false
                pintarEstado()
            }
        }
    }

    private fun autoDescargarSiHaceFalta() {
        if (autoListasIntentado || actualizandoListas) return
        val faltan = !MotorBloqueo.hayListas(this)
        val tocaActualizar = Ajustes.debeActualizarListas(this)
        if (!faltan && !tocaActualizar) return
        if (!condicionesActualizacionOk()) return
        autoListasIntentado = true
        actualizarListas(silencioso = true)
    }

    private fun condicionesActualizacionOk(): Boolean {
        return try {
            val gestor = getSystemService(ConnectivityManager::class.java)
            val red = gestor?.activeNetwork
            val capacidades = if (red != null) gestor?.getNetworkCapabilities(red) else null
            val wifi = capacidades?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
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

    private fun detectarRoot() {
        trabajador.execute {
            val disponible = RootHelper.disponible()
            runOnUiThread {
                rootDisponible = disponible
                pintarEstado()
            }
        }
    }

    private fun mostrarIntroSiHaceFalta() {
        val prefs = Ajustes.prefs(this)
        if (prefs.getBoolean(Ajustes.CLAVE_INTRO, false)) return
        AlertDialog.Builder(this)
            .setTitle(R.string.intro_titulo)
            .setMessage(R.string.intro_texto)
            .setPositiveButton(R.string.intro_ok) { _, _ ->
                prefs.edit().putBoolean(Ajustes.CLAVE_INTRO, true).apply()
            }
            .setCancelable(false)
            .show()
    }

    private fun abrirPrivateDns() {
        AlertDialog.Builder(this)
            .setTitle(R.string.privacidad_titulo)
            .setMessage(R.string.privacidad_msg)
            .setPositiveButton(R.string.btn_abrir_ajustes) { _, _ -> abrirAjustesDns() }
            .setNeutralButton(R.string.btn_copiar) { _, _ ->
                val portapapeles = getSystemService(ClipboardManager::class.java)
                portapapeles.setPrimaryClip(
                    ClipData.newPlainText("DNS", "dns.adguard-dns.com")
                )
                Toast.makeText(this, R.string.copiado, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun abrirAjustesDns() {
        if (Build.VERSION.SDK_INT >= 28) {
            if (abrirIntent(Intent("android.settings.PRIVATE_DNS_SETTINGS"))) return
        }
        if (abrirIntent(Intent(Settings.ACTION_WIRELESS_SETTINGS))) {
            Toast.makeText(this, R.string.privacidad_ruta, Toast.LENGTH_LONG).show()
            return
        }
        if (abrirIntent(Intent(Settings.ACTION_SETTINGS))) {
            Toast.makeText(this, R.string.privacidad_ruta, Toast.LENGTH_LONG).show()
            return
        }
        Toast.makeText(this, R.string.privacidad_ruta, Toast.LENGTH_LONG).show()
    }

    private fun abrirIntent(intento: Intent): Boolean {
        return try {
            startActivity(intento)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun actualizarListas(silencioso: Boolean = false) {
        if (actualizandoListas) return
        actualizandoListas = true
        botonActualizar.isEnabled = false
        botonActualizar.setText(R.string.btn_actualizando)
        val prefs = Ajustes.prefs(this)
        trabajador.execute {
            val carpeta = File(filesDir, "listas")
            carpeta.mkdirs()
            var cargadas = 0
            val errores = StringBuilder()
            for (fuente in DescargadorListas.FUENTES) {
                val activa = prefs.getBoolean("fuente_" + fuente.id, fuente.activaPorDefecto)
                if (!activa) continue
                runOnUiThread {
                    botonActualizar.text = getString(R.string.btn_actualizando)
                }
                try {
                    DescargadorListas.descargar(this, fuente.url, File(carpeta, fuente.id + ".txt"))
                    cargadas++
                } catch (e: Exception) {
                    errores.append(getString(fuente.nombreRes))
                        .append(": ")
                        .append(e.message ?: "error")
                        .append('\n')
                }
            }
            if (cargadas > 0) Ajustes.marcarListasActualizadas(this)
            MotorBloqueo.cargar(this, true)
            runOnUiThread {
                actualizandoListas = false
                botonActualizar.isEnabled = true
                botonActualizar.setText(R.string.btn_actualizar)
                if (!silencioso && errores.isNotEmpty()) {
                    AlertDialog.Builder(this)
                        .setTitle(R.string.listas_parcial_titulo)
                        .setMessage(getString(R.string.listas_parcial_msg, cargadas, errores.toString()))
                        .setPositiveButton(R.string.ok, null)
                        .show()
                } else if (silencioso && cargadas == 0) {
                    Toast.makeText(this, R.string.listas_error_auto, Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(
                        this,
                        getString(R.string.toast_spiski_obnovleny, MotorBloqueo.total()),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                pintarEstado()
            }
        }
    }

    private fun alternarRoot() {
        val prefs = Ajustes.prefs(this)
        if (prefs.getBoolean(Ajustes.CLAVE_ROOT_ACTIVO, false)) {
            restaurarRoot()
        } else {
            aplicarRoot()
        }
    }

    private fun aplicarRoot() {
        botonPrincipal.isEnabled = false
        trabajador.execute {
            MotorBloqueo.cargar(this)
            val resultado = RootHelper.aplicar(this)
            runOnUiThread {
                botonPrincipal.isEnabled = true
                if (resultado.exito) {
                    Ajustes.prefs(this).edit()
                        .putBoolean(Ajustes.CLAVE_ROOT_ACTIVO, true)
                        .apply()
                    Toast.makeText(this, R.string.toast_root_on, Toast.LENGTH_SHORT).show()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle(R.string.err_titulo)
                        .setMessage(getString(R.string.err_root_msg, resultado.mensaje))
                        .setPositiveButton(R.string.ok, null)
                        .show()
                }
                pintarEstado()
            }
        }
    }

    private fun restaurarRoot() {
        botonPrincipal.isEnabled = false
        trabajador.execute {
            val resultado = RootHelper.restaurar()
            runOnUiThread {
                botonPrincipal.isEnabled = true
                if (resultado.exito) {
                    Ajustes.prefs(this).edit()
                        .putBoolean(Ajustes.CLAVE_ROOT_ACTIVO, false)
                        .apply()
                    Toast.makeText(this, R.string.toast_root_off, Toast.LENGTH_SHORT).show()
                } else {
                    AlertDialog.Builder(this)
                        .setTitle(R.string.err_titulo)
                        .setMessage(getString(R.string.err_root_msg, resultado.mensaje))
                        .setPositiveButton(R.string.ok, null)
                        .show()
                }
                pintarEstado()
            }
        }
    }

}
