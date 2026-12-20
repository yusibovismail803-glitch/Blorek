package com.ejemplo.blorek

import android.content.Intent
import android.service.quicksettings.TileService

class TileServicio : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        actualizarTile()
    }

    override fun onClick() {
        super.onClick()
        alternarProteccion()
    }

    private fun actualizarTile() {
        val tile = qsTile
        tile.state = if (Estado.activo) 2 else 1
        tile.label = if (Estado.activo) getString(R.string.tile_activo) else getString(R.string.tile_inactivo)
        tile.icon = android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_tile)
        tile.updateTile()
    }

    private fun alternarProteccion() {
        val intencion = Intent(this, ServicioBloqueo::class.java).apply {
            action = if (Estado.activo) ServicioBloqueo.ACCION_PARAR else ServicioBloqueo.ACCION_INICIAR
        }
        startService(intencion)
        actualizarTile()
    }
}