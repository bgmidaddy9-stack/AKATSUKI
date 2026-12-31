package com.akatsuki.client

import android.app.Activity
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.widget.FrameLayout
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val apiBase = "https://akatsuki-rn53.onrender.com"
    private val executor = Executors.newSingleThreadExecutor()
    private val tone by lazy { ToneGenerator(AudioManager.STREAM_MUSIC, 65) }
    private lateinit var status: TextView
    private lateinit var username: EditText
    private lateinit var referral: EditText
    private lateinit var license: EditText
    private lateinit var soundSwitch: Switch
    private lateinit var hapticSwitch: Switch
    private var soundOn = true
    private var hapticsOn = true

    private val bg = Color.rgb(8, 9, 14)
    private val panel = Color.rgb(19, 21, 30)
    private val red = Color.rgb(229, 42, 62)
    private val muted = Color.rgb(153, 160, 176)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        buildHome()
        pingServer()
    }

    private fun rounded(color: Int, stroke: Int = Color.TRANSPARENT, radius: Float = 20f): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius * resources.displayMetrics.density
            if (stroke != Color.TRANSPARENT) setStroke((1 * resources.displayMetrics.density).toInt(), stroke)
        }

    private fun lp(width: Int = ViewGroup.LayoutParams.MATCH_PARENT, height: Int = ViewGroup.LayoutParams.WRAP_CONTENT) =
        LinearLayout.LayoutParams(width, height).apply { bottomMargin = dp(12) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(value: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }

    private fun field(hintText: String): EditText = EditText(this).apply {
        hint = hintText
        setHintTextColor(Color.rgb(113, 119, 133))
        setTextColor(Color.WHITE)
        textSize = 14f
        setSingleLine(true)
        setPadding(dp(15), dp(12), dp(15), dp(12))
        background = rounded(Color.rgb(12, 14, 21), Color.rgb(54, 40, 49), 13f)
    }

    private fun actionButton(label: String, primary: Boolean = true, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = rounded(if (primary) red else Color.rgb(37, 39, 50), if (primary) red else Color.rgb(70, 53, 62), 14f)
            elevation = dp(3).toFloat()
            setPadding(dp(12), dp(5), dp(12), dp(5))
            setOnClickListener {
                tap(this)
                animate().scaleX(0.97f).scaleY(0.97f).setDuration(75).withEndAction {
                    animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    action()
                }.start()
            }
        }

    private fun tap(view: View) {
        if (soundOn) tone.startTone(ToneGenerator.TONE_PROP_ACK, 75)
        if (hapticsOn) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun buildHome() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(22), dp(18), dp(26))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(27, 12, 20), bg, bg))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        }

        val brand = text("𝐀𝐊𝐀𝐓𝐒𝐔𝐊𝐈", 31f, Color.WHITE, true).apply {
            letterSpacing = 0.035f
            gravity = Gravity.CENTER
        }
        root.addView(brand, lp().apply { bottomMargin = dp(2) })
        root.addView(text("P R E M I U M   G A M I N G   C L I E N T", 10f, red, true).apply {
            gravity = Gravity.CENTER
        }, lp().apply { bottomMargin = dp(18) })

        val statusCard = card()
        statusCard.addView(text("SYSTEM STATUS", 11f, muted, true))
        status = text("Connecting to AKATSUKI server…", 13f, Color.WHITE, true)
        statusCard.addView(status, lp().apply { bottomMargin = 0 })
        root.addView(statusCard, lp())

        val account = card()
        account.addView(text("01  /  ACCOUNT", 14f, red, true))
        account.addView(text("Create your account with an invite code.", 12f, muted))
        username = field("Username")
        referral = field("Referral code")
        account.addView(username, lp())
        account.addView(referral, lp())
        account.addView(actionButton("CREATE ACCOUNT", true, ::registerUser), lp().apply { bottomMargin = 0 })
        root.addView(account, lp())

        val licenseCard = card()
        licenseCard.addView(text("02  /  LICENSE ACTIVATION", 14f, red, true))
        licenseCard.addView(text("Activate your private license on this device.", 12f, muted))
        license = field("Paste your AKT license key")
        licenseCard.addView(license, lp())
        licenseCard.addView(actionButton("ACTIVATE LICENSE", true, ::activateLicense), lp().apply { bottomMargin = 0 })
        root.addView(licenseCard, lp())

        val features = card()
        features.addView(text("03  /  SPECIAL CONTROL CENTER", 14f, red, true))
        features.addView(text("Visual controls and app interaction preferences.", 12f, muted))
        addFeature(features, "NEON ACTIVATION", "Animated glow feedback when controls are switched.")
        addFeature(features, "VISUAL FEEDBACK", "Premium pulse animation for app controls.")
        addFeature(features, "QUICK SETTINGS", "Customize sound and haptic feedback below.")
        root.addView(features, lp())

        val prefs = card()
        prefs.addView(text("04  /  EXPERIENCE", 14f, red, true))
        soundSwitch = Switch(this).apply {
            text = "Activation sound effects"
            setTextColor(Color.WHITE)
            isChecked = true
            setOnCheckedChangeListener { _, checked -> soundOn = checked; if (checked) tone.startTone(ToneGenerator.TONE_PROP_ACK, 90) }
        }
        hapticSwitch = Switch(this).apply {
            text = "Haptic feedback"
            setTextColor(Color.WHITE)
            isChecked = true
            setOnCheckedChangeListener { _, checked -> hapticsOn = checked }
        }
        prefs.addView(soundSwitch, lp())
        prefs.addView(hapticSwitch, lp().apply { bottomMargin = 0 })
        root.addView(prefs, lp())

        root.addView(text("SECURE CONNECTION  •  DEVICE BOUND LICENSES", 9f, muted, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(4))
        }, lp())

        val stage = FrameLayout(this)
        stage.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        val intro = MadaraIntroView(this)
        stage.addView(intro, FrameLayout.LayoutParams(-1, -1))
        setContentView(stage)
        intro.alpha = 0f
        intro.animate().alpha(1f).setDuration(220).start()
        intro.postDelayed({
            intro.animate().alpha(0f).setDuration(500).withEndAction { stage.removeView(intro) }.start()
        }, 3000)
        brand.alpha = 0f
        brand.translationY = dp(12).toFloat()
        brand.animate().alpha(1f).translationY(0f).setDuration(650).setInterpolator(DecelerateInterpolator()).start()
        root.childrenAnimate()
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = rounded(panel, Color.rgb(55, 37, 48), 19f)
        elevation = dp(4).toFloat()
    }

    private fun addFeature(parent: LinearLayout, title: String, detail: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(7), 0, dp(7))
        }
        val copy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        copy.addView(text(title, 12f, Color.WHITE, true))
        copy.addView(text(detail, 10f, muted))
        row.addView(copy, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val toggle = Switch(this).apply {
            isChecked = false
            setOnCheckedChangeListener { button, checked ->
                tap(button)
                button.animate().rotation(if (checked) 12f else 0f).setDuration(180).withEndAction {
                    button.animate().rotation(0f).setDuration(180).start()
                }.start()
                if (checked) {
                    button.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    if (soundOn) tone.startTone(ToneGenerator.TONE_PROP_BEEP, 110)
                    pulse(row)
                }
            }
        }
        row.addView(toggle)
        parent.addView(row, lp().apply { bottomMargin = 0 })
        val line = View(this).apply { setBackgroundColor(Color.rgb(42, 34, 43)) }
        parent.addView(line, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))
    }

    private fun LinearLayout.childrenAnimate() {
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            child.alpha = 0f
            child.translationY = dp(14).toFloat()
            child.animate().alpha(1f).translationY(0f).setStartDelay((i * 65).toLong())
                .setDuration(330).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun pulse(view: View) {
        view.animate().scaleX(1.012f).scaleY(1.012f).setDuration(130).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
        }.start()
    }

    private fun registerUser() {
        val name = username.text.toString().trim()
        val code = referral.text.toString().trim()
        if (name.length < 3 || code.length < 4) {
            show("Enter a username and a valid referral code.")
            return
        }
        request("/register", JSONObject().put("username", name).put("referral_code", code)) { result ->
            show(if (result.optBoolean("ok")) "ACCOUNT CREATED  •  You can activate your license." else result.optString("detail", result.toString()))
        }
    }

    private fun activateLicense() {
        val key = license.text.toString().trim()
        if (key.length < 10) {
            show("Enter your complete license key.")
            return
        }
        val deviceId = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID) ?: "android-device"
        request("/activate", JSONObject().put("license_key", key).put("device_id", deviceId)) { result ->
            val message = if (result.optBoolean("ok")) {
                if (result.optBoolean("lifetime")) "LICENSE ACTIVE  •  LIFETIME" else "LICENSE ACTIVE  •  Expires: " + result.optString("expires_at")
            } else result.optString("detail", result.toString())
            show(message)
        }
    }

    private fun pingServer() {
        executor.execute {
            val message = try {
                val c = URL("$apiBase/healthz").openConnection() as HttpURLConnection
                c.connectTimeout = 10000
                c.readTimeout = 10000
                val code = c.responseCode
                c.disconnect()
                if (code in 200..299) "SERVER ONLINE  •  AKATSUKI API READY" else "SERVER ERROR  •  HTTP $code"
            } catch (_: Exception) { "SERVER OFFLINE  •  Check your connection" }
            runOnUiThread { if (::status.isInitialized) status.text = message }
        }
    }

    private fun request(path: String, body: JSONObject, done: (JSONObject) -> Unit) {
        show("Connecting securely…")
        executor.execute {
            val result = try {
                val connection = (URL(apiBase + path).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 20000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                }
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body.toString()) }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                val raw = stream.bufferedReader().use { it.readText() }
                connection.disconnect()
                JSONObject(raw)
            } catch (e: Exception) {
                JSONObject().put("ok", false).put("detail", e.message ?: "Network error")
            }
            runOnUiThread { done(result) }
        }
    }

    private fun show(message: String) {
        if (::status.isInitialized) {
            status.text = message
            status.animate().alpha(0.45f).setDuration(100).withEndAction {
                status.animate().alpha(1f).setDuration(180).start()
            }.start()
            if (soundOn && (message.contains("ACTIVE") || message.contains("CREATED"))) tone.startTone(ToneGenerator.TONE_PROP_ACK, 140)
        } else Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        executor.shutdown()
        tone.release()
        super.onDestroy()
    }
}


/** Cinematic original anime-inspired intro, drawn natively so it works offline. */
private class MadaraIntroView(context: android.content.Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val start = System.currentTimeMillis()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val crimson = Color.rgb(238, 24, 52)
    private val black = Color.rgb(5, 5, 10)
    private fun paint(color: Int, style: Paint.Style = Paint.Style.FILL, width: Float = 1f) {
        p.color = color; p.style = style; p.strokeWidth = width
    }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val t = (System.currentTimeMillis() - start) / 1000f
        c.drawColor(black)
        p.shader = RadialGradient(w*.5f,h*.34f,w*.55f,intArrayOf(Color.rgb(120,5,22),Color.rgb(37,4,15),black),null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,p); p.shader = null
        // Blood moon with a breathing crimson aura.
        val pulse = 1f + .025f*kotlin.math.sin(t*3.2f)
        paint(Color.argb(65,255,20,48)); c.drawCircle(w*.5f,h*.31f,w*.34f*pulse,p)
        p.shader = RadialGradient(w*.5f,h*.31f,w*.26f,intArrayOf(Color.rgb(255,85,98),Color.rgb(155,5,27),Color.rgb(55,0,13)),null,Shader.TileMode.CLAMP)
        c.drawCircle(w*.5f,h*.31f,w*.245f,p); p.shader=null
        paint(Color.argb(90,25,0,8),Paint.Style.STROKE,dp(2).toFloat()); c.drawCircle(w*.5f,h*.31f,w*.245f,p)
        // Anime warrior silhouette and spiked hair.
        val cx=w*.5f; val headY=h*.31f; val unit=w*.001f
        val hair=Path().apply {
            moveTo(cx-w*.22f,headY+h*.02f)
            lineTo(cx-w*.31f,headY-h*.09f); lineTo(cx-w*.24f,headY-h*.075f)
            lineTo(cx-w*.27f,headY-h*.18f); lineTo(cx-w*.15f,headY-h*.12f)
            lineTo(cx-w*.12f,headY-h*.23f); lineTo(cx-w*.035f,headY-h*.15f)
            lineTo(cx+w*.045f,headY-h*.24f); lineTo(cx+w*.10f,headY-h*.13f)
            lineTo(cx+w*.22f,headY-h*.18f); lineTo(cx+w*.20f,headY-h*.08f)
            lineTo(cx+w*.30f,headY-h*.10f); lineTo(cx+w*.22f,headY+h*.08f)
            close()
        }
        paint(Color.rgb(2,2,6)); c.drawPath(hair,p)
        val body=Path().apply {
            moveTo(cx-w*.10f,headY+h*.04f); lineTo(cx+w*.11f,headY+h*.04f)
            lineTo(cx+w*.32f,h*.73f); lineTo(cx+w*.40f,h*.90f)
            lineTo(cx-w*.40f,h*.90f); lineTo(cx-w*.32f,h*.73f); close()
        }
        paint(Color.rgb(8,7,13)); c.drawPath(body,p)
        paint(Color.rgb(105,12,29),Paint.Style.STROKE,dp(2).toFloat()); c.drawPath(body,p)
        // One glowing Sharingan eye.
        paint(Color.argb(190,255,18,46)); c.drawOval(cx+w*.045f,headY-h*.008f,cx+w*.13f,headY+h*.012f,p)
        paint(Color.WHITE); c.drawCircle(cx+w*.088f,headY+h*.002f,dp(2).toFloat(),p)
        paint(crimson,Paint.Style.STROKE,dp(1.4f).toFloat()); c.drawCircle(cx+w*.088f,headY+h*.002f,dp(7).toFloat(),p)
        // Floating embers and fire arcs.
        for (i in 0 until 34) {
            val phase=(t*0.45f+i*.173f)%1f
            val x=((i*73)%997)/997f*w
            val y=h*(.48f+phase*.43f)
            val alpha=(130*(1f-phase)).toInt().coerceIn(0,150)
            paint(Color.argb(alpha,255,35+(i%3)*30,15))
            c.drawCircle(x,y,dp(1+(i%3)).toFloat(),p)
        }
        paint(Color.argb(190,255,35,48),Paint.Style.STROKE,dp(2).toFloat())
        val flame=Path().apply { moveTo(w*.08f,h*.78f); cubicTo(w*.22f,h*.64f,w*.14f,h*.93f,w*.34f,h*.82f); cubicTo(w*.48f,h*.74f,w*.54f,h*.96f,w*.68f,h*.80f); cubicTo(w*.82f,h*.68f,w*.82f,h*.91f,w*.95f,h*.75f) }
        c.drawPath(flame,p)
        // Brand reveal.
        p.typeface=Typeface.create("sans-serif-black",Typeface.BOLD)
        p.textAlign=Paint.Align.CENTER
        p.textSize=w*.105f
        p.setShadowLayer(dp(18).toFloat(),0f,0f,crimson)
        paint(Color.WHITE); c.drawText("𝐀𝐊𝐀𝐓𝐒𝐔𝐊𝐈",cx,h*.79f,p)
        p.clearShadowLayer()
        p.textSize=w*.027f; p.letterSpacingSafe()
        paint(crimson); c.drawText("THE SHADOW RISES",cx,h*.835f,p)
        p.textSize=w*.021f; paint(Color.LTGRAY); c.drawText("PREMIUM  •  POWER  •  CONTROL",cx,h*.875f,p)
        postInvalidateDelayed(32)
    }
    private fun Paint.letterSpacingSafe() { }
}
