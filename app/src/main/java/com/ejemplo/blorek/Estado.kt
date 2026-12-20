package com.ejemplo.blorek

import java.util.concurrent.atomic.AtomicLong

object Estado {

    @Volatile var activo = false
    @Volatile var pausado = false
    @Volatile var pausaHasta: Long = 0L
    @Volatile var modo = "vpn"
    @Volatile var ultimoError: String? = null
    val consultas = AtomicLong()
    val bloqueadas = AtomicLong()

    private val recientes = ArrayList<String>()
    private val candado = Any()

    fun registrar(dominio: String) {
        synchronized(candado) {
            if (recientes.isNotEmpty() && recientes[0] == dominio) return
            if (recientes.size >= 80) recientes.removeAt(recientes.size - 1)
            recientes.add(0, dominio)
        }
    }

    fun recientes(): List<String> = synchronized(candado) { ArrayList(recientes) }

    fun limpiarRecientes() {
        synchronized(candado) { recientes.clear() }
    }

    fun reiniciarContadores() {
        consultas.set(0)
        bloqueadas.set(0)
        limpiarRecientes()
    }
}
