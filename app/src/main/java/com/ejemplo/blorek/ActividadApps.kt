package com.ejemplo.blorek

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import java.util.concurrent.Executors

class ActividadApps : Activity() {

    private data class AppInfo(
        val paquete: String,
        val etiqueta: String,
        val icono: Drawable?
    )

    private lateinit var campoBuscar: EditText
    private lateinit var textoSeleccion: TextView
    private lateinit var listaApps: ListView
    private lateinit var textoVacio: TextView
    private lateinit var botonListo: Button
    private lateinit var tituloApps: TextView
    private lateinit var notaApps: TextView

    private val trabajador = Executors.newSingleThreadExecutor()
    private val seleccionadas = HashSet<String>()
    private var todos: List<AppInfo> = emptyList()
    private var adaptador: AdaptadorApps? = null
    private var modoFiltrar = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Ajustes.contextoConIdioma(newBase))
    }

    override fun onCreate(estado: Bundle?) {
        Ajustes.aplicarTema(this)
        super.onCreate(estado)
        setContentView(R.layout.actividad_apps)
        Pantalla.adaptar(this, findViewById(R.id.contenidoPantalla))
        enlazarVistas()

        modoFiltrar = intent.getBooleanExtra("modo_filtrar", false)
        if (modoFiltrar) {
            tituloApps.setText(R.string.apps_filtrar_titulo)
            notaApps.setText(R.string.apps_filtrar_nota)
            seleccionadas.addAll(Ajustes.appsFiltrar(this))
        } else {
            seleccionadas.addAll(Ajustes.appsExcluidas(this))
        }

        findViewById<ImageButton>(R.id.botonAtras).setOnClickListener { finish() }
        botonListo.setOnClickListener { finish() }

        campoBuscar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                // nada
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filtrar()
            }

            override fun afterTextChanged(s: Editable?) {
                // nada
            }
        })

        listaApps.setOnItemClickListener { _, _, position, _ ->
            val item = adaptador?.getItem(position) as? AppInfo ?: return@setOnItemClickListener
            if (seleccionadas.contains(item.paquete)) {
                seleccionadas.remove(item.paquete)
            } else {
                seleccionadas.add(item.paquete)
            }
            if (modoFiltrar) {
                Ajustes.setAppsFiltrar(this, seleccionadas)
            } else {
                Ajustes.guardarAppsExcluidas(this, seleccionadas)
            }
            adaptador?.notifyDataSetChanged()
            actualizarContador()
        }

        actualizarContador()
        cargarApps()
    }

    private fun enlazarVistas() {
        campoBuscar = findViewById(R.id.campoBuscar)
        textoSeleccion = findViewById(R.id.textoSeleccion)
        listaApps = findViewById(R.id.listaApps)
        textoVacio = findViewById(R.id.textoVacio)
        botonListo = findViewById(R.id.botonListo)
        tituloApps = findViewById(R.id.tituloApps)
        notaApps = findViewById(R.id.notaApps)
    }

    private fun cargarApps() {
        trabajador.execute {
            val intento = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
            val resueltos = try {
                packageManager.queryIntentActivities(intento, 0)
            } catch (e: Exception) {
                emptyList()
            }
            val vistos = HashSet<String>()
            val lista = ArrayList<AppInfo>()
            for (resuelto in resueltos) {
                val paquete = resuelto.activityInfo?.packageName ?: continue
                if (paquete == packageName) continue
                if (!vistos.add(paquete)) continue
                val etiqueta = try {
                    resuelto.loadLabel(packageManager).toString()
                } catch (e: Exception) {
                    paquete
                }
                val icono = try {
                    resuelto.loadIcon(packageManager)
                } catch (e: Exception) {
                    null
                }
                lista.add(AppInfo(paquete, etiqueta, icono))
            }
            lista.sortBy { it.etiqueta.lowercase() }
            runOnUiThread {
                todos = lista
                val nuevo = AdaptadorApps(lista)
                adaptador = nuevo
                listaApps.adapter = nuevo
                listaApps.setEmptyView(textoVacio)
                filtrar()
            }
        }
    }

    private fun filtrar() {
        val consulta = campoBuscar.text.toString().trim().lowercase()
        val filtrados = if (consulta.isEmpty()) {
            todos
        } else {
            todos.filter {
                it.etiqueta.lowercase().contains(consulta) ||
                    it.paquete.lowercase().contains(consulta)
            }
        }
        adaptador?.actualizar(filtrados)
    }

    private fun actualizarContador() {
        val recurso = if (modoFiltrar) R.string.apps_filtrar_count else R.string.apps_excluidas_count
        textoSeleccion.text = getString(recurso, seleccionadas.size)
    }

    override fun onDestroy() {
        trabajador.shutdownNow()
        super.onDestroy()
    }

    private inner class AdaptadorApps(private var datos: List<AppInfo>) : BaseAdapter() {
        override fun getCount(): Int = datos.size
        override fun getItem(position: Int): Any = datos[position]
        override fun getItemId(position: Int): Long = datos[position].paquete.hashCode().toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val vista = convertView ?: layoutInflater.inflate(R.layout.fila_app, parent, false)
            val item = datos[position]
            vista.findViewById<ImageView>(R.id.iconoApp).setImageDrawable(
                item.icono ?: resources.getDrawable(android.R.drawable.sym_def_app_icon, theme)
            )
            vista.findViewById<TextView>(R.id.etiquetaApp).text = item.etiqueta
            vista.findViewById<TextView>(R.id.paqueteApp).text = item.paquete
            vista.findViewById<CheckBox>(R.id.checkApp).isChecked =
                seleccionadas.contains(item.paquete)
            return vista
        }

        fun actualizar(nuevos: List<AppInfo>) {
            datos = nuevos
            notifyDataSetChanged()
        }
    }
}
