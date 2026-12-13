package com.ejemplo.blorek

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class ReceptorAcciones : BroadcastReceiver() {

    companion object {
        const val ACCION_ENCENDER = "com.ejemplo.blorek.accion.ENCENDER"
        const val ACCION_APAGAR = "com.ejemplo.blorek.accion.APAGAR"
    }

    override fun onReceive(contexto: Context, intencion: Intent?) {
        when (intencion?.action) {
            ACCION_ENCENDER -> {
                if (!Ajustes.prefs(contexto).getBoolean(Ajustes.CLAVE_CONSENTIDO, false)) return
                val servicio = Intent(contexto, ServicioBloqueo::class.java)
                    .setAction(ServicioBloqueo.ACCION_INICIAR)
                try {
                    if (Build.VERSION.SDK_INT >= 26) {
                        contexto.startForegroundService(servicio)
                    } else {
                        contexto.startService(servicio)
                    }
                } catch (e: Exception) {
                    // El sistema puede bloquear el arranque en segundo plano; se puede
                    // volver a encender desde la app.
                }
            }
            ACCION_APAGAR -> {
                try {
                    contexto.startService(
                        Intent(contexto, ServicioBloqueo::class.java)
                            .setAction(ServicioBloqueo.ACCION_PARAR)
                    )
                } catch (e: Exception) {
                    // nada
                }
            }
        }
    }
}
