package com.yusibov.blorek

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews

class WidgetProveedor : AppWidgetProvider() {

    companion object {
        const val ACCION_CAMBIAR = "com.yusibov.blorek.widget.CAMBIAR"
        const val EXTRA_ID = "widgetId"
    }

    override fun onUpdate(
        contexto: Context,
        administrador: AppWidgetManager,
        ids: IntArray
    ) {
        for (id in ids) {
            actualizarWidget(contexto, administrador, id)
        }
    }

    override fun onReceive(contexto: Context, intento: Intent) {
        super.onReceive(contexto, intento)
        when (intento.action) {
            ACCION_CAMBIAR -> {
                val id = intento.getIntExtra(EXTRA_ID, -1)
                alternarProteccion(contexto)
                val administrador = AppWidgetManager.getInstance(contexto)
                actualizarWidget(contexto, administrador, id)
            }
        }
    }

    private fun actualizarWidget(contexto: Context, administrador: AppWidgetManager, id: Int) {
        val vistas = RemoteViews(contexto.packageName, R.layout.widget_blorek)

        // Color y transparencia del fondo del widget
        val colorFondo = Ajustes.widgetColor(contexto)
        val alpha = Ajustes.widgetAlpha(contexto)
        val colorConAlpha = Color.argb(alpha, Color.red(colorFondo), Color.green(colorFondo), Color.blue(colorFondo))
        vistas.setInt(R.id.widgetContenedor, "setBackgroundColor", colorConAlpha)

        vistas.setTextViewText(
            R.id.widgetEstado,
            if (Estado.activo) contexto.getString(R.string.widget_estado_on)
            else contexto.getString(R.string.widget_estado_off)
        )

        vistas.setTextViewText(
            R.id.widgetBoton,
            if (Estado.activo) contexto.getString(R.string.widget_btn_apagar)
            else contexto.getString(R.string.widget_btn_encender)
        )

        val intencion = Intent(contexto, WidgetProveedor::class.java).apply {
            action = ACCION_CAMBIAR
            putExtra(EXTRA_ID, id)
        }
        val pendiente = android.app.PendingIntent.getBroadcast(
            contexto, id, intencion,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        vistas.setOnClickPendingIntent(R.id.widgetBoton, pendiente)

        administrador.updateAppWidget(id, vistas)
    }

    private fun alternarProteccion(contexto: Context) {
        val intencion = Intent(contexto, ServicioBloqueo::class.java).apply {
            action = if (Estado.activo) ServicioBloqueo.ACCION_PARAR else ServicioBloqueo.ACCION_INICIAR
        }
        contexto.startService(intencion)
    }
}