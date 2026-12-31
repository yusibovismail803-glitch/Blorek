package com.ejemplo.blorek

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.util.Calendar
import java.util.Locale

object Ajustes {

    const val PREFS = "blorek"

    const val CLAVE_MODO = "modo"
    const val CLAVE_TEMA = "tema"
    const val CLAVE_ACENTO = "acento"
    const val CLAVE_IDIOMA = "idioma"
    const val CLAVE_DNS = "dns_upstream"
    const val CLAVE_DOT = "dot_activo"
    const val CLAVE_DOT_PROVEEDOR = "dot_proveedor"
    const val CLAVE_DOT_FALLBACK = "dot_fallback"
    const val CLAVE_APPS = "apps_excluidas"
    const val CLAVE_APPS_CAMBIADAS = "apps_cambiadas"
    const val CLAVE_BLANCA = "blanca"
    const val CLAVE_NEGRA = "negra"
    const val CLAVE_CONSENTIDO = "vpn_consentido"
    const val CLAVE_INTRO = "intro_visto"
    const val CLAVE_ROOT_ACTIVO = "root_activo"
    const val CLAVE_RECREAR = "recrear"
    const val CLAVE_PAUSA_HASTA = "pausa_hasta"
    const val CLAVE_HORARIO_ACTIVO = "horario_activo"
    const val CLAVE_HORARIO_INICIO = "horario_inicio"
    const val CLAVE_HORARIO_FIN = "horario_fin"
    // Nuevas claves
    const val CLAVE_VPN_IPV6 = "vpn_ipv6_enabled"
    const val CLAVE_IP_BLOCKLIST = "ip_blocklist_enabled"
    const val CLAVE_DOH_BLOCK = "doh_block_enabled"
    const val CLAVE_MODO_POR_APP = "mode_per_app"
    const val CLAVE_APPS_FILTRAR = "apps_filtrar"
    const val CLAVE_AUTO_UPDATE = "auto_update_enabled"
    const val CLAVE_AUTO_UPDATE_INTERVAL = "auto_update_interval"
    const val CLAVE_ULTIMA_ACTUALIZACION = "ultima_actualizacion_listas"
    const val CLAVE_AUTO_UPDATE_WIFI = "auto_update_wifi_only"
    const val CLAVE_AUTO_UPDATE_CHARGING = "auto_update_charging_only"
    const val CLAVE_WIDGET_COLOR = "widget_color"
    const val CLAVE_WIDGET_ALPHA = "widget_alpha"
    const val CLAVE_FONDO = "fondo_animado"
    const val CLAVE_FONDO_INTENSIDAD = "fondo_intensidad"

    const val FONDO_CLASICO = "clasico"
    const val FONDO_ESTRELLAS = "estrellas"
    const val FONDO_NIEVE = "nieve"
    const val FONDO_AURORA = "aurora"
    const val FONDO_BURBUJAS = "burbujas"

    const val CLAVE_NAV_ESTILO = "nav_estilo"
    const val NAV_LIQUIDO = "liquido"
    const val NAV_CRISTAL = "cristal"
    const val NAV_NEGRO = "negro"
    const val NAV_TEMA = "tema"
    // Профили (сценарии): дом, работа и т.д.
    const val CLAVE_PERFIL_ACTIVO = "perfil_activo"
    const val CLAVE_PERFILES_NOMBRES = "perfiles_nombres"
    const val PREFIJO_PERFIL = "perfil_"

    const val PERFIL_POR_DEFECTO = "por_defecto"

    fun prefs(contexto: Context): SharedPreferences =
        contexto.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun modo(contexto: Context): String = prefs(contexto).getString(CLAVE_MODO, "vpn") ?: "vpn"
    fun tema(contexto: Context): String = prefs(contexto).getString(CLAVE_TEMA, "sistema") ?: "sistema"
    fun acento(contexto: Context): String {
        val valor = prefs(contexto).getString(CLAVE_ACENTO, "violeta") ?: "violeta"
        return if (valor == "naranja" || valor == "azul") valor else "violeta"
    }
    fun idioma(contexto: Context): String = prefs(contexto).getString(CLAVE_IDIOMA, "sistema") ?: "sistema"
    fun dns(contexto: Context): String = prefs(contexto).getString(CLAVE_DNS, "1.1.1.1") ?: "1.1.1.1"
    fun dot(contexto: Context): Boolean = prefs(contexto).getBoolean(CLAVE_DOT, true)
    fun dotProveedor(contexto: Context): String =
        prefs(contexto).getString(CLAVE_DOT_PROVEEDOR, "cloudflare") ?: "cloudflare"
    fun dotFallback(contexto: Context): Boolean =
        prefs(contexto).getBoolean(CLAVE_DOT_FALLBACK, true)
    
    // Nuevas opciones
    fun vpnIpv6(contexto: Context): Boolean = prefs(contexto).getBoolean(CLAVE_VPN_IPV6, false)
    fun ipBlocklist(contexto: Context): Boolean = prefs(contexto).getBoolean(CLAVE_IP_BLOCKLIST, true)
    fun dohBlock(contexto: Context): Boolean = prefs(contexto).getBoolean(CLAVE_DOH_BLOCK, true)
    fun modoPorApp(contexto: Context): Boolean = prefs(contexto).getBoolean(CLAVE_MODO_POR_APP, false)
    fun appsFiltrar(contexto: Context): Set<String> = prefs(contexto).getStringSet(CLAVE_APPS_FILTRAR, emptySet()) ?: emptySet()
    fun autoUpdate(contexto: Context): Boolean = prefs(contexto).getBoolean(CLAVE_AUTO_UPDATE, false)
    fun autoUpdateInterval(contexto: Context): String =
        prefs(contexto).getString(CLAVE_AUTO_UPDATE_INTERVAL, "24h") ?: "24h"

    fun widgetColor(contexto: Context): Int = prefs(contexto).getInt(CLAVE_WIDGET_COLOR, -16711936) // 0xFF6A1F naranja
    fun widgetAlpha(contexto: Context): Int = prefs(contexto).getInt(CLAVE_WIDGET_ALPHA, 255)

    fun fondo(contexto: Context): String {
        val valor = prefs(contexto).getString(CLAVE_FONDO, FONDO_ESTRELLAS) ?: FONDO_ESTRELLAS
        return if (valor in fondosDisponibles()) valor else FONDO_ESTRELLAS
    }

    fun setFondo(contexto: Context, valor: String) {
        prefs(contexto).edit().putString(CLAVE_FONDO, valor).apply()
    }

    fun fondoIntensidad(contexto: Context): Int =
        prefs(contexto).getInt(CLAVE_FONDO_INTENSIDAD, 60).coerceIn(15, 100)

    fun setFondoIntensidad(contexto: Context, valor: Int) {
        prefs(contexto).edit().putInt(CLAVE_FONDO_INTENSIDAD, valor.coerceIn(15, 100)).apply()
    }

    fun fondosDisponibles(): List<String> = listOf(
        FONDO_CLASICO,
        FONDO_ESTRELLAS,
        FONDO_NIEVE,
        FONDO_AURORA,
        FONDO_BURBUJAS
    )

    fun nombreFondo(contexto: Context, valor: String): String = when (valor) {
        FONDO_CLASICO -> contexto.getString(R.string.fondo_clasico)
        FONDO_NIEVE -> contexto.getString(R.string.fondo_nieve)
        FONDO_AURORA -> contexto.getString(R.string.fondo_aurora)
        FONDO_BURBUJAS -> contexto.getString(R.string.fondo_burbujas)
        else -> contexto.getString(R.string.fondo_estrellas)
    }

    fun navEstilosDisponibles(): List<String> = listOf(
        NAV_LIQUIDO,
        NAV_CRISTAL,
        NAV_NEGRO,
        NAV_TEMA
    )

    fun navEstilo(contexto: Context): String {
        val valor = prefs(contexto).getString(CLAVE_NAV_ESTILO, NAV_LIQUIDO) ?: NAV_LIQUIDO
        return if (valor in navEstilosDisponibles()) valor else NAV_LIQUIDO
    }

    fun setNavEstilo(contexto: Context, valor: String) {
        val seguro = if (valor in navEstilosDisponibles()) valor else NAV_LIQUIDO
        prefs(contexto).edit().putString(CLAVE_NAV_ESTILO, seguro).apply()
    }

    fun intervaloActualizacionMs(contexto: Context): Long = when (autoUpdateInterval(contexto)) {
        "12h" -> 12L * 60 * 60 * 1000
        "weekly" -> 7L * 24 * 60 * 60 * 1000
        else -> 24L * 60 * 60 * 1000
    }

    fun debeActualizarListas(contexto: Context): Boolean {
        if (!autoUpdate(contexto)) return false
        val ultima = prefs(contexto).getLong(CLAVE_ULTIMA_ACTUALIZACION, 0L)
        if (ultima <= 0L) return true
        return System.currentTimeMillis() - ultima >= intervaloActualizacionMs(contexto)
    }

    fun marcarListasActualizadas(contexto: Context) {
        prefs(contexto).edit()
            .putLong(CLAVE_ULTIMA_ACTUALIZACION, System.currentTimeMillis())
            .apply()
    }

    fun marcarFuenteOk(contexto: Context, id: String) {
        prefs(contexto).edit()
            .putLong("fuente_ok_$id", System.currentTimeMillis())
            .remove("fuente_err_$id")
            .apply()
    }

    fun marcarFuenteError(contexto: Context, id: String, mensaje: String) {
        prefs(contexto).edit()
            .putLong("fuente_err_t_$id", System.currentTimeMillis())
            .putString("fuente_err_$id", mensaje.take(120))
            .apply()
    }

    fun estadoFuente(contexto: Context, id: String): Pair<Long, String?> {
        val p = prefs(contexto)
        val ok = p.getLong("fuente_ok_$id", 0L)
        val err = p.getString("fuente_err_$id", null)
        val errT = p.getLong("fuente_err_t_$id", 0L)
        return if (err != null && errT >= ok) Pair(errT, err) else Pair(ok, null)
    }

    fun esOscuro(contexto: Context): Boolean {
        return when (tema(contexto)) {
            "claro" -> false
            "oscuro" -> true
            else -> (contexto.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
    }

    fun estilo(contexto: Context): Int {
        val oscuro = esOscuro(contexto)
        val acento = acento(contexto)
        return when {
            acento == "violeta" && oscuro -> R.style.Tema_Blorek_Oscuro_Violeta
            acento == "violeta" -> R.style.Tema_Blorek_Claro_Violeta
            acento == "azul" && oscuro -> R.style.Tema_Blorek_Oscuro_Azul
            acento == "azul" -> R.style.Tema_Blorek_Claro_Azul
            oscuro -> R.style.Tema_Blorek_Oscuro
            else -> R.style.Tema_Blorek_Claro
        }
    }

    fun aplicarTema(actividad: Activity) {
        actividad.setTheme(estilo(actividad))
    }

    fun contextoConIdioma(base: Context): Context {
        val etiqueta = idioma(base)
        if (etiqueta == "sistema") {
            val sistema = base.resources.configuration.locales
            if (sistema.size() > 0) Locale.setDefault(sistema[0])
            return base
        }
        val locale = Locale.forLanguageTag(etiqueta)
        Locale.setDefault(locale)
        val configuracion = Configuration(base.resources.configuration)
        configuracion.setLocale(locale)
        configuracion.setLayoutDirection(locale)
        return base.createConfigurationContext(configuracion)
    }

    fun marcarRecrear(contexto: Context) {
        prefs(contexto).edit().putBoolean(CLAVE_RECREAR, true).apply()
    }

    fun consumirRecrear(contexto: Context): Boolean {
        val p = prefs(contexto)
        if (!p.getBoolean(CLAVE_RECREAR, false)) return false
        p.edit().putBoolean(CLAVE_RECREAR, false).apply()
        return true
    }

    fun appsExcluidas(contexto: Context): MutableSet<String> {
        val guardadas = prefs(contexto).getStringSet(CLAVE_APPS, emptySet()) ?: emptySet()
        return HashSet(guardadas)
    }

    fun guardarAppsExcluidas(contexto: Context, apps: Set<String>) {
        prefs(contexto).edit()
            .putStringSet(CLAVE_APPS, HashSet(apps))
            .putBoolean(CLAVE_APPS_CAMBIADAS, true)
            .apply()
    }

    fun consumirAppsCambiadas(contexto: Context): Boolean {
        val p = prefs(contexto)
        if (!p.getBoolean(CLAVE_APPS_CAMBIADAS, false)) return false
        p.edit().putBoolean(CLAVE_APPS_CAMBIADAS, false).apply()
        return true
    }

    fun idiomasSoportados(): List<String> = listOf("sistema", "ru", "en", "es", "de", "fr", "uk", "zh")

    fun nombreIdioma(etiqueta: String): String = when (etiqueta) {
        "ru" -> "Русский"
        "en" -> "English"
        "es" -> "Español"
        "de" -> "Deutsch"
        "fr" -> "Français"
        "uk" -> "Українська"
        "zh" -> "中文"
        else -> etiqueta
    }

    // Setters para nuevas opciones
    fun setVpnIpv6(contexto: Context, valor: Boolean) {
        prefs(contexto).edit().putBoolean(CLAVE_VPN_IPV6, valor).apply()
    }

    fun setIpBlocklist(contexto: Context, valor: Boolean) {
        prefs(contexto).edit().putBoolean(CLAVE_IP_BLOCKLIST, valor).apply()
    }

    fun setDohBlock(contexto: Context, valor: Boolean) {
        prefs(contexto).edit().putBoolean(CLAVE_DOH_BLOCK, valor).apply()
    }

    fun setModoPorApp(contexto: Context, valor: Boolean) {
        prefs(contexto).edit().putBoolean(CLAVE_MODO_POR_APP, valor).apply()
    }

    fun setAppsFiltrar(contexto: Context, apps: Set<String>) {
        prefs(contexto).edit()
            .putStringSet(CLAVE_APPS_FILTRAR, HashSet(apps))
            .putBoolean(CLAVE_APPS_CAMBIADAS, true)
            .apply()
    }

    fun setAutoUpdate(contexto: Context, valor: Boolean) {
        prefs(contexto).edit().putBoolean(CLAVE_AUTO_UPDATE, valor).apply()
    }

    fun setAutoUpdateInterval(contexto: Context, intervalo: String) {
        prefs(contexto).edit().putString(CLAVE_AUTO_UPDATE_INTERVAL, intervalo).apply()
    }

    fun autoUpdateWifiOnly(contexto: Context): Boolean = prefs(contexto).getBoolean(CLAVE_AUTO_UPDATE_WIFI, true)
    fun autoUpdateChargingOnly(contexto: Context): Boolean = prefs(contexto).getBoolean(CLAVE_AUTO_UPDATE_CHARGING, false)
    fun setAutoUpdateWifiOnly(contexto: Context, valor: Boolean) {
        prefs(contexto).edit().putBoolean(CLAVE_AUTO_UPDATE_WIFI, valor).apply()
    }
    fun setAutoUpdateChargingOnly(contexto: Context, valor: Boolean) {
        prefs(contexto).edit().putBoolean(CLAVE_AUTO_UPDATE_CHARGING, valor).apply()
    }

    fun pausaHasta(contexto: Context): Long =
        prefs(contexto).getLong(CLAVE_PAUSA_HASTA, 0L)

    fun estaPausado(contexto: Context): Boolean =
        pausaHasta(contexto) > System.currentTimeMillis()

    fun pausarPor(contexto: Context, minutos: Int) {
        val hasta = if (minutos <= 0) 0L else System.currentTimeMillis() + minutos * 60_000L
        prefs(contexto).edit().putLong(CLAVE_PAUSA_HASTA, hasta).apply()
    }

    fun reanudar(contexto: Context) {
        prefs(contexto).edit().putLong(CLAVE_PAUSA_HASTA, 0L).apply()
    }

    fun horarioActivo(contexto: Context): Boolean =
        prefs(contexto).getBoolean(CLAVE_HORARIO_ACTIVO, false)

    fun horarioInicio(contexto: Context): Int =
        prefs(contexto).getInt(CLAVE_HORARIO_INICIO, 23 * 60).coerceIn(0, 24 * 60 - 1)

    fun horarioFin(contexto: Context): Int =
        prefs(contexto).getInt(CLAVE_HORARIO_FIN, 7 * 60).coerceIn(0, 24 * 60 - 1)

    fun setHorarioActivo(contexto: Context, valor: Boolean) {
        prefs(contexto).edit().putBoolean(CLAVE_HORARIO_ACTIVO, valor).apply()
    }

    fun setHorarioInicio(contexto: Context, minutos: Int) {
        prefs(contexto).edit().putInt(CLAVE_HORARIO_INICIO, minutos.coerceIn(0, 24 * 60 - 1)).apply()
    }

    fun setHorarioFin(contexto: Context, minutos: Int) {
        prefs(contexto).edit().putInt(CLAVE_HORARIO_FIN, minutos.coerceIn(0, 24 * 60 - 1)).apply()
    }

    fun enHorarioSilencio(contexto: Context, ahora: Long = System.currentTimeMillis()): Boolean {
        if (!horarioActivo(contexto)) return false
        val inicio = horarioInicio(contexto)
        val fin = horarioFin(contexto)
        if (inicio == fin) return false
        val calendario = Calendar.getInstance().apply { timeInMillis = ahora }
        val minuto = calendario.get(Calendar.HOUR_OF_DAY) * 60 + calendario.get(Calendar.MINUTE)
        return if (inicio < fin) {
            minuto >= inicio && minuto < fin
        } else {
            minuto >= inicio || minuto < fin
        }
    }

    // ---------- Профили (сценарии) ----------
    fun perfilActivo(contexto: Context): String {
        return prefs(contexto).getString(CLAVE_PERFIL_ACTIVO, PERFIL_POR_DEFECTO) ?: PERFIL_POR_DEFECTO
    }

    fun setPerfilActivo(contexto: Context, id: String) {
        prefs(contexto).edit().putString(CLAVE_PERFIL_ACTIVO, id).apply()
    }

    data class Perfil(
        val id: String,
        val nombre: String,
        val modo: String,
        val dns: String,
        val dot: Boolean,
        val dotProveedor: String,
        val dotFallback: Boolean,
        val ipBlocklist: Boolean,
        val dohBlock: Boolean,
        val modoPorApp: Boolean,
        val appsFiltrar: Set<String>,
        val autoUpdate: Boolean,
        val autoUpdateInterval: String
    )

    fun perfilesLista(contexto: Context): List<Perfil> {
        val prefs = prefs(contexto)
        val nombres = prefs.getStringSet(CLAVE_PERFILES_NOMBRES, emptySet()) ?: emptySet()
        val resultado = mutableListOf<Perfil>()
        for (id in nombres) {
            resultado.add(leerPerfil(contexto, id))
        }
        // Если профилей нет, создаём базовый «по умолчанию»
        if (resultado.isEmpty()) {
            resultado.add(Perfil(
                id = PERFIL_POR_DEFECTO,
                nombre = contexto.getString(R.string.perfil_por_defecto),
                modo = prefs.getString(CLAVE_MODO, "vpn") ?: "vpn",
                dns = prefs.getString(CLAVE_DNS, "1.1.1.1") ?: "1.1.1.1",
                dot = prefs.getBoolean(CLAVE_DOT, true),
                dotProveedor = prefs.getString(CLAVE_DOT_PROVEEDOR, "cloudflare") ?: "cloudflare",
                dotFallback = prefs.getBoolean(CLAVE_DOT_FALLBACK, true),
                ipBlocklist = prefs.getBoolean(CLAVE_IP_BLOCKLIST, true),
                dohBlock = prefs.getBoolean(CLAVE_DOH_BLOCK, true),
                modoPorApp = prefs.getBoolean(CLAVE_MODO_POR_APP, false),
                appsFiltrar = prefs.getStringSet(CLAVE_APPS_FILTRAR, emptySet()) ?: emptySet(),
                autoUpdate = prefs.getBoolean(CLAVE_AUTO_UPDATE, false),
                autoUpdateInterval = prefs.getString(CLAVE_AUTO_UPDATE_INTERVAL, "24h") ?: "24h"
            ))
            setPerfilesGuardados(contexto, resultado)
        }
        return resultado
    }

    private fun setPerfilesGuardados(contexto: Context, perfiles: List<Perfil>) {
        val prefs = prefs(contexto)
        val nombres = perfiles.map { it.id }.toSet()
        prefs.edit()
            .putStringSet(CLAVE_PERFILES_NOMBRES, nombres)
            .apply()
        for (p in perfiles) {
            guardarPerfil(contexto, p)
        }
    }

    private fun clavePerfil(id: String): String = "$PREFIJO_PERFIL$id"

    fun leerPerfil(contexto: Context, id: String): Perfil {
        val prefs = prefs(contexto)
        val p = prefs.getString(clavePerfil(id), null) ?: return perfilVacio(contexto, id)
        val partes = p.split("|||")
        fun campo(i: Int, def: String = "") = if (i < partes.size) partes[i] else def
        return Perfil(
            id = id,
            nombre = campo(0, id),
            modo = campo(1, "vpn"),
            dns = campo(2, "1.1.1.1"),
            dot = campo(3, "true").toBoolean(),
            dotProveedor = campo(4, "cloudflare"),
            dotFallback = campo(5, "true").toBoolean(),
            ipBlocklist = campo(6, "true").toBoolean(),
            dohBlock = campo(7, "true").toBoolean(),
            modoPorApp = campo(8, "false").toBoolean(),
            appsFiltrar = campo(9, "").split(",").filter { it.isNotEmpty() }.toSet(),
            autoUpdate = campo(10, "false").toBoolean(),
            autoUpdateInterval = campo(11, "24h")
        )
    }

    fun guardarPerfil(contexto: Context, p: Perfil) {
        val linea = buildString {
            append(p.nombre).append("|||")
            append(p.modo).append("|||")
            append(p.dns).append("|||")
            append(p.dot).append("|||")
            append(p.dotProveedor).append("|||")
            append(p.dotFallback).append("|||")
            append(p.ipBlocklist).append("|||")
            append(p.dohBlock).append("|||")
            append(p.modoPorApp).append("|||")
            append(p.appsFiltrar.joinToString(",")).append("|||")
            append(p.autoUpdate).append("|||")
            append(p.autoUpdateInterval)
        }
        prefs(contexto).edit().putString(clavePerfil(p.id), linea).apply()
        val nombres = prefs(contexto).getStringSet(CLAVE_PERFILES_NOMBRES, emptySet()) ?: emptySet()
        prefs(contexto).edit().putStringSet(CLAVE_PERFILES_NOMBRES, nombres + p.id).apply()
    }

    fun crearPerfil(contexto: Context, nombre: String, id: String) {
        val actual = perfilActivo(contexto)
        val base = leerPerfil(contexto, actual)
        val nuevo = base.copy(id = id, nombre = nombre)
        guardarPerfil(contexto, nuevo)
        setPerfilActivo(contexto, id)
    }

    fun eliminarPerfil(contexto: Context, id: String) {
        if (id == PERFIL_POR_DEFECTO) return
        prefs(contexto).edit().remove(clavePerfil(id)).apply()
        val nombres = prefs(contexto).getStringSet(CLAVE_PERFILES_NOMBRES, emptySet()) ?: emptySet()
        val nuevos = nombres - id
        prefs(contexto).edit().putStringSet(CLAVE_PERFILES_NOMBRES, nuevos).apply()
        if (perfilActivo(contexto) == id) {
            setPerfilActivo(contexto, PERFIL_POR_DEFECTO)
        }
    }

    fun aplicarPerfil(contexto: Context, p: Perfil) {
        prefs(contexto).edit()
            .putString(CLAVE_MODO, p.modo)
            .putString(CLAVE_DNS, p.dns)
            .putBoolean(CLAVE_DOT, p.dot)
            .putString(CLAVE_DOT_PROVEEDOR, p.dotProveedor)
            .putBoolean(CLAVE_DOT_FALLBACK, p.dotFallback)
            .putBoolean(CLAVE_IP_BLOCKLIST, p.ipBlocklist)
            .putBoolean(CLAVE_DOH_BLOCK, p.dohBlock)
            .putBoolean(CLAVE_MODO_POR_APP, p.modoPorApp)
            .putStringSet(CLAVE_APPS_FILTRAR, p.appsFiltrar)
            .putBoolean(CLAVE_AUTO_UPDATE, p.autoUpdate)
            .putString(CLAVE_AUTO_UPDATE_INTERVAL, p.autoUpdateInterval)
            .putString(CLAVE_PERFIL_ACTIVO, p.id)
            .apply()
    }

    private fun perfilVacio(contexto: Context, id: String): Perfil = Perfil(
        id = id,
        nombre = id,
        modo = "vpn",
        dns = "1.1.1.1",
        dot = true,
        dotProveedor = "cloudflare",
        dotFallback = true,
        ipBlocklist = true,
        dohBlock = true,
        modoPorApp = false,
        appsFiltrar = emptySet(),
        autoUpdate = false,
        autoUpdateInterval = "24h"
    )
}
