package com.ejemplo.blorek

import android.app.Activity
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowInsets

object Pantalla {
    fun adaptar(actividad: Activity, contenido: View) {
        limitarAncho(actividad, contenido)
        aplicarInsets(contenido)
    }

    private fun limitarAncho(actividad: Activity, contenido: View) {
        val densidad = actividad.resources.displayMetrics.density
        val anchoMaximo = actividad.resources.getDimensionPixelSize(R.dimen.ancho_max_contenido)
        val anchoActual = (actividad.resources.configuration.screenWidthDp * densidad).toInt()
        if (anchoActual > anchoMaximo) {
            val parametros = contenido.layoutParams
            parametros.width = anchoMaximo
            if (parametros is android.widget.FrameLayout.LayoutParams) {
                parametros.gravity = Gravity.CENTER_HORIZONTAL
            }
            contenido.layoutParams = parametros
        }
    }

    private fun aplicarInsets(contenido: View) {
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
                inicial[3] + barras.bottom
            )
            insets
        }
        contenido.requestApplyInsets()
    }
}
