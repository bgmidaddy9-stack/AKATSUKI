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
        }, 5200)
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


/** Original Madara-inspired cinematic anime intro, rendered offline with native Canvas. */
private class MadaraIntroView(context: android.content.Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val start = System.currentTimeMillis()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val crimson = Color.rgb(255, 22,  fifty())
    private fun fifty() = 50
    private val ember = Color.rgb(255, 92, 35)
    private val black = Color.rgb(3, 3, 8)
    private fun style(color: Int, s: Paint.Style = Paint.Style.FILL, width: Float = 1f) {
        p.color = color; p.style = s; p.strokeWidth = width; p.shader = null
    }
    private fun glow(color: Int, radius: Float) { p.setShadowLayer(radius, 0f, 0f, color) }
    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w=width.toFloat(); val h=height.toFloat()
        if(w<=0f||h<=0f)return
        val t=(System.currentTimeMillis()-start)/1000f
        val cx=w*.5f; val cy=h*.36f
        c.drawColor(black)
        p.shader=RadialGradient(cx,cy,w*.82f,intArrayOf(Color.rgb(92,4,21),Color.rgb(30,3,13),black),null,Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,p);p.shader=null
        // Blood moon and rotating chakra rings.
        val beat=1f+.035f*kotlin.math.sin(t*4.4f)
        style(Color.argb(65,255,20,50));c.drawCircle(cx,cy,w*.39f*beat,p)
        p.shader=RadialGradient(cx,cy,w*.25f,intArrayOf(Color.rgb(255,115,122),Color.rgb(185,8,36),Color.rgb(53,0,15)),null,Shader.TileMode.CLAMP)
        c.drawCircle(cx,cy,w*.235f,p);p.shader=null
        for(r in 0..2){
            style(Color.argb(155-r*35,255,35,61),Paint.Style.STROKE,dp(1+r).toFloat())
            c.save();c.rotate((t*(if(r==1)-32f else 22f))+r*38f,cx,cy)
            c.drawOval(cx-w*(.27f+r*.055f),cy-h*(.15f+r*.035f),cx+w*(.27f+r*.055f),cy+h*(.15f+r*.035f),p)
            for(k in 0..11){val a=kotlin.math.PI*2*k/12;val x=cx+kotlin.math.cos(a).toFloat()*w*(.28f+r*.055f);val y=cy+kotlin.math.sin(a).toFloat()*h*(.16f+r*.035f);c.drawCircle(x,y,dp(2).toFloat(),p)}
            c.restore()
        }
        // Cloaked shinobi silhouette with long spiked hair.
        val headY=cy+h*.01f
        val hair=Path().apply{
            moveTo(cx-w*.20f,headY+h*.04f);lineTo(cx-w*.30f,headY-h*.08f)
            lineTo(cx-w*.23f,headY-h*.075f);lineTo(cx-w*.27f,headY-h*.19f)
            lineTo(cx-w*.14f,headY-h*.12f);lineTo(cx-w*.10f,headY-h*.25f)
            lineTo(cx-w*.015f,headY-h*.16f);lineTo(cx+w*.07f,headY-h*.24f)
            lineTo(cx+w*.13f,headY-h*.12f);lineTo(cx+w*.25f,headY-h*.18f)
            lineTo(cx+w*.22f,headY-h*.07f);lineTo(cx+w*.31f,headY-h*.09f)
            lineTo(cx+w*.20f,headY+h*.07f);close()
        }
        style(Color.rgb(1,1,5));c.drawPath(hair,p)
        val torso=Path().apply{moveTo(cx-w*.10f,headY+h*.05f);lineTo(cx+w*.10f,headY+h*.05f);lineTo(cx+w*.39f,h*.78f);lineTo(cx+w*.46f,h*.94f);lineTo(cx-w*.46f,h*.94f);lineTo(cx-w*.39f,h*.78f);close()}
        style(Color.rgb(7,6,12));c.drawPath(torso,p)
        style(Color.rgb(130,10,34),Paint.Style.STROKE,dp(2).toFloat());c.drawPath(torso,p)
        // Red armor plates / shoulder flares.
        for(side in listOf(-1f,1f)){
            val armor=Path().apply{moveTo(cx+side*w*.10f,h*.57f);lineTo(cx+side*w*.34f,h*.61f);lineTo(cx+side*w*.43f,h*.76f);lineTo(cx+side*w*.27f,h*.72f);close()}
            style(Color.rgb(55,5,19));c.drawPath(armor,p)
            style(Color.rgb(220,20,49),Paint.Style.STROKE,dp(2).toFloat());c.drawPath(armor,p)
        }
        // One intense Sharingan eye and tomoe-like orbit marks.
        style(Color.argb(245,255,18,42));glow(crimson,dp(18).toFloat())
        c.drawOval(cx+w*.035f,headY-h*.008f,cx+w*.145f,headY+h*.025f,p);p.clearShadowLayer()
        style(Color.WHITE);c.drawCircle(cx+w*.09f,headY+h*.008f,dp(2).toFloat(),p)
        style(crimson,Paint.Style.STROKE,dp(1).toFloat());c.drawCircle(cx+w*.09f,headY+h*.008f,dp(10).toFloat(),p)
        // Susanoo-like spectral rib arcs rising behind the warrior.
        style(Color.argb(105,255,35,65),Paint.Style.STROKE,dp(5).toFloat());glow(crimson,dp(12).toFloat())
        for(i in 0..4){val path=Path().apply{moveTo(cx-w*(.42f-i*.035f),h*.76f);cubicTo(cx-w*(.54f-i*.025f),h*(.40f+i*.025f),cx+w*(.54f-i*.025f),h*(.40f+i*.025f),cx+w*(.42f-i*.035f),h*.76f)};c.drawPath(path,p)}
        p.clearShadowLayer()
        // Animated lightning cracks.
        for(i in 0..6){val x=w*(.08f+i*.14f);val phase=(t*1.7f+i*.71f)%1f;val path=Path().apply{moveTo(x,h*(.18f+phase*.12f));lineTo(x-w*.025f,h*(.27f+phase*.12f));lineTo(x+w*.012f,h*(.34f+phase*.12f));lineTo(x-w*.018f,h*(.43f+phase*.12f))};style(Color.argb((90+100*kotlin.math.abs(kotlin.math.sin(t*5+i))).toInt(),255,45,70),Paint.Style.STROKE,dp(2).toFloat());c.drawPath(path,p)}
        // Dense rising embers and sweeping flame ribbon.
        for(i in 0 until 72){val phase=(t*(.22f+(i%5)*.07f)+i*.137f)%1f;val x=((i*137)%997)/997f*w+ kotlin.math.sin(t*2+i)*dp(8);val y=h*(.98f-phase*.88f);val a=(210*(1f-phase)).toInt().coerceIn(0,210);style(Color.argb(a,255,55+(i%4)*35,12));c.drawCircle(x,y,dp(1+i%3).toFloat(),p)}
        val sweep=Path().apply{moveTo(0f,h*.80f);cubicTo(w*.23f,h*.56f,w*.14f,h*.99f,w*.42f,h*.81f);cubicTo(w*.66f,h*.62f,w*.73f,h*.98f,w,h*.72f)}
        style(Color.argb(225,255,35,55),Paint.Style.STROKE,dp(3).toFloat());glow(crimson,dp(14).toFloat());c.drawPath(sweep,p);p.clearShadowLayer()
        // Cinematic title reveal.
        val reveal=((t-1.1f)/1.3f).coerceIn(0f,1f)
        p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.create("sans-serif-black",Typeface.BOLD);p.textSize=w*.105f
        p.alpha=(255*reveal).toInt();style(Color.WHITE);glow(crimson,dp(20).toFloat());c.drawText("𝐀𝐊𝐀𝐓𝐒𝐔𝐊𝐈",cx,h*.82f,p);p.clearShadowLayer();p.alpha=255
        p.textSize=w*.032f;style(crimson);p.alpha=(255*reveal).toInt();c.drawText("THE GHOST OF THE UCHIHA",cx,h*.865f,p)
        p.textSize=w*.023f;style(Color.LTGRAY);c.drawText("AWAKEN THE SHADOW",cx,h*.90f,p);p.alpha=255
        postInvalidateDelayed(24)
    }
}\n