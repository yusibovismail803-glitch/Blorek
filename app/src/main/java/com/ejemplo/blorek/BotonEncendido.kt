package com.ejemplo.blorek

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.animation.DecelerateInterpolator
import android.widget.Button

class BotonEncendido @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.buttonStyle
) : Button(context, attrs, defStyleAttr) {

    private val densidad = resources.displayMetrics.density
    private val pincel = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pincelBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val pincelIcono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val pincelTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
        setShadowLayer(1f * densidad, 0f, 0.5f * densidad, Color.argb(60, 0, 0, 0))
    }
    private val camino = Path()
    private val rect = RectF()
    private val rectCirculo = RectF()

    private var acento = Color.parseColor("#7C5CFF")
    private var acentoClaro = Color.parseColor("#A78BFA")
    private var sobreAcento = Color.WHITE
    private var textoSuave = Color.parseColor("#66707A")
    private var superficie = Color.parseColor("#FFFFFF")
    private var presionado = false

    var encendido: Boolean = false
        set(valor) {
            if (field != valor) {
                field = valor
                invalidate()
            }
        }

    init {
        background = null
        stateListAnimator = null
        setAllCaps(false)
        setWillNotDraw(false)
        resolverColores()
        setText("")
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resolverColores()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        animate().cancel()
        super.onDetachedFromWindow()
    }

    private fun resolverColores() {
        acento = colorTema(R.attr.blorekAcento, acento)
        acentoClaro = colorTema(R.attr.blorekAcentoClaro, acentoClaro)
        sobreAcento = colorTema(R.attr.blorekSobreAcento, sobreAcento)
        textoSuave = colorTema(R.attr.blorekTextoSuave, textoSuave)
        superficie = colorTema(R.attr.blorekSuperficieAlta, superficie)
    }

    private fun colorTema(attr: Int, porDefecto: Int): Int {
        val valor = TypedValue()
        return if (context.theme.resolveAttribute(attr, valor, true)) valor.data else porDefecto
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        invalidate()
        val apretado = isPressed && isEnabled
        if (apretado != presionado) {
            presionado = apretado
            animate().cancel()
            animate()
                .scaleX(if (presionado) 0.94f else 1f)
                .scaleY(if (presionado) 0.94f else 1f)
                .setDuration(if (presionado) 80L else 180L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val ancho = width.toFloat()
        val alto = height.toFloat()
        if (ancho <= 0f || alto <= 0f) return

        val capa = canvas.saveLayerAlpha(0f, 0f, ancho, alto, if (isEnabled) 255 else 140)
        val centroX = ancho * 0.5f
        val centroY = alto * 0.5f
        val radio = minOf(centroX, centroY) - 6f * densidad

        pincel.shader = null
        pincel.style = Paint.Style.FILL
        pincel.color = if (encendido) acento else oscurecer(acento, 0.52f)
        canvas.drawCircle(centroX, centroY, radio, pincel)

        if (presionado) {
            pincel.color = Color.argb(34, 255, 255, 255)
            canvas.drawCircle(centroX, centroY, radio, pincel)
        }

        if (encendido) {
            pincel.color = conAlfa(acentoClaro, 0.22f)
            canvas.drawCircle(centroX, centroY, radio + 8f * densidad, pincel)
            pincel.color = acento
            canvas.drawCircle(centroX, centroY, radio, pincel)
        }

        pincelBorde.shader = null
        pincelBorde.style = Paint.Style.STROKE
        pincelBorde.strokeWidth = 2.5f * densidad
        pincelBorde.color = if (encendido) Color.WHITE else conAlfa(acentoClaro, 0.78f)
        canvas.drawCircle(centroX, centroY, radio, pincelBorde)

        val radioIcono = radio * 0.32f
        pincelIcono.shader = null
        pincelIcono.color = Color.WHITE
        pincelIcono.style = Paint.Style.STROKE
        pincelIcono.strokeWidth = 7.5f * densidad
        rectCirculo.set(
            centroX - radioIcono,
            centroY - radioIcono,
            centroX + radioIcono,
            centroY + radioIcono
        )
        canvas.drawArc(rectCirculo, -52f, 284f, false, pincelIcono)
        canvas.drawLine(
            centroX,
            centroY - radioIcono * 1.05f,
            centroX,
            centroY + radioIcono * 0.05f,
            pincelIcono
        )

        canvas.restoreToCount(capa)
    }

    private fun mezclar(base: Int, tinte: Int, ratio: Float): Int {
        val r = (Color.red(base) * (1f - ratio) + Color.red(tinte) * ratio).toInt()
        val g = (Color.green(base) * (1f - ratio) + Color.green(tinte) * ratio).toInt()
        val b = (Color.blue(base) * (1f - ratio) + Color.blue(tinte) * ratio).toInt()
        return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }

    private fun oscurecer(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt()
        val g = (Color.green(color) * factor).toInt()
        val b = (Color.blue(color) * factor).toInt()
        return Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }

    private fun conAlfa(color: Int, alfa: Float): Int {
        val a = (alfa.coerceIn(0f, 1f) * 255).toInt()
        return (color and 0x00FFFFFF) or (a shl 24)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        val size = measuredWidth.coerceAtMost(measuredHeight)
        setMeasuredDimension(size, size)
    }
}