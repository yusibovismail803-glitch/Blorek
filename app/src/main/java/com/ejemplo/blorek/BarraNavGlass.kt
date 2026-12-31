package com.ejemplo.blorek

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.min

class BarraNavGlass @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val densidad = resources.displayMetrics.density
    private val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pincelBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val camino = Path()
    private val caminoIndicador = Path()
    private val rect = RectF()
    private val rectIndicador = RectF()
    private val rectHalo = RectF()
    private val matrizShader = Matrix()
    private val cacheFondo = HashMap<String, ShadersFondo>()
    private val cacheIndicador = HashMap<String, ShadersIndicador>()
    private var radioEsquina = 26f * densidad

    private class ShadersFondo(
        val base: Shader,
        val brillo: Shader?,
        val acento: Shader?,
        val luz: Shader?,
        val borde: Shader?
    )

    private class ShadersIndicador(
        val relleno: Shader?,
        val luz: Shader?,
        val borde: Shader?,
        val ancho: Float,
        val alto: Float
    )

    private var tabs: List<View> = emptyList()
    private var estiloActual = Ajustes.NAV_LIQUIDO
    private var estiloAnterior: String? = null
    private var mezclaEstilo = 1f
    private var animEstilo: ValueAnimator? = null
    private var animPosicion: ValueAnimator? = null
    private var posicion = 0f
    private var estiramiento = 0f

    private var oscuro = false
    private var acento = Color.parseColor("#FF6A1F")
    private var acentoClaro = Color.parseColor("#FF8A3D")
    private var superficie = Color.DKGRAY
    private var superficieAlta = Color.GRAY
    private var borde = Color.GRAY

    init {
        setWillNotDraw(false)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radioEsquina)
            }
        }
        clipToOutline = false
        resolverColores()
    }

    fun fijarTabs(lista: List<View>) {
        tabs = lista
        invalidate()
    }

    fun fijarEstilo(estilo: String, animar: Boolean) {
        if (estilo == estiloActual && estiloAnterior == null) {
            invalidate()
            return
        }
        val animEnCurso = animEstilo != null
        val progreso = mezclaEstilo.coerceIn(0f, 1f)
        val anteriorPrevio = estiloAnterior
        animEstilo?.let {
            animEstilo = null
            it.cancel()
        }
        if (!animar) {
            estiloAnterior = null
            estiloActual = estilo
            mezclaEstilo = 1f
            resolverColores()
            invalidate()
            return
        }
        val inicio: Float
        if (animEnCurso && anteriorPrevio != null) {
            when {
                estilo == estiloActual -> inicio = progreso
                estilo == anteriorPrevio -> {
                    estiloAnterior = estiloActual
                    estiloActual = estilo
                    inicio = 1f - progreso
                }
                else -> {
                    estiloActual = estilo
                    inicio = progreso
                }
            }
        } else {
            if (estilo == estiloActual) {
                estiloAnterior = null
                mezclaEstilo = 1f
                invalidate()
                return
            }
            estiloAnterior = estiloActual
            estiloActual = estilo
            inicio = 0f
        }
        val resto = 1f - inicio
        if (resto <= 0.001f) {
            estiloAnterior = null
            estiloActual = estilo
            mezclaEstilo = 1f
            invalidate()
            return
        }
        mezclaEstilo = inicio
        val anim = ValueAnimator.ofFloat(inicio, 1f).apply {
            duration = (380L * resto).toLong().coerceAtLeast(80L)
            interpolator = DecelerateInterpolator()
            addUpdateListener { valor ->
                if (animEstilo === valor) {
                    mezclaEstilo = valor.animatedValue as Float
                    invalidate()
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animEstilo === animation) {
                        animEstilo = null
                        estiloAnterior = null
                        mezclaEstilo = 1f
                        invalidate()
                    }
                }
            })
        }
        animEstilo = anim
        anim.start()
    }

    fun fijarPosicion(nuevaPosicion: Float, nuevoEstiramiento: Float) {
        cancelarAnimacionPosicion()
        if (nuevaPosicion == posicion && nuevoEstiramiento == estiramiento) return
        posicion = nuevaPosicion
        estiramiento = nuevoEstiramiento.coerceIn(0f, 1f)
        invalidate()
    }

    fun animarPosicionHasta(destino: Float, duracion: Long) {
        val tope = (tabs.size - 1).coerceAtLeast(0).toFloat()
        val objetivo = destino.coerceIn(0f, tope)
        if (abs(objetivo - posicion) < 0.001f) {
            fijarPosicion(objetivo, 0f)
            return
        }
        cancelarAnimacionPosicion()
        val origen = posicion
        val anim = ValueAnimator.ofFloat(origen, objetivo).apply {
            duration = duracion.coerceAtLeast(1L)
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener { valor ->
                if (animPosicion === valor) {
                    posicion = valor.animatedValue as Float
                    invalidate()
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animPosicion === animation) {
                        animPosicion = null
                        posicion = objetivo
                        invalidate()
                    }
                }
            })
        }
        animPosicion = anim
        anim.start()
    }

    private fun cancelarAnimacionPosicion() {
        val anim = animPosicion ?: return
        animPosicion = null
        anim.cancel()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        radioEsquina = min(26f * densidad, min(w, h) / 2f)
        cacheFondo.clear()
        cacheIndicador.clear()
        invalidateOutline()
    }

    override fun onDetachedFromWindow() {
        animEstilo?.let {
            animEstilo = null
            it.cancel()
        }
        cancelarAnimacionPosicion()
        super.onDetachedFromWindow()
    }

    private fun resolverColores() {
        oscuro = Ajustes.esOscuro(context)
        acento = colorTema(R.attr.blorekAcento, acento)
        acentoClaro = colorTema(R.attr.blorekAcentoClaro, acento)
        superficie = colorTema(R.attr.blorekSuperficie, superficie)
        superficieAlta = colorTema(R.attr.blorekSuperficieAlta, superficieAlta)
        borde = colorTema(R.attr.blorekBorde, borde)
        cacheFondo.clear()
        cacheIndicador.clear()
    }

    private fun colorTema(attr: Int, porDefecto: Int): Int {
        val valor = TypedValue()
        return if (context.theme.resolveAttribute(attr, valor, true)) valor.data else porDefecto
    }

    override fun onDraw(canvas: Canvas) {
        val ancho = width.toFloat()
        val alto = height.toFloat()
        if (ancho <= 0f || alto <= 0f) return
        val anchoBorde = 1f * densidad
        val margen = 0.5f * anchoBorde
        rect.set(margen, margen, ancho - margen, alto - margen)
        pincel.shader = null
        pincel.style = Paint.Style.FILL
        pincel.color = superficie
        canvas.drawRoundRect(rect, radioEsquina, radioEsquina, pincel)
        pincelBorde.shader = null
        pincelBorde.style = Paint.Style.STROKE
        pincelBorde.strokeWidth = anchoBorde
        pincelBorde.color = borde
        canvas.drawRoundRect(rect, radioEsquina, radioEsquina, pincelBorde)
        val cantidad = if (tabs.size <= 0) 3 else tabs.size
        val margenTab = 4f * densidad
        val anchoTab = (ancho - 2f * margenTab) / cantidad.toFloat()
        val izquierda = posicion * anchoTab + margenTab
        rectIndicador.set(izquierda, margenTab, izquierda + anchoTab, alto - margenTab)
        val radioIndicador = (radioEsquina - margenTab).coerceAtLeast(0f)
        pincel.color = conAlfa(acento, 0x38)
        canvas.drawRoundRect(rectIndicador, radioIndicador, radioIndicador, pincel)
        pincelBorde.strokeWidth = anchoBorde
        pincelBorde.color = conAlfa(acentoClaro, 0x73)
        canvas.drawRoundRect(rectIndicador, radioIndicador, radioIndicador, pincelBorde)
    }

    private fun dibujarConAlfa(canvas: Canvas, estilo: String, alfa: Float) {
        val capa = (alfa.coerceIn(0f, 1f) * 255f).toInt()
        if (capa <= 0) return
        val guardado = canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), capa)
        dibujarEstilo(canvas, estilo)
        canvas.restoreToCount(guardado)
    }

    private fun dibujarEstilo(canvas: Canvas, estilo: String) {
        when (estilo) {
            Ajustes.NAV_LIQUIDO -> dibujarLiquido(canvas)
            Ajustes.NAV_CRISTAL -> dibujarCristal(canvas)
            Ajustes.NAV_NEGRO -> dibujarNegro(canvas)
            else -> dibujarTema(canvas)
        }
    }

    private fun dibujarLiquido(canvas: Canvas) {
        val sh = shadersFondo(Ajustes.NAV_LIQUIDO)
        dibujarDegradado(canvas, sh.base)

        val guardado = canvas.save()
        canvas.clipPath(camino)
        pincel.style = Paint.Style.FILL
        pincel.shader = sh.brillo
        canvas.drawPath(camino, pincel)
        pincel.shader = sh.acento
        canvas.drawPath(camino, pincel)
        pincel.shader = sh.luz
        canvas.drawPath(camino, pincel)
        pincel.shader = null
        canvas.restoreToCount(guardado)

        pincelBorde.style = Paint.Style.STROKE
        pincelBorde.strokeWidth = 1.2f * densidad
        pincelBorde.shader = sh.borde
        canvas.drawPath(camino, pincelBorde)
        pincelBorde.shader = null
        dibujarIndicador(canvas, Ajustes.NAV_LIQUIDO)
    }

    private fun dibujarCristal(canvas: Canvas) {
        val ancho = width.toFloat()
        val alto = height.toFloat()
        val sh = shadersFondo(Ajustes.NAV_CRISTAL)
        dibujarDegradado(canvas, sh.base)

        val guardado = canvas.save()
        canvas.clipPath(camino)
        pincel.style = Paint.Style.FILL
        pincel.shader = sh.brillo
        canvas.drawPath(camino, pincel)
        pincel.shader = sh.acento
        canvas.drawPath(camino, pincel)
        pincel.shader = null
        canvas.restoreToCount(guardado)

        pincelBorde.style = Paint.Style.STROKE
        pincelBorde.strokeWidth = 1f * densidad
        pincelBorde.shader = null
        pincelBorde.color = if (oscuro) conAlfa(borde, 210) else Color.argb(220, 255, 255, 255)
        canvas.drawPath(camino, pincelBorde)
        pincelBorde.color = if (oscuro) Color.argb(42, 255, 255, 255) else Color.argb(90, 90, 110, 150)
        val guardadoBorde = canvas.save()
        canvas.clipRect(0f, alto * 0.48f, ancho, alto)
        canvas.drawPath(camino, pincelBorde)
        canvas.restoreToCount(guardadoBorde)
        dibujarIndicador(canvas, Ajustes.NAV_CRISTAL)
    }

    private fun dibujarNegro(canvas: Canvas) {
        val sh = shadersFondo(Ajustes.NAV_NEGRO)
        dibujarDegradado(canvas, sh.base)

        val guardado = canvas.save()
        canvas.clipPath(camino)
        pincel.style = Paint.Style.FILL
        pincel.shader = sh.brillo
        canvas.drawPath(camino, pincel)
        pincel.shader = null
        canvas.restoreToCount(guardado)

        pincelBorde.style = Paint.Style.STROKE
        pincelBorde.strokeWidth = 1f * densidad
        pincelBorde.shader = null
        pincelBorde.color = Color.argb(48, 255, 255, 255)
        canvas.drawPath(camino, pincelBorde)
        dibujarIndicador(canvas, Ajustes.NAV_NEGRO)
    }

    private fun dibujarTema(canvas: Canvas) {
        val sh = shadersFondo(Ajustes.NAV_TEMA)
        dibujarDegradado(canvas, sh.base)
        val guardado = canvas.save()
        canvas.clipPath(camino)
        pincel.style = Paint.Style.FILL
        pincel.shader = sh.brillo
        canvas.drawPath(camino, pincel)
        pincel.shader = null
        canvas.restoreToCount(guardado)

        pincelBorde.style = Paint.Style.STROKE
        pincelBorde.strokeWidth = 1f * densidad
        pincelBorde.shader = null
        pincelBorde.color = conAlfa(borde, 230)
        canvas.drawPath(camino, pincelBorde)
        dibujarIndicador(canvas, Ajustes.NAV_TEMA)
    }

    private fun dibujarDegradado(canvas: Canvas, shader: Shader) {
        pincel.style = Paint.Style.FILL
        pincel.shader = shader
        canvas.drawPath(camino, pincel)
        pincel.shader = null
    }

    private fun shadersFondo(estilo: String): ShadersFondo {
        cacheFondo[estilo]?.let { return it }
        val ancho = width.toFloat()
        val alto = height.toFloat()
        val sh = when (estilo) {
            Ajustes.NAV_LIQUIDO -> ShadersFondo(
                base = LinearGradient(
                    0f, 0f, ancho, alto,
                    if (oscuro) intArrayOf(
                        Color.argb(228, 82, 102, 150),
                        Color.argb(212, 34, 43, 65),
                        Color.argb(228, 15, 20, 36)
                    ) else intArrayOf(
                        Color.argb(232, 255, 255, 255),
                        Color.argb(200, 228, 240, 255),
                        Color.argb(220, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                ),
                brillo = LinearGradient(
                    0f, 0f, ancho * 0.35f, alto * 0.7f,
                    if (oscuro) intArrayOf(
                        Color.argb(115, 255, 255, 255),
                        Color.argb(24, 255, 255, 255),
                        Color.argb(0, 255, 255, 255)
                    ) else intArrayOf(
                        Color.argb(225, 255, 255, 255),
                        Color.argb(45, 255, 255, 255),
                        Color.argb(0, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                ),
                acento = RadialGradient(
                    ancho * 0.82f, alto * 0.12f, ancho * 0.62f,
                    intArrayOf(conAlfa(acento, if (oscuro) 46 else 32), conAlfa(acento, 0)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                ),
                luz = RadialGradient(
                    ancho * 0.12f, alto * 0.92f, ancho * 0.5f,
                    intArrayOf(
                        if (oscuro) Color.argb(38, 200, 225, 255) else Color.argb(74, 255, 255, 255),
                        Color.argb(0, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                ),
                borde = LinearGradient(
                    0f, 0f, ancho, alto,
                    if (oscuro) intArrayOf(
                        Color.argb(215, 255, 255, 255),
                        Color.argb(48, 255, 255, 255),
                        Color.argb(125, 255, 255, 255)
                    ) else intArrayOf(
                        Color.argb(255, 255, 255, 255),
                        Color.argb(105, 100, 120, 160),
                        Color.argb(235, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            )
            Ajustes.NAV_CRISTAL -> ShadersFondo(
                base = LinearGradient(
                    0f, 0f, 0f, alto,
                    if (oscuro) intArrayOf(
                        Color.argb(226, 44, 51, 62),
                        Color.argb(208, 25, 29, 37)
                    ) else intArrayOf(
                        Color.argb(232, 255, 255, 255),
                        Color.argb(206, 240, 243, 248)
                    ),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                ),
                brillo = LinearGradient(
                    0f, 0f, 0f, alto * 0.55f,
                    intArrayOf(
                        if (oscuro) Color.argb(42, 255, 255, 255) else Color.argb(120, 255, 255, 255),
                        Color.argb(0, 255, 255, 255)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                ),
                acento = RadialGradient(
                    ancho * 0.78f, alto * 0.85f, ancho * 0.55f,
                    intArrayOf(conAlfa(acento, if (oscuro) 24 else 20), conAlfa(acento, 0)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                ),
                luz = null,
                borde = null
            )
            Ajustes.NAV_NEGRO -> ShadersFondo(
                base = LinearGradient(
                    0f, 0f, 0f, alto,
                    intArrayOf(Color.rgb(12, 13, 17), Color.rgb(25, 27, 34)),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                ),
                brillo = LinearGradient(
                    0f, 0f, 0f, alto * 0.5f,
                    intArrayOf(Color.argb(34, 255, 255, 255), Color.argb(0, 255, 255, 255)),
                    null,
                    Shader.TileMode.CLAMP
                ),
                acento = null,
                luz = null,
                borde = null
            )
            else -> ShadersFondo(
                base = LinearGradient(
                    0f, 0f, 0f, alto,
                    intArrayOf(
                        conAlfa(superficieAlta, if (oscuro) 250 else 248),
                        conAlfa(superficie, if (oscuro) 250 else 248)
                    ),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                ),
                brillo = LinearGradient(
                    0f, 0f, 0f, alto * 0.5f,
                    intArrayOf(
                        if (oscuro) Color.argb(26, 255, 255, 255) else Color.argb(90, 255, 255, 255),
                        Color.argb(0, 255, 255, 255)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                ),
                acento = null,
                luz = null,
                borde = null
            )
        }
        cacheFondo[estilo] = sh
        return sh
    }

    private fun calcularIndicador() {
        val ancho = width.toFloat()
        val alto = height.toFloat()
        val margen = 5f * densidad
        val izquierda: Float
        val derecha: Float
        if (tabs.size >= 3 && tabs.all { it.width > 0 }) {
            val tope = (tabs.size - 1).toFloat()
            val p = posicion.coerceIn(0f, tope)
            val i0 = p.toInt().coerceIn(0, tabs.size - 1)
            val i1 = min(i0 + 1, tabs.size - 1)
            val f = p - i0
            izquierda = tabs[i0].left + (tabs[i1].left - tabs[i0].left) * f
            derecha = tabs[i0].right + (tabs[i1].right - tabs[i0].right) * f
        } else {
            val anchoTab = ancho / 3f
            val centro = anchoTab * (posicion.coerceIn(0f, 2f) + 0.5f)
            izquierda = centro - anchoTab / 2f
            derecha = centro + anchoTab / 2f
        }
        val centro = (izquierda + derecha) / 2f
        val anchoBase = (derecha - izquierda) - margen * 2f
        val extra = anchoBase * 0.12f * estiramiento
        val anchoIndicador = (anchoBase + extra).coerceAtMost(ancho - margen * 2f)
        val margenVertical = margen + 1.5f * densidad * estiramiento
        rectIndicador.set(
            centro - anchoIndicador / 2f,
            margenVertical,
            centro + anchoIndicador / 2f,
            alto - margenVertical
        )
        val radio = min(rectIndicador.height(), rectIndicador.width()) * 0.42f
        caminoIndicador.reset()
        caminoIndicador.addRoundRect(rectIndicador, radio, radio, Path.Direction.CW)
    }

    private fun dibujarIndicador(canvas: Canvas, estilo: String) {
        calcularIndicador()
        val ancho = rectIndicador.width()
        val alto = rectIndicador.height()
        val sh = shadersIndicador(estilo, ancho, alto)
        matrizShader.setTranslate(rectIndicador.left, rectIndicador.top)
        sh.relleno?.setLocalMatrix(matrizShader)
        sh.luz?.setLocalMatrix(matrizShader)
        sh.borde?.setLocalMatrix(matrizShader)
        val guardado = canvas.save()
        canvas.clipPath(camino)
        when (estilo) {
            Ajustes.NAV_LIQUIDO -> {
                for (i in 2 downTo 1) {
                    val expansion = i * 3.5f * densidad * (0.45f + estiramiento * 0.55f)
                    rectHalo.set(rectIndicador)
                    rectHalo.inset(-expansion, -expansion * 0.55f)
                    pincel.style = Paint.Style.FILL
                    pincel.shader = null
                    pincel.color = conAlfa(acento, if (oscuro) 16 - i * 4 else 20 - i * 5)
                    canvas.drawRoundRect(rectHalo, rectHalo.height() * 0.42f, rectHalo.height() * 0.42f, pincel)
                }
                pincel.style = Paint.Style.FILL
                pincel.shader = sh.relleno
                canvas.drawPath(caminoIndicador, pincel)
                pincel.shader = sh.luz
                canvas.drawPath(caminoIndicador, pincel)
                pincel.shader = null
                pincelBorde.style = Paint.Style.STROKE
                pincelBorde.strokeWidth = 1.2f * densidad
                pincelBorde.shader = null
                pincelBorde.color = if (oscuro) Color.argb(175, 255, 255, 255) else Color.argb(245, 255, 255, 255)
                canvas.drawPath(caminoIndicador, pincelBorde)
                pincelBorde.shader = sh.borde
                canvas.drawPath(caminoIndicador, pincelBorde)
                pincelBorde.shader = null
            }
            Ajustes.NAV_CRISTAL -> {
                pincel.style = Paint.Style.FILL
                pincel.shader = sh.relleno
                canvas.drawPath(caminoIndicador, pincel)
                pincel.shader = sh.luz
                canvas.drawPath(caminoIndicador, pincel)
                pincel.shader = null
                pincelBorde.style = Paint.Style.STROKE
                pincelBorde.strokeWidth = 1.1f * densidad
                pincelBorde.shader = null
                pincelBorde.color = conAlfa(acento, if (oscuro) 160 else 135)
                canvas.drawPath(caminoIndicador, pincelBorde)
            }
            Ajustes.NAV_NEGRO -> {
                pincel.style = Paint.Style.FILL
                pincel.shader = sh.relleno
                canvas.drawPath(caminoIndicador, pincel)
                pincel.shader = sh.luz
                canvas.drawPath(caminoIndicador, pincel)
                pincel.shader = null
                pincelBorde.style = Paint.Style.STROKE
                pincelBorde.strokeWidth = 1.1f * densidad
                pincelBorde.shader = null
                pincelBorde.color = conAlfa(acentoParaFondoOscuro(acento, acentoClaro), 170)
                canvas.drawPath(caminoIndicador, pincelBorde)
            }
            else -> {
                pincel.style = Paint.Style.FILL
                pincel.shader = null
                pincel.color = conAlfa(acento, if (oscuro) 58 else 40)
                canvas.drawPath(caminoIndicador, pincel)
                pincelBorde.style = Paint.Style.STROKE
                pincelBorde.strokeWidth = 1.1f * densidad
                pincelBorde.shader = null
                pincelBorde.color = conAlfa(acento, if (oscuro) 165 else 140)
                canvas.drawPath(caminoIndicador, pincelBorde)
            }
        }
        canvas.restoreToCount(guardado)
    }

    private fun shadersIndicador(estilo: String, ancho: Float, alto: Float): ShadersIndicador {
        cacheIndicador[estilo]?.let {
            if (it.ancho == ancho && it.alto == alto) return it
        }
        val sh = when (estilo) {
            Ajustes.NAV_LIQUIDO -> ShadersIndicador(
                relleno = LinearGradient(
                    0f, 0f, ancho, alto,
                    if (oscuro) intArrayOf(
                        Color.argb(105, 255, 255, 255),
                        Color.argb(42, 255, 255, 255),
                        conAlfa(acento, 95)
                    ) else intArrayOf(
                        Color.argb(238, 255, 255, 255),
                        Color.argb(195, 255, 255, 255),
                        conAlfa(acento, 44)
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                ),
                luz = RadialGradient(
                    ancho * 0.28f,
                    alto * 0.22f,
                    ancho * 0.55f,
                    intArrayOf(
                        Color.argb(if (oscuro) 125 else 190, 255, 255, 255),
                        Color.argb(0, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                ),
                borde = LinearGradient(
                    0f, alto, ancho, 0f,
                    intArrayOf(conAlfa(acento, if (oscuro) 90 else 85), conAlfa(acento, 0)),
                    null,
                    Shader.TileMode.CLAMP
                ),
                ancho = ancho,
                alto = alto
            )
            Ajustes.NAV_CRISTAL -> ShadersIndicador(
                relleno = LinearGradient(
                    0f, 0f, 0f, alto,
                    intArrayOf(
                        conAlfa(acento, if (oscuro) 82 else 52),
                        conAlfa(acento, if (oscuro) 40 else 28)
                    ),
                    null,
                    Shader.TileMode.CLAMP
                ),
                luz = RadialGradient(
                    ancho * 0.3f,
                    alto * 0.2f,
                    ancho * 0.55f,
                    intArrayOf(
                        Color.argb(if (oscuro) 55 else 110, 255, 255, 255),
                        Color.argb(0, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                ),
                borde = null,
                ancho = ancho,
                alto = alto
            )
            Ajustes.NAV_NEGRO -> {
                val acentoFuerte = acentoParaFondoOscuro(acento, acentoClaro)
                ShadersIndicador(
                    relleno = LinearGradient(
                        0f, 0f, 0f, alto,
                        intArrayOf(Color.rgb(38, 41, 51), Color.rgb(20, 22, 29)),
                        null,
                        Shader.TileMode.CLAMP
                    ),
                    luz = RadialGradient(
                        ancho * 0.5f,
                        alto * 0.25f,
                        ancho * 0.55f,
                        intArrayOf(conAlfa(acentoFuerte, 58), conAlfa(acentoFuerte, 0)),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    ),
                    borde = null,
                    ancho = ancho,
                    alto = alto
                )
            }
            else -> ShadersIndicador(null, null, null, ancho, alto)
        }
        cacheIndicador[estilo] = sh
        return sh
    }

    private fun conAlfa(color: Int, alfa: Int): Int =
        (alfa.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
}
