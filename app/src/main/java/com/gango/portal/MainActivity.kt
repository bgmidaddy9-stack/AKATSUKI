package com.gango.portal

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import kotlin.math.sin

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var root: FrameLayout
    private var splash: AkatsukiSplashView? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = FrameLayout(this)
        webView = WebView(this)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.loadsImagesAutomatically = true
        webView.settings.mediaPlaybackRequiresUserGesture = false
        webView.setInitialScale(95)
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                hideSplash()
            }
        }
        webView.webChromeClient = WebChromeClient()
        root.addView(webView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(root)

        if (savedInstanceState == null) {
            showSplash()
            webView.loadUrl(BuildConfig.BASE_URL)
        } else {
            webView.restoreState(savedInstanceState)
        }
    }

    private fun showSplash() {
        val view = AkatsukiSplashView(this)
        splash = view
        root.addView(view, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ))
        mainHandler.postDelayed({ hideSplash() }, 15000)
    }

    private fun hideSplash() {
        val view = splash ?: return
        splash = null
        view.animate().alpha(0f).setDuration(420).withEndAction {
            root.removeView(view)
        }.start()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}

private class AkatsukiSplashView(activity: Activity) : View(activity) {
    private val flamePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
        letterSpacing = 0.12f
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(255, 105, 95)
        textAlign = Paint.Align.CENTER
        textSize = 12f
        letterSpacing = 0.32f
    }
    private var phase = 0f
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 900
        repeatMode = ValueAnimator.REVERSE
        repeatCount = ValueAnimator.INFINITE
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        animator.start()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawColor(Color.rgb(7, 5, 8))
        val cx = w / 2f
        val cy = h * 0.39f
        val pulse = 0.92f + phase * 0.12f
        glowPaint.shader = RadialGradient(cx, cy, 170f * pulse,
            intArrayOf(Color.argb(100, 255, 25, 18), Color.argb(28, 190, 0, 0), Color.TRANSPARENT),
            floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, 170f * pulse, glowPaint)
        glowPaint.shader = null

        val scale = (minOf(w, h) / 360f).coerceIn(0.72f, 1.2f) * pulse
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.rotate((phase - 0.5f) * 2.4f)
        val outer = Path().apply {
            moveTo(0f, -112f)
            cubicTo(-12f, -76f, -68f, -51f, -70f, 6f)
            cubicTo(-72f, 60f, -36f, 91f, 0f, 91f)
            cubicTo(46f, 91f, 76f, 53f, 70f, 8f)
            cubicTo(66f, -25f, 42f, -51f, 28f, -82f)
            cubicTo(27f, -49f, 8f, -35f, 1f, -24f)
            cubicTo(1f, -58f, 15f, -80f, 0f, -112f)
            close()
        }
        flamePaint.shader = android.graphics.LinearGradient(0f, -112f, 0f, 92f,
            intArrayOf(Color.rgb(255, 242, 170), Color.rgb(255, 77, 25), Color.rgb(180, 0, 16)),
            null, Shader.TileMode.CLAMP)
        canvas.drawPath(outer, flamePaint)
        flamePaint.shader = null
        val inner = Path().apply {
            moveTo(1f, 52f)
            cubicTo(-25f, 38f, -30f, 7f, -12f, -20f)
            cubicTo(-9f, 3f, 17f, 4f, 16f, -29f)
            cubicTo(43f, 4f, 36f, 38f, 1f, 52f)
            close()
        }
        innerPaint.shader = android.graphics.LinearGradient(0f, -29f, 0f, 52f,
            intArrayOf(Color.WHITE, Color.rgb(255, 198, 72), Color.rgb(255, 70, 20)),
            null, Shader.TileMode.CLAMP)
        canvas.drawPath(inner, innerPaint)
        innerPaint.shader = null
        canvas.restore()

        titlePaint.textSize = (w * 0.082f).coerceIn(25f, 36f)
        canvas.drawText("AKATSUKI", cx, h * 0.64f, titlePaint)
        subPaint.textSize = (w * 0.027f).coerceIn(10f, 13f)
        canvas.drawText("FIRE • POWER • LEGACY", cx, h * 0.64f + 28f, subPaint)
        val barW = 116f
        val barY = h * 0.64f + 58f
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(58, 23, 25); strokeWidth = 2.5f; strokeCap = Paint.Cap.ROUND }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 65, 35); strokeWidth = 2.5f; strokeCap = Paint.Cap.ROUND }
        canvas.drawLine(cx - barW / 2f, barY, cx + barW / 2f, barY, track)
        val progress = 0.18f + phase * 0.64f
        canvas.drawLine(cx - barW / 2f, barY, cx - barW / 2f + barW * progress, barY, fill)
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }
}
