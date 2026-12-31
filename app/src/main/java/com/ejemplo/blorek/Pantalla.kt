package com.ejemplo.blorek

import android.app.Activity
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.LinearLayout

object Pantalla {
    fun adaptar(actividad: Activity, contenido: View) {
        val nav = actividad.findViewById<View>(R.id.navInferior)
        limitarAncho(actividad, contenido)
        if (nav != null) limitarAncho(actividad, nav)
        aplicarInsets(contenido, nav)
        actividad.findViewById<FondoAnimado>(R.id.fondoAnimado)?.refrescar()
    }

    private fun limitarAncho(actividad: Activity, contenido: View) {
        val densidad = actividad.resources.displayMetrics.density
        val anchoMaximo = actividad.resources.getDimensionPixelSize(R.dimen.ancho_max_contenido)
        val anchoActual = (actividad.resources.configuration.screenWidthDp * densidad).toInt()
        if (anchoActual > anchoMaximo) {
            val parametros = contenido.layoutParams
            parametros.width = anchoMaximo
            if (parametros is FrameLayout.LayoutParams) {
                parametros.gravity = Gravity.CENTER_HORIZONTAL
            } else if (parametros is LinearLayout.LayoutParams) {
                parametros.gravity = Gravity.CENTER_HORIZONTAL
            }
            contenido.layoutParams = parametros
        }
    }

    private fun aplicarInsets(contenido: View, nav: View?) {
        if (Build.VERSION.SDK_INT < 35) return
        val inicial = intArrayOf(
            contenido.paddingLeft,
            contenido.paddingTop,
            contenido.paddingRight,
            contenido.paddingBottom
        )
        contenido.setOnApplyWindowInsetsListener { vista, insets ->
            val barras = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            vista.setPadding(
                inicial[0] + barras.left,
                inicial[1] + barras.top,
                inicial[2] + barras.right,
                inicial[3] + if (nav == null) barras.bottom else 0
            )
            insets
        }
        contenido.requestApplyInsets()
        if (nav != null) {
            val inicialNav = intArrayOf(
                nav.paddingLeft,
                nav.paddingTop,
                nav.paddingRight,
                nav.paddingBottom
            )
            nav.setOnApplyWindowInsetsListener { vista, insets ->
                val barras = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                vista.setPadding(
                    inicialNav[0] + barras.left,
                    inicialNav[1],
                    inicialNav[2] + barras.right,
                    inicialNav[3] + barras.bottom
                )
                insets
            }
            nav.requestApplyInsets()
        }
    }
}
