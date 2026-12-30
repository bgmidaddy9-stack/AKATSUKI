package com.akatsuki.client

import android.app.Activity
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val apiBase = "https://akatsuki-rn53.onrender.com"
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var username: EditText
    private lateinit var referral: EditText
    private lateinit var license: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12, 14, 22)
        window.navigationBarColor = Color.rgb(12, 14, 22)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(Color.rgb(9, 11, 18))
        }
        fun label(text: String, size: Float = 15f) = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(Color.WHITE)
            setPadding(0, 12, 0, 8)
        }
        fun field(hintText: String) = EditText(this).apply {
            hint = hintText
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
            setPadding(14, 12, 14, 12)
            setBackgroundColor(Color.rgb(25, 30, 42))
        }
        fun button(text: String, action: () -> Unit) = Button(this).apply {
            this.text = text
            setOnClickListener { action() }
        }

        root.addView(label("AKATSUKI", 28f))
        root.addView(label("Account registration and license activation"))
        root.addView(label("REGISTER WITH REFERRAL CODE"))
        username = field("Username (3–40 characters)")
        referral = field("Referral code")
        root.addView(username, matchWrap())
        root.addView(referral, matchWrap())
        root.addView(button("REGISTER", ::registerUser), matchWrap())
        root.addView(label("ACTIVATE LICENSE"))
        license = field("Paste your AKT- license key")
        root.addView(license, matchWrap())
        root.addView(button("ACTIVATE ON THIS DEVICE", ::activateLicense), matchWrap())
        status = label("API: " + apiBase)
        status.textSize = 13f
        root.addView(status, matchWrap())
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 8 }

    private fun registerUser() {
        val name = username.text.toString().trim()
        val code = referral.text.toString().trim()
        if (name.length < 3 || code.length < 4) {
            show("Enter a username (at least 3 characters) and a valid referral code.")
            return
        }
        request("/register", JSONObject().put("username", name).put("referral_code", code)) { result ->
            show(if (result.optBoolean("ok")) "Registration successful. You can now activate your license." else result.toString())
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
            show(if (result.optBoolean("ok")) "License activated on this device. Expires: " + result.optString("expires_at") else result.toString())
        }
    }

    private fun request(path: String, body: JSONObject, done: (JSONObject) -> Unit) {
        show("Connecting to AKATSUKI server…")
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
                val text = stream.bufferedReader().use { it.readText() }
                connection.disconnect()
                JSONObject(text)
            } catch (e: Exception) {
                JSONObject().put("ok", false).put("detail", e.message ?: "Network error")
            }
            runOnUiThread { done(result) }
        }
    }

    private fun show(message: String) {
        if (::status.isInitialized) status.text = message
        else Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
