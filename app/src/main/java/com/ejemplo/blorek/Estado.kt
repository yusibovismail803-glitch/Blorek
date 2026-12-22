package com.ejemplo.blorek

import java.util.concurrent.atomic.AtomicLong

object Estado {

    @Volatile var activo = false
    @Volatile var pausado = false
    @Volatile var horarioSilencio = false
    @Volatile var pausaHasta: Long = 0L
    @Volatile var modo = "vpn"
    @Volatile var ultimoError: String? = null
    val consultas = AtomicLong()
    val bloqueadas = AtomicLong()

    data class Reciente(val dominio: String, val veces: Int)

    private val recientes = ArrayList<Reciente>()
    private val candado = Any()

    fun registrar(dominio: String) {
        synchronized(candado) {
            val indice = recientes.indexOfFirst { it.dominio == dominio }
            if (indice >= 0) {
                val actual = recientes.removeAt(indice)
                recientes.add(0, actual.copy(veces = actual.veces + 1))
            } else {
                recientes.add(0, Reciente(dominio, 1))
                if (recientes.size > 80) recientes.removeAt(recientes.size - 1)
            }
        }
    }

    fun recientes(): List<Reciente> = synchronized(candado) { ArrayList(recientes) }

    fun limpiarRecientes() {
        synchronized(candado) { recientes.clear() }
    }

    fun reiniciarContadores() {
        consultas.set(0)
        bloqueadas.set(0)
        limpiarRecientes()
    }
}
