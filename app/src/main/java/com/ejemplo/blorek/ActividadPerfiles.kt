package com.ejemplo.blorek

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

class ActividadPerfiles : Activity() {

    private lateinit var lista: ListView
    private lateinit var botonNuevo: Button
    private lateinit var adaptador: AdaptadorPerfiles

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Ajustes.contextoConIdioma(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.actividad_perfiles)
        Pantalla.adaptar(this, findViewById(R.id.contenidoPantalla))

        lista = findViewById(R.id.listaPerfiles)
        botonNuevo = findViewById(R.id.botonNuevoPerfil)

        adaptador = AdaptadorPerfiles(this)
        lista.adapter = adaptador

        botonNuevo.setOnClickListener { pedirNombreYCrear() }

        // Двойной тап — применить профиль
        lista.setOnItemClickListener { _, _, posicion, _ ->
            val item = adaptador.getItem(posicion) ?: return@setOnItemClickListener
            val perfil = item.perfil
            Ajustes.aplicarPerfil(this, perfil)
            Ajustes.setPerfilActivo(this, perfil.id)
            MotorBloqueo.cargar(this, forzar = true)
            Toast.makeText(
                this,
                getString(R.string.perfil_aplicado, perfil.nombre),
                Toast.LENGTH_SHORT
            ).show()
            adaptador.avisarCambio()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        adaptador.avisarCambio()
    }

    private fun pedirNombreYCrear() {
        val entrada = android.widget.EditText(this)
        entrada.hint = getString(R.string.perfil_nombre_hint)
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.perfil_nuevo))
            .setView(entrada)
            .setPositiveButton(getString(R.string.perfil_crear)) { _, _ ->
                val nombre = entrada.text.toString().trim()
                if (nombre.isEmpty()) {
                    Toast.makeText(this, getString(R.string.regla_invalida), Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val id = nombre.lowercase().replace(Regex("\\s+"), "_")
                Ajustes.crearPerfil(this, nombre, id)
                adaptador.avisarCambio()
            }
            .setNegativeButton(getString(R.string.cancelar), null)
            .show()
    }

    private data class PerfilItem(val perfil: Ajustes.Perfil, val esActivo: Boolean)

    private fun perfilesItems(): List<PerfilItem> {
        val activo = Ajustes.perfilActivo(this)
        return Ajustes.perfilesLista(this).map {
            PerfilItem(it, it.id == activo)
        }
    }

    private inner class AdaptadorPerfiles(val contexto: ActividadPerfiles) :
        ArrayAdapter<PerfilItem>(contexto, 0, perfilesItems()) {

        fun avisarCambio() {
            clear()
            addAll(perfilesItems())
            notifyDataSetChanged()
        }

        override fun getView(posicion: Int, vista: View?, grupo: ViewGroup): View {
            val item = getItem(posicion)!!
            var fila = vista
            if (fila == null) {
                fila = LayoutInflater.from(contexto).inflate(android.R.layout.simple_list_item_2, grupo, false)
            }
            val texto1 = fila.findViewById<TextView>(android.R.id.text1)
            val texto2 = fila.findViewById<TextView>(android.R.id.text2)
            texto1.text = if (item.esActivo) "${item.perfil.nombre}  (${getString(R.string.perfil_aplicado).take(20)})" else item.perfil.nombre
            texto2.text = when (item.perfil.modo) {
                "vpn" -> getString(R.string.modo_vpn)
                "dns" -> getString(R.string.modo_dns)
                "root" -> getString(R.string.modo_root)
                else -> item.perfil.modo
            } + " · " + item.perfil.dns
            val valor = TypedValue()
            val atributo = if (item.esActivo) R.attr.blorekAcento else R.attr.blorekTexto
            if (contexto.theme.resolveAttribute(atributo, valor, true)) {
                texto1.setTextColor(valor.data)
            }
            val suave = TypedValue()
            if (contexto.theme.resolveAttribute(R.attr.blorekTextoSuave, suave, true)) {
                texto2.setTextColor(suave.data)
            }
            // Контекстное меню: удалить профиль
            fila.setOnLongClickListener {
                if (item.perfil.id == Ajustes.PERFIL_POR_DEFECTO) {
                    Toast.makeText(contexto, getString(R.string.perfil_no_eliminar_por_defecto), Toast.LENGTH_SHORT).show()
                } else {
                    pedirConfirmacionEliminar(item.perfil)
                }
                true
            }
            return fila
        }
    }

    private fun pedirConfirmacionEliminar(perfil: Ajustes.Perfil) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.perfil_eliminar))
            .setMessage(getString(R.string.perfil_eliminar_msg, perfil.nombre))
            .setPositiveButton(getString(R.string.ok)) { _, _ ->
                Ajustes.eliminarPerfil(this, perfil.id)
                adaptador.avisarCambio()
            }
            .setNegativeButton(getString(R.string.cancelar), null)
            .show()
    }
}
