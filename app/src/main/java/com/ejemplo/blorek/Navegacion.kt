package com.ejemplo.blorek

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.TextView
import java.util.WeakHashMap

internal fun acentoParaFondoOscuro(acento: Int, acentoClaro: Int): Int =
    if (Color.luminance(acento) >= 0.45f) acento else acentoClaro

internal fun acentoParaFondoClaro(acento: Int): Int {
    if (Color.luminance(acento) <= 0.21f) return acento
    return Color.rgb(
        (Color.red(acento) * 0.78f).toInt(),
        (Color.green(acento) * 0.78f).toInt(),
        (Color.blue(acento) * 0.78f).toInt()
    )
}

object Navegacion {
    const val PESTANA_PRINCIPAL = 0
    const val PESTANA_BLOQUEO = 1
    const val PESTANA_AJUSTES = 2

    private const val DURACION_COLORES = 380L
    private const val DURACION_PESTANA = 320L
    private const val EXTRA_PESTANA_ANTERIOR = "com.ejemplo.blorek.PESTANA_ANTERIOR"

    private data class ColoresTabs(val activo: Int, val inactivo: Int)

    private val animadoresColor = WeakHashMap<Activity, ValueAnimator>()
    private val transicionesPendientes = WeakHashMap<Activity, ViewTreeObserver.OnPreDrawListener>()
    private var pestanaPendiente: Pair<Class<*>, Int>? = null

    fun configurar(actividad: Activity, pestanaActual: Int) {
        val tabPrincipal = actividad.findViewById<View>(R.id.navTabPrincipal)
        val tabBloqueo = actividad.findViewById<View>(R.id.navTabBloqueo)
        val tabAjustes = actividad.findViewById<View>(R.id.navTabAjustes)
        val tabs = listOf(tabPrincipal, tabBloqueo, tabAjustes)
        val iconos = listOf(
            actividad.findViewById<ImageView>(R.id.navIconoPrincipal),
            actividad.findViewById<ImageView>(R.id.navIconoBloqueo),
            actividad.findViewById<ImageView>(R.id.navIconoAjustes)
        )
        val textos = listOf(
            actividad.findViewById<TextView>(R.id.navTextoPrincipal),
            actividad.findViewById<TextView>(R.id.navTextoBloqueo),
            actividad.findViewById<TextView>(R.id.navTextoAjustes)
        )
        val barra = actividad.findViewById<BarraNavGlass>(R.id.navGlass)

        barra.fijarTabs(tabs)
        barra.fijarEstilo(Ajustes.navEstilo(actividad), false)
        barra.fijarPosicion(pestanaActual.toFloat(), 0f)

        pintarTabs(actividad, tabs, iconos, textos, pestanaActual, false)
        tabs.forEachIndexed { indice, tab ->
            configurarToque(tab, iconos[indice])
        }

        fun ir(destino: Class<*>, nueva: Int) {
            if (nueva != pestanaActual) restablecerToques(tabs, iconos)
            abrir(actividad, destino, pestanaActual, nueva)
        }

        tabPrincipal.setOnClickListener { ir(ActividadPrincipal::class.java, PESTANA_PRINCIPAL) }
        tabBloqueo.setOnClickListener { ir(ActividadBloqueo::class.java, PESTANA_BLOQUEO) }
        tabAjustes.setOnClickListener { ir(ActividadAjustes::class.java, PESTANA_AJUSTES) }
    }

    fun aplicarEstilo(actividad: Activity, animar: Boolean) {
        val barra = actividad.findViewById<BarraNavGlass>(R.id.navGlass) ?: return
        val pestana = pestanaDe(actividad) ?: return
        val tabs = listOf(
            actividad.findViewById<View>(R.id.navTabPrincipal),
            actividad.findViewById<View>(R.id.navTabBloqueo),
            actividad.findViewById<View>(R.id.navTabAjustes)
        )
        val iconos = listOf(
            actividad.findViewById<ImageView>(R.id.navIconoPrincipal),
            actividad.findViewById<ImageView>(R.id.navIconoBloqueo),
            actividad.findViewById<ImageView>(R.id.navIconoAjustes)
        )
        val textos = listOf(
            actividad.findViewById<TextView>(R.id.navTextoPrincipal),
            actividad.findViewById<TextView>(R.id.navTextoBloqueo),
            actividad.findViewById<TextView>(R.id.navTextoAjustes)
        )
        barra.fijarEstilo(Ajustes.navEstilo(actividad), animar)
        pintarTabs(actividad, tabs, iconos, textos, pestana, animar)
    }

    private fun pestanaDe(actividad: Activity): Int? = when (actividad) {
        is ActividadPrincipal -> PESTANA_PRINCIPAL
        is ActividadBloqueo -> PESTANA_BLOQUEO
        is ActividadAjustes -> PESTANA_AJUSTES
        else -> null
    }

    fun conservarTransicionParaRecrear(actividad: Activity) {
        val anterior = consumirPestanaAnterior(actividad) ?: return
        if (anterior != pestanaDe(actividad)) {
            pestanaPendiente = actividad.javaClass to anterior
        }
    }

    fun retomarTransicion(actividad: Activity) {
        val actual = pestanaDe(actividad) ?: return
        val porIntencion = consumirPestanaAnterior(actividad)
        val porRecreacion = consumirPestanaPendiente(actividad)
        val anterior = porIntencion ?: porRecreacion ?: return
        if (anterior == actual) return
        val barra = actividad.findViewById<BarraNavGlass>(R.id.navGlass) ?: return
        val tabs = listOf(
            actividad.findViewById<View>(R.id.navTabPrincipal),
            actividad.findViewById<View>(R.id.navTabBloqueo),
            actividad.findViewById<View>(R.id.navTabAjustes)
        )
        val iconos = listOf(
            actividad.findViewById<ImageView>(R.id.navIconoPrincipal),
            actividad.findViewById<ImageView>(R.id.navIconoBloqueo),
            actividad.findViewById<ImageView>(R.id.navIconoAjustes)
        )
        val textos = listOf(
            actividad.findViewById<TextView>(R.id.navTextoPrincipal),
            actividad.findViewById<TextView>(R.id.navTextoBloqueo),
            actividad.findViewById<TextView>(R.id.navTextoAjustes)
        )
        animadoresColor.remove(actividad)?.cancel()
        barra.fijarTabs(tabs)
        barra.fijarPosicion(anterior.toFloat(), 0f)
        tabs.forEachIndexed { indice, tab -> tab.isSelected = indice == actual }
        val colores = coloresTabs(actividad, Ajustes.navEstilo(actividad))
        aplicarColores(iconos, textos, IntArray(tabs.size) { indice ->
            if (indice == anterior) colores.activo else colores.inactivo
        })
        programarTransicion(actividad, barra, tabs, iconos, textos, actual)
    }

    private fun consumirPestanaAnterior(actividad: Activity): Int? {
        val intencion = actividad.intent
        if (!intencion.hasExtra(EXTRA_PESTANA_ANTERIOR)) return null
        val anterior = intencion.getIntExtra(EXTRA_PESTANA_ANTERIOR, -1)
        intencion.removeExtra(EXTRA_PESTANA_ANTERIOR)
        return anterior.takeIf {
            it == PESTANA_PRINCIPAL || it == PESTANA_BLOQUEO || it == PESTANA_AJUSTES
        }
    }

    private fun consumirPestanaPendiente(actividad: Activity): Int? {
        val pendiente = pestanaPendiente ?: return null
        if (!pendiente.first.isInstance(actividad)) return null
        pestanaPendiente = null
        return pendiente.second
    }

    private fun programarTransicion(
        actividad: Activity,
        barra: BarraNavGlass,
        tabs: List<View>,
        iconos: List<ImageView>,
        textos: List<TextView>,
        destino: Int
    ) {
        transicionesPendientes.remove(actividad)?.let {
            barra.viewTreeObserver.removeOnPreDrawListener(it)
        }
        var programado = false
        val oyente = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (programado) return true
                programado = true
                barra.viewTreeObserver.removeOnPreDrawListener(this)
                if (transicionesPendientes[actividad] === this) {
                    transicionesPendientes.remove(actividad)
                }
                if (!actividad.isFinishing && !actividad.isDestroyed) {
                    barra.postOnAnimation {
                        if (!actividad.isFinishing && !actividad.isDestroyed) {
                            barra.animarPosicionHasta(destino.toFloat(), DURACION_PESTANA)
                            pintarTabs(
                                actividad,
                                tabs,
                                iconos,
                                textos,
                                destino,
                                true,
                                DURACION_PESTANA
                            )
                        }
                    }
                }
                return true
            }
        }
        transicionesPendientes[actividad] = oyente
        barra.viewTreeObserver.addOnPreDrawListener(oyente)
    }

    private fun pintarTabs(
        actividad: Activity,
        tabs: List<View>,
        iconos: List<ImageView>,
        textos: List<TextView>,
        actual: Int,
        animar: Boolean,
        duracion: Long = DURACION_COLORES
    ) {
        val colores = coloresTabs(actividad, Ajustes.navEstilo(actividad))
        val destinos = IntArray(tabs.size) { indice ->
            if (indice == actual) colores.activo else colores.inactivo
        }
        tabs.forEachIndexed { indice, tab ->
            tab.isSelected = indice == actual
        }

        animadoresColor.remove(actividad)?.cancel()

        if (!animar) {
            aplicarColores(iconos, textos, destinos)
            return
        }
        val inicios = IntArray(tabs.size) { indice ->
            iconos[indice].imageTintList?.defaultColor ?: textos[indice].currentTextColor
        }
        if (inicios.contentEquals(destinos)) {
            aplicarColores(iconos, textos, destinos)
            return
        }

        val evaluador = ArgbEvaluator()
        val animador = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = duracion
            interpolator = DecelerateInterpolator()
            addUpdateListener { valor ->
                if (animadoresColor[actividad] !== valor) return@addUpdateListener
                val fraccion = valor.animatedValue as Float
                for (indice in tabs.indices) {
                    val color = evaluador.evaluate(
                        fraccion,
                        inicios[indice],
                        destinos[indice]
                    ) as Int
                    iconos[indice].setImageTintList(ColorStateList.valueOf(color))
                    textos[indice].setTextColor(color)
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animadoresColor[actividad] === animation) {
                        animadoresColor.remove(actividad)
                        aplicarColores(iconos, textos, destinos)
                    }
                }
            })
        }
        animadoresColor[actividad] = animador
        animador.start()
    }

    private fun coloresTabs(actividad: Activity, estilo: String): ColoresTabs {
        val acento = colorTema(actividad, R.attr.blorekAcento)
        if (estilo == Ajustes.NAV_NEGRO) {
            val acentoClaro = colorTema(actividad, R.attr.blorekAcentoClaro)
            return ColoresTabs(
                activo = acentoParaFondoOscuro(acento, acentoClaro),
                inactivo = Color.rgb(184, 192, 210)
            )
        }
        val activo = if (Ajustes.esOscuro(actividad)) acento else acentoParaFondoClaro(acento)
        val suave = colorTema(actividad, R.attr.blorekTextoSuave)
        return ColoresTabs(activo = activo, inactivo = suave)
    }

    private fun aplicarColores(
        iconos: List<ImageView>,
        textos: List<TextView>,
        colores: IntArray
    ) {
        for (indice in iconos.indices) {
            iconos[indice].setImageTintList(ColorStateList.valueOf(colores[indice]))
            textos[indice].setTextColor(colores[indice])
        }
    }

    private fun configurarToque(tab: View, icono: ImageView) {
        tab.setOnTouchListener { _, evento ->
            when (evento.actionMasked) {
                MotionEvent.ACTION_DOWN -> animarIcono(icono, 0.86f, 70L, DecelerateInterpolator())
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    animarIcono(icono, 1f, 180L, OvershootInterpolator(1.35f))
            }
            false
        }
    }

    private fun animarIcono(icono: ImageView, escala: Float, duracion: Long, interpolador: TimeInterpolator) {
        icono.animate().cancel()
        icono.animate()
            .scaleX(escala)
            .scaleY(escala)
            .setDuration(duracion)
            .setInterpolator(interpolador)
            .start()
    }

    private fun restablecerToques(tabs: List<View>, iconos: List<ImageView>) {
        tabs.forEach { tab ->
            tab.animate().cancel()
            tab.scaleX = 1f
            tab.scaleY = 1f
        }
        iconos.forEach { icono ->
            icono.animate().cancel()
            icono.scaleX = 1f
            icono.scaleY = 1f
        }
    }

    @Suppress("DEPRECATION")
    private fun abrir(actividad: Activity, destino: Class<*>, actual: Int, nueva: Int) {
        if (nueva == actual || actividad.isFinishing || actividad.isDestroyed) return
        val intencion = Intent(actividad, destino)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_PESTANA_ANTERIOR, actual)
        actividad.startActivity(intencion)
        actividad.overridePendingTransition(0, 0)
        if (actividad !is ActividadPrincipal) {
            actividad.finish()
        }
    }

    private fun colorTema(actividad: Activity, attr: Int): Int {
        val tv = TypedValue()
        actividad.theme.resolveAttribute(attr, tv, true)
        return tv.data
    }
}
