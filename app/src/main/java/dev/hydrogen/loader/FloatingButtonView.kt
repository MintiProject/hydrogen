package dev.hydrogen.loader

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.view.View

@SuppressLint("ViewConstructor")
class FloatingButtonView(ctx: Context, private val size: Int, private val pad: Int) : View(ctx) {

    private val purple = 0xFF6A00FF.toInt()
    private val green = 0xFF2BFF00.toInt()

    private val rect = RectF(pad.toFloat(), pad.toFloat(), (pad + size).toFloat(), (pad + size).toFloat())
    private val radius = size * 0.28f

    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gloss = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = size * 0.03f
        color = 0x66FFFFFF
    }
    private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val logo: Bitmap

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        val shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, intArrayOf(purple, green), null, Shader.TileMode.CLAMP)
        bg.shader = shader
        glow.shader = shader
        glow.alpha = 140
        glow.maskFilter = BlurMaskFilter(pad * 0.75f, BlurMaskFilter.Blur.NORMAL)
        gloss.shader = LinearGradient(0f, rect.top, 0f, rect.centerY(), 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)

        val raw = BitmapFactory.decodeResource(resources, R.drawable.logo_white)
        val lw = (size * 0.58f).toInt()
        val lh = lw * raw.height / raw.width
        logo = Bitmap.createScaledBitmap(raw, lw, lh, true)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(size + 2 * pad, size + 2 * pad)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRoundRect(rect, radius, radius, glow)
        canvas.drawRoundRect(rect, radius, radius, bg)
        canvas.drawRoundRect(rect, radius, radius, gloss)
        canvas.drawRoundRect(rect, radius, radius, stroke)
        canvas.drawBitmap(logo, rect.centerX() - logo.width / 2f, rect.centerY() - logo.height / 2f, logoPaint)
    }

    fun setPressedVisual(pressed: Boolean) {
        val s = if (pressed) 0.86f else 1f
        animate().scaleX(s).scaleY(s).setDuration(90).start()
    }
}
