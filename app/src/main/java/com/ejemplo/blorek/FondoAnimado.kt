package com.ejemplo.blorek

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.provider.Settings
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Choreographer
import android.view.View
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

class FondoAnimado @JvmOverloads constructor(
    contexto: Context,
    atributos: AttributeSet? = null
) : View(contexto, atributos) {

    private data class Particula(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var radio: Float,
        var fase: Float,
        var brillo: Float,
        var giro: Float
    )

    private data class Cometa(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var largo: Float,
        var vida: Float,
        var duracion: Float
    )

    private val pincelFondo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pincelParticula = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pincelTrazo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val camino = Path()

    private val estrellas = ArrayList<Particula>()
    private val copos = ArrayList<Particula>()
    private val burbujas = ArrayList<Particula>()
    private val cometas = ArrayList<Cometa>()

    private var ancho = 0
    private var alto = 0
    private var fondo = Ajustes.FONDO_ESTRELLAS
    private var oscuro = true
    private var intensidad = 60
    private var colorAcento = Color.parseColor("#FF6A1F")
    private var gradiente: LinearGradient? = null
    private var tiempo = 0f
    private var ultimoMarca = 0L
    private var corriendo = false
    private var densidad = resources.displayMetrics.density

    private val fotograma: Choreographer.FrameCallback = Choreographer.FrameCallback { marca ->
        if (!corriendo) return@FrameCallback
        val dt = if (ultimoMarca == 0L) 0.016f else ((marca - ultimoMarca) / 1_000_000f).coerceIn(0f, 0.05f)
        ultimoMarca = marca
        tiempo += dt
        actualizar(dt)
        invalidate()
        Choreographer.getInstance().postFrameCallback(fotograma)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refrescar()
    }

    override fun onDetachedFromWindow() {
        detener()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibilidad: Int) {
        super.onWindowVisibilityChanged(visibilidad)
        if (visibilidad == VISIBLE) iniciar() else detener()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        ancho = w
        alto = h
        densidad = resources.displayMetrics.density
        reconstruir()
        if (isAttachedToWindow && windowVisibility == VISIBLE) iniciar()
    }

    fun refrescar() {
        fondo = Ajustes.fondo(context)
        oscuro = Ajustes.esOscuro(context)
        intensidad = Ajustes.fondoIntensidad(context)
        densidad = resources.displayMetrics.density
        val valor = TypedValue()
        if (context.theme.resolveAttribute(R.attr.blorekAcento, valor, true)) {
            colorAcento = valor.data
        }
        reconstruir()
        if (fondo == Ajustes.FONDO_CLASICO || movimientoReducido()) detener() else iniciar()
        invalidate()
    }

    private fun reconstruir() {
        gradiente = if (fondo == Ajustes.FONDO_CLASICO || ancho <= 0 || alto <= 0) null
        else LinearGradient(0f, 0f, 0f, alto.toFloat(), coloresFondo(), null, Shader.TileMode.CLAMP)
        inicializarParticulas()
    }

    private fun coloresFondo(): IntArray = when (fondo) {
        Ajustes.FONDO_ESTRELLAS -> if (oscuro)
            intArrayOf(0xFF0B1024.toInt(), 0xFF172246.toInt(), 0xFF0D1530.toInt())
        else
            intArrayOf(0xFFDCE6FF.toInt(), 0xFFEAE3FF.toInt(), 0xFFF6EFFA.toInt())
        Ajustes.FONDO_NIEVE -> if (oscuro)
            intArrayOf(0xFF0C1B2B.toInt(), 0xFF15324B.toInt(), 0xFF1E3A54.toInt())
        else
            intArrayOf(0xFFDCEEF8.toInt(), 0xFFE8F4FC.toInt(), 0xFFF4F9FF.toInt())
        Ajustes.FONDO_AURORA -> if (oscuro)
            intArrayOf(0xFF081622.toInt(), 0xFF102A38.toInt(), 0xFF0B1D2B.toInt())
        else
            intArrayOf(0xFFDDF5F1.toInt(), 0xFFE7F0FF.toInt(), 0xFFF2EAF9.toInt())
        Ajustes.FONDO_BURBUJAS -> if (oscuro)
            intArrayOf(0xFF10162C.toInt(), 0xFF1B2247.toInt(), 0xFF131A33.toInt())
        else
            intArrayOf(0xFFEAE5FF.toInt(), 0xFFE3F0FF.toInt(), 0xFFFFF0E8.toInt())
        else -> intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.TRANSPARENT)
    }

    private fun inicializarParticulas() {
        estrellas.clear()
        copos.clear()
        burbujas.clear()
        cometas.clear()
        if (ancho <= 0 || alto <= 0 || fondo == Ajustes.FONDO_CLASICO) return
        val factor = intensidad / 100f
        val azar = Random(20261230 + ancho + alto)
        // En tema claro para estrellas: no creamos partículas animadas (solo gradiente)
        val crearParticulas = oscuro || fondo != Ajustes.FONDO_ESTRELLAS
        when (fondo) {
            Ajustes.FONDO_ESTRELLAS -> if (crearParticulas) {
                repeat(50 + (factor * 95).toInt()) {
                    estrellas.add(
                        Particula(
                            x = azar.nextFloat() * ancho,
                            y = azar.nextFloat() * alto,
                            vx = 0f,
                            vy = 0f,
                            radio = (0.6f + azar.nextFloat() * 1.9f) * densidad,
                            fase = azar.nextFloat() * 6.28f,
                            brillo = 0.35f + azar.nextFloat() * 0.65f,
                            giro = 0.6f + azar.nextFloat() * 1.8f
                        )
                    )
                }
                repeat(2 + (factor * 3).toInt()) {
                    cometas.add(nuevoCometa(azar, inicial = true))
                }
            }
            Ajustes.FONDO_NIEVE -> if (crearParticulas) {
                repeat(35 + (factor * 75).toInt()) {
                    copos.add(
                        Particula(
                            x = azar.nextFloat() * ancho,
                            y = azar.nextFloat() * alto,
                            vx = (azar.nextFloat() - 0.5f) * 14f * densidad,
                            vy = (18f + azar.nextFloat() * 42f) * densidad * (0.6f + factor),
                            radio = (1.2f + azar.nextFloat() * 3.4f) * densidad,
                            fase = azar.nextFloat() * 6.28f,
                            brillo = 0.45f + azar.nextFloat() * 0.55f,
                            giro = 0.6f + azar.nextFloat() * 1.2f
                        )
                    )
                }
            }
            Ajustes.FONDO_AURORA -> if (crearParticulas) {
                repeat(35 + (factor * 55).toInt()) {
                    estrellas.add(
                        Particula(
                            x = azar.nextFloat() * ancho,
                            y = azar.nextFloat() * alto * 0.8f,
                            vx = 0f,
                            vy = 0f,
                            radio = (0.6f + azar.nextFloat() * 1.5f) * densidad,
                            fase = azar.nextFloat() * 6.28f,
                            brillo = 0.3f + azar.nextFloat() * 0.6f,
                            giro = 0.5f + azar.nextFloat() * 1.2f
                        )
                    )
                }
            }
            Ajustes.FONDO_BURBUJAS -> if (crearParticulas) {
                repeat(18 + (factor * 38).toInt()) {
                    burbujas.add(
                        Particula(
                            x = azar.nextFloat() * ancho,
                            y = azar.nextFloat() * alto,
                            vx = (azar.nextFloat() - 0.5f) * 10f * densidad,
                            vy = -(12f + azar.nextFloat() * 26f) * densidad * (0.6f + factor),
                            radio = (4f + azar.nextFloat() * 13f) * densidad,
                            fase = azar.nextFloat() * 6.28f,
                            brillo = 0.25f + azar.nextFloat() * 0.55f,
                            giro = 0.5f + azar.nextFloat()
                        )
                    )
                }
            }
        }
    }

    private fun nuevoCometa(azar: Random, inicial: Boolean = false): Cometa {
        val velocidad = (150f + azar.nextFloat() * 170f) * densidad * (0.6f + intensidad / 100f)
        val duracion = 1.1f + azar.nextFloat() * 1.2f
        return Cometa(
            x = if (inicial) azar.nextFloat() * ancho else ancho + azar.nextFloat() * ancho * 0.4f,
            y = if (inicial) azar.nextFloat() * alto * 0.7f else -azar.nextFloat() * alto * 0.3f,
            vx = -velocidad * 0.86f,
            vy = velocidad * 0.5f,
            largo = 55f + azar.nextFloat() * 85f,
            vida = if (inicial) azar.nextFloat() * duracion else duracion,
            duracion = duracion
        )
    }

    private fun iniciar() {
        if (corriendo || fondo == Ajustes.FONDO_CLASICO || movimientoReducido() || ancho <= 0 || alto <= 0) return
        corriendo = true
        ultimoMarca = 0L
        Choreographer.getInstance().postFrameCallback(fotograma)
    }

    private fun detener() {
        if (!corriendo) return
        corriendo = false
        Choreographer.getInstance().removeFrameCallback(fotograma)
        ultimoMarca = 0L
    }

    private fun movimientoReducido(): Boolean = try {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    } catch (_: Exception) {
        false
    }

    private fun actualizar(dt: Float) {
        for (p in copos) {
            p.y += p.vy * dt
            p.x += (p.vx + sin(tiempo * p.giro + p.fase) * 12f * densidad) * dt
            if (p.y > alto + p.radio) {
                p.y = -p.radio
                p.x = Random.nextFloat() * ancho
            }
            if (p.x < -p.radio) p.x = ancho + p.radio
            else if (p.x > ancho + p.radio) p.x = -p.radio
        }
        for (p in burbujas) {
            p.y += p.vy * dt
            p.x += (p.vx + sin(tiempo * p.giro + p.fase) * 9f * densidad) * dt
            if (p.y < -p.radio) {
                p.y = alto + p.radio
                p.x = Random.nextFloat() * ancho
            }
            if (p.x < -p.radio) p.x = ancho + p.radio
            else if (p.x > ancho + p.radio) p.x = -p.radio
        }
        if (cometas.isNotEmpty()) {
            val azar = Random((tiempo * 1000).toLong())
            val factor = 0.55f + intensidad / 180f
            for (i in cometas.indices) {
                val c = cometas[i]
                c.x += c.vx * dt * factor
                c.y += c.vy * dt * factor
                c.vida -= dt
                if (c.vida <= 0f || c.x < -c.largo || c.y > alto + c.largo) {
                    cometas[i] = nuevoCometa(azar)
                }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (fondo == Ajustes.FONDO_CLASICO) return
        gradiente?.let {
            pincelFondo.shader = it
            canvas.drawRect(0f, 0f, ancho.toFloat(), alto.toFloat(), pincelFondo)
        }
        // В светлой теме для "звёзд" не рисуем анимированные частицы (звёзды/кометы) — только градиент
        val dibujarParticulas = oscuro || fondo != Ajustes.FONDO_ESTRELLAS
        when (fondo) {
            Ajustes.FONDO_ESTRELLAS -> if (dibujarParticulas) dibujarEstrellas(canvas, conCometas = true)
            Ajustes.FONDO_AURORA -> {
                dibujarAurora(canvas)
                if (dibujarParticulas) dibujarEstrellas(canvas, conCometas = false)
            }
            Ajustes.FONDO_NIEVE -> if (dibujarParticulas) dibujarNieve(canvas)
            Ajustes.FONDO_BURBUJAS -> if (dibujarParticulas) dibujarBurbujas(canvas)
        }
    }

    private fun dibujarEstrellas(canvas: Canvas, conCometas: Boolean) {
        val alfaBase = if (oscuro) 230 else 150
        val tono = if (oscuro) Color.WHITE else 0xFF3B4E8C.toInt()
        for (p in estrellas) {
            val parpadeo = 0.5f + 0.5f * sin(tiempo * p.giro + p.fase)
            val alfa = (alfaBase * p.brillo * (0.45f + 0.55f * parpadeo)).toInt().coerceIn(0, 255)
            pincelParticula.color = withAlfa(tono, alfa)
            canvas.drawCircle(p.x, p.y, p.radio * (0.8f + 0.35f * parpadeo), pincelParticula)
        }
        if (conCometas) {
            val colorCometa = if (oscuro) mezclar(Color.WHITE, colorAcento, 0.35f)
            else mezclar(0xFF2E4A9E.toInt(), colorAcento, 0.5f)
            for (c in cometas) {
                val brillo = (c.vida / c.duracion).coerceIn(0f, 1f)
                val alfa = (190f * brillo).toInt().coerceIn(0, 255)
                val division = (c.vx * c.vx + c.vy * c.vy).coerceAtLeast(1f)
                val x2 = c.x - c.vx * (c.largo / division)
                val y2 = c.y - c.vy * (c.largo / division)
                pincelTrazo.shader = LinearGradient(
                    c.x, c.y, x2, y2,
                    withAlfa(colorCometa, alfa),
                    withAlfa(colorCometa, 0),
                    Shader.TileMode.CLAMP
                )
                pincelTrazo.strokeWidth = 2.2f * densidad
                canvas.drawLine(c.x, c.y, x2, y2, pincelTrazo)
                pincelTrazo.shader = null
                pincelParticula.color = withAlfa(colorCometa, alfa)
                canvas.drawCircle(c.x, c.y, 2.4f * densidad, pincelParticula)
            }
        }
    }

    private fun dibujarAurora(canvas: Canvas) {
        coloresAurora().forEachIndexed { i, color ->
            val sinColor = withAlfa(color and 0x00FFFFFF, 0)
            pincelTrazo.shader = LinearGradient(
                0f, 0f, ancho.toFloat(), 0f,
                intArrayOf(sinColor, color, sinColor),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            pincelTrazo.strokeWidth = (95f + i * 28f) * densidad
            camino.reset()
            val yBase = alto * (0.18f + i * 0.19f)
            val paso = max(24f, ancho / 12f)
            var x = 0f
            var primero = true
            val amplitud = (42f + 26f * (0.5f + intensidad / 140f)) * densidad
            while (x <= ancho + paso) {
                val y = yBase + sin(x * 0.0045f + tiempo * (0.45f + i * 0.18f) + i * 1.7f) * amplitud
                if (primero) {
                    camino.moveTo(x, y)
                    primero = false
                } else {
                    camino.lineTo(x, y)
                }
                x += paso
            }
            canvas.drawPath(camino, pincelTrazo)
        }
        pincelTrazo.shader = null
    }

    private fun coloresAurora(): IntArray = if (oscuro)
        intArrayOf(
            withAlfa(0xFF4DE0C4.toInt(), 46),
            withAlfa(0xFF8E7BFF.toInt(), 42),
            withAlfa(colorAcento, 34)
        )
    else
        intArrayOf(
            withAlfa(0xFF22B8A6.toInt(), 50),
            withAlfa(0xFF7B61FF.toInt(), 40),
            withAlfa(colorAcento, 28)
        )

    private fun dibujarNieve(canvas: Canvas) {
        val color = if (oscuro) Color.WHITE else 0xFF6E9CC4.toInt()
        for (p in copos) {
            val alfa = (205f * p.brillo).toInt().coerceIn(40, 235)
            pincelParticula.color = withAlfa(color, alfa)
            canvas.drawCircle(p.x, p.y, p.radio, pincelParticula)
            if (p.radio > 2.6f * densidad) {
                pincelTrazo.shader = null
                pincelTrazo.color = withAlfa(color, (alfa * 0.7f).toInt())
                pincelTrazo.strokeWidth = max(1f, 0.9f * densidad)
                for (k in 0 until 3) {
                    val angulo = k * Math.PI / 3.0 + tiempo * 0.4 + p.fase
                    val dx = cos(angulo).toFloat() * p.radio * 1.9f
                    val dy = sin(angulo).toFloat() * p.radio * 1.9f
                    canvas.drawLine(p.x - dx, p.y - dy, p.x + dx, p.y + dy, pincelTrazo)
                }
            }
        }
    }

    private fun dibujarBurbujas(canvas: Canvas) {
        val base = if (oscuro) Color.WHITE else colorAcento
        for (p in burbujas) {
            val alfa = (150f * p.brillo).toInt().coerceIn(25, 170)
            pincelParticula.color = withAlfa(base, alfa / 4)
            canvas.drawCircle(p.x, p.y, p.radio, pincelParticula)
            pincelTrazo.shader = null
            pincelTrazo.color = withAlfa(mezclar(base, colorAcento, 0.4f), alfa)
            pincelTrazo.strokeWidth = 1.2f * densidad
            canvas.drawCircle(p.x, p.y, p.radio, pincelTrazo)
            pincelParticula.color = withAlfa(Color.WHITE, (alfa * 0.9f).toInt())
            canvas.drawCircle(
                p.x - p.radio * 0.3f,
                p.y - p.radio * 0.3f,
                max(1f, p.radio * 0.16f),
                pincelParticula
            )
        }
    }

    private fun withAlfa(color: Int, alfa: Int): Int =
        (alfa.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)

    private fun mezclar(a: Int, b: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val ar = (a ushr 16) and 0xFF
        val ag = (a ushr 8) and 0xFF
        val ab = a and 0xFF
        val br = (b ushr 16) and 0xFF
        val bg = (b ushr 8) and 0xFF
        val bb = b and 0xFF
        return Color.rgb(
            (ar + (br - ar) * k).toInt(),
            (ag + (bg - ag) * k).toInt(),
            (ab + (bb - ab) * k).toInt()
        )
    }
}
