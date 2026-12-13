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
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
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
    private lateinit var estadoDetalle: TextView
    private lateinit var numConsultas: TextView
    private lateinit var numBloqueadas: TextView
    private lateinit var numPorcentaje: TextView
    private lateinit var botonPrincipal: Button
    private lateinit var botonAjustes: ImageButton
    private lateinit var grupoModo: RadioGroup
    private lateinit var modoVpn: RadioButton
    private lateinit var modoDns: RadioButton
    private lateinit var modoRoot: RadioButton
    private lateinit var textoModo: TextView
    private lateinit var textoRoot: TextView
    private lateinit var textoListas: TextView
    private lateinit var botonActualizar: Button
    private lateinit var campoDominio: EditText
    private lateinit var botonPermitir: Button
    private lateinit var botonBloquear: Button
    private lateinit var contenedorReglas: LinearLayout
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
            manejador.postDelayed(this, 1000)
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
        enlazarVistas()
        configurar()
        pintarReglas()
        if (!MotorBloqueo.estaCargado()) cargarListasEnSegundoPlano()
        detectarRoot()
        mostrarIntroSiHaceFalta()
        autoDescargarSiHaceFalta()
    }

    private fun enlazarVistas() {
        punto = findViewById(R.id.puntoEstado)
        estadoTitulo = findViewById(R.id.estadoTitulo)
        estadoDetalle = findViewById(R.id.estadoDetalle)
        numConsultas = findViewById(R.id.numConsultas)
        numBloqueadas = findViewById(R.id.numBloqueadas)
        numPorcentaje = findViewById(R.id.numPorcentaje)
        botonPrincipal = findViewById(R.id.botonPrincipal)
        botonAjustes = findViewById(R.id.botonAjustes)
        grupoModo = findViewById(R.id.grupoModo)
        modoVpn = findViewById(R.id.modoVpn)
        modoDns = findViewById(R.id.modoDns)
        modoRoot = findViewById(R.id.modoRoot)
        textoModo = findViewById(R.id.textoModo)
        textoRoot = findViewById(R.id.textoRoot)
        textoListas = findViewById(R.id.textoListas)
        botonActualizar = findViewById(R.id.botonActualizar)
        campoDominio = findViewById(R.id.campoDominio)
        botonPermitir = findViewById(R.id.botonPermitir)
        botonBloquear = findViewById(R.id.botonBloquear)
        contenedorReglas = findViewById(R.id.contenedorReglas)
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
        botonAjustes.setOnClickListener {
            startActivity(Intent(this, ActividadAjustes::class.java))
        }
        botonActualizar.setOnClickListener { actualizarListas() }
        botonPermitir.setOnClickListener { guardarRegla(true) }
        botonBloquear.setOnClickListener { guardarRegla(false) }
        botonLimpiar.setOnClickListener {
            Estado.limpiarRecientes()
            pintarEstado()
        }
    }

    override fun onResume() {
        super.onResume()
        if (Ajustes.consumirRecrear(this)) {
            recreate()
            return
        }
        Ajustes.consumirAppsCambiadas(this)
        MotorBloqueo.recargarReglas(this)
        if (!MotorBloqueo.estaCargado()) cargarListasEnSegundoPlano()
        autoListasIntentado = false
        autoDescargarSiHaceFalta()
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
            "dns" -> {
                if (Ajustes.dot(this)) mostrarDoTDns() else abrirPrivateDns()
            }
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
        val dotDns = modo == "dns" && Ajustes.dot(this)

        punto.setBackgroundResource(if (activo) R.drawable.punto_activo else R.drawable.punto_inactivo)
        estadoTitulo.text = when {
            modo == "root" && rootActivo -> getString(R.string.estado_root)
            activo -> getString(R.string.estado_on)
            else -> getString(R.string.estado_off)
        }

        estadoDetalle.text = when {
            modo == "vpn" && !activo && Estado.ultimoError != null -> Estado.ultimoError
            dotDns -> getString(R.string.desc_dns_dot)
            else -> descripcionModo(modo)
        }

        botonPrincipal.text = when {
            dotDns -> getString(R.string.btn_dns_dot)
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
        val porcentaje = if (consultas > 0) (bloqueadas * 100 / consultas) else 0
        numConsultas.text = consultas.toString()
        numBloqueadas.text = bloqueadas.toString()
        numPorcentaje.text = "$porcentaje%"

        textoListas.text = if (MotorBloqueo.hayListas(this)) {
            getString(R.string.listas_info, MotorBloqueo.total())
        } else {
            getString(R.string.listas_sin_descargar)
        }

        val recientes = Estado.recientes()
        textoRegistro.text = if (recientes.isEmpty()) {
            getString(R.string.registro_vacio)
        } else {
            recientes.take(15).joinToString("\n") { "• $it" }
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
        if (!esWifi()) return
        autoListasIntentado = true
        actualizarListas(silencioso = true)
    }

    private fun esWifi(): Boolean {
        return try {
            val gestor = getSystemService(ConnectivityManager::class.java)
            val red = gestor?.activeNetwork
            val capacidades = if (red != null) gestor?.getNetworkCapabilities(red) else null
            capacidades?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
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

    private fun mostrarDoTDns() {
        AlertDialog.Builder(this)
            .setTitle(R.string.dot_dns_titulo)
            .setMessage(R.string.dot_dns_msg)
            .setPositiveButton(R.string.dot_dns_ir) { _, _ ->
                modoVpn.isChecked = true
                iniciarVpn()
            }
            .setNeutralButton(R.string.dot_dns_sistema) { _, _ -> abrirPrivateDns() }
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

    private fun guardarRegla(permitir: Boolean) {
        val dominio = normalizarDominio(campoDominio.text.toString())
        if (!dominioValido(dominio)) {
            Toast.makeText(this, R.string.regla_invalida, Toast.LENGTH_SHORT).show()
            return
        }
        val prefs = Ajustes.prefs(this)
        val blanca = HashSet(prefs.getStringSet(Ajustes.CLAVE_BLANCA, emptySet()) ?: emptySet())
        val negra = HashSet(prefs.getStringSet(Ajustes.CLAVE_NEGRA, emptySet()) ?: emptySet())
        if (permitir) {
            blanca.add(dominio)
            negra.remove(dominio)
        } else {
            negra.add(dominio)
            blanca.remove(dominio)
        }
        prefs.edit()
            .putStringSet(Ajustes.CLAVE_BLANCA, blanca)
            .putStringSet(Ajustes.CLAVE_NEGRA, negra)
            .apply()
        MotorBloqueo.recargarReglas(this)
        campoDominio.setText("")
        pintarReglas()
        Toast.makeText(this, R.string.regla_anadida, Toast.LENGTH_SHORT).show()
    }

    private fun normalizarDominio(texto: String): String {
        var d = texto.trim().lowercase()
        d = d.removePrefix("http://")
        d = d.removePrefix("https://")
        d = d.substringBefore('/')
        d = d.substringBefore(':')
        d = d.trimEnd('.')
        return d
    }

    private fun dominioValido(dominio: String): Boolean {
        if (dominio.isEmpty() || dominio.length > 253) return false
        if (!dominio.contains('.')) return false
        if (dominio.startsWith('.') || dominio.contains("..")) return false
        for (c in dominio) {
            val valido = c in 'a'..'z' || c in '0'..'9' || c == '.' || c == '-' || c == '_'
            if (!valido) return false
        }
        return true
    }

    private fun pintarReglas() {
        contenedorReglas.removeAllViews()
        val prefs = Ajustes.prefs(this)
        val blanca = (prefs.getStringSet(Ajustes.CLAVE_BLANCA, emptySet()) ?: emptySet()).sorted()
        val negra = (prefs.getStringSet(Ajustes.CLAVE_NEGRA, emptySet()) ?: emptySet()).sorted()
        if (blanca.isEmpty() && negra.isEmpty()) {
            val vacio = TextView(this)
            vacio.text = getString(R.string.reglas_vacio)
            vacio.setTextColor(colorTema(R.attr.blorekTextoSuave))
            vacio.textSize = 13f
            contenedorReglas.addView(vacio)
            return
        }
        for (d in blanca) agregarFilaRegla(d, true)
        for (d in negra) agregarFilaRegla(d, false)
    }

    private fun agregarFilaRegla(dominio: String, permitir: Boolean) {
        val fila = LinearLayout(this)
        fila.orientation = LinearLayout.HORIZONTAL
        fila.gravity = Gravity.CENTER_VERTICAL
        fila.setPadding(0, dp(5), 0, dp(5))

        val etiqueta = TextView(this)
        etiqueta.text = (if (permitir) "✓ " else "⛔ ") + dominio
        etiqueta.setTextColor(getColor(if (permitir) R.color.verde else R.color.rojo))
        etiqueta.textSize = 14f
        etiqueta.layoutParams = LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        )
        fila.addView(etiqueta)

        val quitar = TextView(this)
        quitar.text = "✕"
        quitar.setTextColor(colorTema(R.attr.blorekTextoSuave))
        quitar.textSize = 18f
        quitar.setPadding(dp(12), dp(2), dp(4), dp(2))
        quitar.setOnClickListener { quitarRegla(dominio, permitir) }
        fila.addView(quitar)

        contenedorReglas.addView(fila)
    }

    private fun quitarRegla(dominio: String, eraBlanca: Boolean) {
        val prefs = Ajustes.prefs(this)
        val clave = if (eraBlanca) Ajustes.CLAVE_BLANCA else Ajustes.CLAVE_NEGRA
        val conjunto = HashSet(prefs.getStringSet(clave, emptySet()) ?: emptySet())
        conjunto.remove(dominio)
        prefs.edit().putStringSet(clave, conjunto).apply()
        MotorBloqueo.recargarReglas(this)
        pintarReglas()
    }

    private fun dp(valor: Int): Int = (valor * resources.displayMetrics.density).toInt()

    private fun colorTema(atributo: Int): Int {
        val valor = TypedValue()
        theme.resolveAttribute(atributo, valor, true)
        if (valor.resourceId != 0) return getColor(valor.resourceId)
        return valor.data
    }
}
