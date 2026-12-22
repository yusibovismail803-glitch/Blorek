package com.ejemplo.blorek

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

object Notificaciones {

    const val CANAL = "blorek_estado"
    const val ID_ACTIVA = 4101
    const val ID_APAGADA = 4102

    private fun localizado(contexto: Context): Context =
        Ajustes.contextoConIdioma(contexto)

    fun crearCanal(contexto: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ctx = localizado(contexto)
            val gestor = ctx.getSystemService(NotificationManager::class.java)
            val canal = NotificationChannel(
                CANAL,
                ctx.getString(R.string.nombre_app),
                NotificationManager.IMPORTANCE_LOW
            )
            canal.description = ctx.getString(R.string.lema)
            canal.setShowBadge(false)
            gestor.createNotificationChannel(canal)
        }
    }

    private fun abrirApp(contexto: Context): PendingIntent =
        PendingIntent.getActivity(
            contexto,
            0,
            Intent(contexto, ActividadPrincipal::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun accion(contexto: Context, accion: String, codigo: Int): PendingIntent =
        PendingIntent.getBroadcast(
            contexto,
            codigo,
            Intent(contexto, ReceptorAcciones::class.java).setAction(accion),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun abrirAjustes(contexto: Context): PendingIntent =
        PendingIntent.getActivity(
            contexto,
            4,
            Intent(contexto, ActividadAjustes::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    @Suppress("DEPRECATION")
    fun activa(
        contexto: Context,
        texto: String,
        pausada: Boolean = false,
        porHorario: Boolean = false
    ): Notification {
        val ctx = localizado(contexto)
        val constructor = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(ctx, CANAL)
        } else {
            Notification.Builder(ctx)
        }
        val titulo = when {
            porHorario -> ctx.getString(R.string.estado_pausado_horario)
            pausada -> ctx.getString(R.string.estado_pausado)
            else -> ctx.getString(R.string.estado_on)
        }
        val accionPausa = when {
            porHorario -> Notification.Action.Builder(
                android.R.drawable.ic_menu_more,
                ctx.getString(R.string.btn_horario),
                abrirAjustes(contexto)
            ).build()
            pausada -> Notification.Action.Builder(
                android.R.drawable.ic_media_play,
                ctx.getString(R.string.btn_reanudar),
                accion(contexto, ReceptorAcciones.ACCION_REANUDAR, 3)
            ).build()
            else -> Notification.Action.Builder(
                android.R.drawable.ic_media_pause,
                ctx.getString(R.string.btn_pausar),
                accion(contexto, ReceptorAcciones.ACCION_PAUSAR, 3)
            ).build()
        }
        return constructor
            .setContentTitle(titulo)
            .setContentText(texto)
            .setSmallIcon(R.drawable.ic_escudo)
            .setContentIntent(abrirApp(contexto))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(accionPausa)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                ctx.getString(R.string.btn_off),
                accion(contexto, ReceptorAcciones.ACCION_APAGAR, 1)
            )
            .build()
    }

    @Suppress("DEPRECATION")
    fun apagada(contexto: Context): Notification {
        val ctx = localizado(contexto)
        val constructor = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(ctx, CANAL)
        } else {
            Notification.Builder(ctx)
        }
        return constructor
            .setContentTitle(ctx.getString(R.string.estado_off))
            .setContentText(ctx.getString(R.string.pie))
            .setSmallIcon(R.drawable.ic_escudo)
            .setContentIntent(abrirApp(contexto))
            .setOngoing(false)
            .setAutoCancel(false)
            .addAction(
                android.R.drawable.ic_media_play,
                ctx.getString(R.string.btn_on),
                accion(contexto, ReceptorAcciones.ACCION_ENCENDER, 2)
            )
            .build()
    }

    fun quitarActiva(contexto: Context) {
        try {
            contexto.getSystemService(NotificationManager::class.java).cancel(ID_ACTIVA)
        } catch (e: Exception) {
            // nada
        }
    }

    fun quitarApagada(contexto: Context) {
        try {
            contexto.getSystemService(NotificationManager::class.java).cancel(ID_APAGADA)
        } catch (e: Exception) {
            // nada
        }
    }

    fun mostrarApagada(contexto: Context) {
        if (!Ajustes.prefs(contexto).getBoolean(Ajustes.CLAVE_CONSENTIDO, false)) return
        crearCanal(contexto)
        try {
            contexto.getSystemService(NotificationManager::class.java)
                .notify(ID_APAGADA, apagada(contexto))
        } catch (e: Exception) {
            // nada
        }
    }
}
