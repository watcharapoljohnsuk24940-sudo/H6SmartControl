package com.h6smartcontrol

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class MainActivity : Activity(), LocationListener, TextToSpeech.OnInitListener {
    private lateinit var status: TextView
    private lateinit var speed: TextView
    private lateinit var locationManager: LocationManager
    private lateinit var tts: TextToSpeech
    private var lastLocation: Location? = null
    private val permissionRequest = 701

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        buildUi()
        requestNeededPermissions()
        refreshBluetooth()
    }

    private fun buildUi() {
        val bg = 0xFF111315.toInt()
        val card = 0xFF202326.toInt()
        val cyan = 0xFF08C3D2.toInt()
        val cyanLight = 0xFF45DDE7.toInt()
        val white = 0xFFF5F7F7.toInt()
        val muted = 0xFF9AA3A8.toInt()
        val red = 0xFFE84B50.toInt()

        fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(28))
        }

        fun panel(color: Int, stroke: Int = color, radius: Int = 16) =
            android.graphics.drawable.GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(radius).toFloat()
                setStroke(dp(1), stroke)
            }
        fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(color)
                includeFontPadding = false
                if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
            }
        fun section(value: String) = label(value, 16f, white, true).apply {
            setPadding(dp(2), dp(18), 0, dp(10))
            letterSpacing = 0.04f
        }
        fun stat(title: String, value: String, unit: String): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(13), dp(12), dp(10), dp(12))
                background = panel(card, 0xFF30383D.toInt(), 13)
                addView(label(title, 11f, muted, true))
                addView(label(value, 22f, cyanLight, true).apply {
                    setPadding(0, dp(7), 0, dp(1))
                })
                addView(label(unit, 10f, muted))
            }
        }
        fun control(title: String, subtitle: String, action: () -> Unit): TextView {
            return TextView(this).apply {
                text = "$title\n$subtitle"
                textSize = 14f
                setTextColor(white)
                includeFontPadding = false
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(10), dp(12))
                background = panel(card, 0xFF30383D.toInt(), 13)
                setOnClickListener { action() }
            }
        }
        fun pair(a: View, b: View) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(a, LinearLayout.LayoutParams(0, dp(68), 1f).apply { rightMargin = dp(5) })
            row.addView(b, LinearLayout.LayoutParams(0, dp(68), 1f).apply { leftMargin = dp(5) })
            content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
        }

        // Turquoise product header inspired by the supplied Smart Helmet reference.
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(18))
            background = panel(cyan, cyan, 22)
        }
        val brandRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        brandRow.addView(label("H6", 21f, 0xFF052A30.toInt(), true))
        brandRow.addView(label("  |  GEARELEC SMART HELMET", 11f, 0xFF06434A.toInt(), true))
        val brandSpacer = View(this)
        brandRow.addView(brandSpacer, LinearLayout.LayoutParams(0, 1, 1f))
        brandRow.addView(label("◉", 20f, 0xFF06434A.toInt()))
        hero.addView(brandRow)

        hero.addView(label("SMART HELMET", 12f, 0xFF06434A.toInt(), true).apply {
            letterSpacing = 0.14f
            setPadding(0, dp(20), 0, dp(2))
        })
        hero.addView(label("H6  •  RIDE CONNECTED", 23f, 0xFF032F35.toInt(), true))
        hero.addView(label("ระบบควบคุมหมวกกันน็อกอัจฉริยะ", 12f, 0xFF07535A.toInt()).apply {
            setPadding(0, dp(4), 0, dp(12))
        })

        val helmetPanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = panel(0xFF07B4C3.toInt(), 0xFF51E0E7.toInt(), 16)
        }
        helmetPanel.addView(label("🪖", 54f, white))
        val helmetInfo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        helmetInfo.addView(label("GEARELEC", 12f, 0xFF06434A.toInt(), true))
        helmetInfo.addView(label("H6 Bluetooth Headset", 17f, 0xFF032F35.toInt(), true).apply {
            setPadding(0, dp(4), 0, dp(3))
        })
        status = label("กำลังตรวจสอบ Bluetooth…", 11f, 0xFF06434A.toInt())
        helmetInfo.addView(status)
        helmetPanel.addView(helmetInfo, LinearLayout.LayoutParams(0, -2, 1f))
        hero.addView(helmetPanel)
        content.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(14) })

        // Connection / quick actions.
        val connectRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val connect = TextView(this).apply {
            text = "Bluetooth settings"
            textSize = 12f
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(11), dp(15), dp(11))
            background = panel(0xFF292D30.toInt(), 0xFF4B555A.toInt(), 30)
            setOnClickListener { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        }
        connectRow.addView(connect)
        connectRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        val sos = TextView(this).apply {
            text = "SOS"
            textSize = 13f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(dp(15), dp(10), dp(15), dp(10))
            background = panel(red, red, 30)
            setOnClickListener {
                android.app.AlertDialog.Builder(this@MainActivity)
                    .setTitle("Emergency SOS")
                    .setMessage("ยังไม่ได้ตั้งค่าผู้ติดต่อฉุกเฉิน ฟังก์ชันนี้ยังไม่ส่งการแจ้งเตือน")
                    .setPositiveButton("ตกลง", null).show()
            }
        }
        connectRow.addView(sos)
        content.addView(connectRow)

        content.addView(section("RIDE DASHBOARD"))
        val speedPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(18), dp(14), dp(16))
            background = panel(0xFF202629.toInt(), 0xFF35464A.toInt(), 18)
        }
        speedPanel.addView(label("LIVE GPS SPEED", 11f, cyanLight, true).apply {
            letterSpacing = 0.16f
        })
        speed = label("0.0", 58f, white, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        speedPanel.addView(speed)
        speedPanel.addView(label("km/h", 13f, cyanLight, true))
        content.addView(speedPanel, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })

        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        stats.addView(stat("AVG SPEED", "--", "km/h"),
            LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(5) })
        stats.addView(stat("MAX SPEED", "--", "km/h"),
            LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(5) })
        content.addView(stats)
        val distanceRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = panel(card, 0xFF30383D.toInt(), 13)
        }
        distanceRow.addView(label("◉  DISTANCE", 12f, muted, true))
        distanceRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        distanceRow.addView(label("0.0 km", 16f, cyanLight, true))
        content.addView(distanceRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(9) })

        content.addView(section("TRIP ACTIVITY"))
        val chart = object : View(this) {
            private val line = android.graphics.Paint(3).apply {
                color = cyan
                strokeWidth = dp(3).toFloat()
                style = android.graphics.Paint.Style.STROKE
                strokeCap = android.graphics.Paint.Cap.ROUND
                strokeJoin = android.graphics.Paint.Join.ROUND
            }
            private val fill = android.graphics.Paint(3).apply {
                color = 0x5538DCE5
                style = android.graphics.Paint.Style.FILL
            }
            private val grid = android.graphics.Paint(3).apply {
                color = 0xFF41494D.toInt()
                strokeWidth = dp(1).toFloat()
            }
            override fun onDraw(canvas: android.graphics.Canvas) {
                super.onDraw(canvas)
                val left = dp(18).toFloat()
                val right = width - dp(18).toFloat()
                val top = dp(18).toFloat()
                val bottom = height - dp(18).toFloat()
                for (i in 0..3) {
                    val y = top + (bottom - top) * i / 3f
                    canvas.drawLine(left, y, right, y, grid)
                }
                val points = listOf(0.72f, 0.36f, 0.58f, 0.54f, 0.27f, 0.39f, 0.20f)
                val path = android.graphics.Path()
                val area = android.graphics.Path()
                points.forEachIndexed { index, value ->
                    val x = left + (right - left) * index / (points.size - 1)
                    val y = top + (bottom - top) * value
                    if (index == 0) {
                        path.moveTo(x, y); area.moveTo(x, bottom); area.lineTo(x, y)
                    } else {
                        path.lineTo(x, y); area.lineTo(x, y)
                    }
                }
                area.lineTo(right, bottom); area.close()
                canvas.drawPath(area, fill)
                canvas.drawPath(path, line)
                points.forEachIndexed { index, value ->
                    val x = left + (right - left) * index / (points.size - 1)
                    val y = top + (bottom - top) * value
                    canvas.drawCircle(x, y, dp(3).toFloat(), android.graphics.Paint(3).apply { color = white })
                }
            }
        }
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = panel(card, 0xFF30383D.toInt(), 14)
            addView(label("SPEED OVERVIEW", 11f, muted, true))
            addView(chart, LinearLayout.LayoutParams(-1, dp(130)))
        })

        content.addView(section("HELMET CONTROL"))
        pair(
            control("◎  GPS Tracking", "เริ่มติดตามความเร็ว") { startGps() },
            control("➤  Navigation", "เปิด Google Maps") { openNavigation() }
        )
        pair(
            control("Ⅱ  Play / Pause", "ควบคุมเพลง") { sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
            control("»  Next Track", "เพลงถัดไป") { sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT) }
        )
        pair(
            control("«  Previous", "เพลงก่อนหน้า") { sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
            control("◉  Voice AI", "สั่งงานภาษาไทย") { startVoiceInput() }
        )
        val voice = TextView(this).apply {
            text = "ทดสอบเสียงพูดภาษาไทย"
            textSize = 13f
            setTextColor(cyanLight)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(14), dp(12), dp(14))
            background = panel(0xFF202629.toInt(), 0xFF28747A.toInt(), 14)
            setOnClickListener { speak("ระบบ H6 Smart Control พร้อมใช้งาน") }
        }
        content.addView(voice, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(5); bottomMargin = dp(16)
        })
        content.addView(label("H6 SMART HELMET  •  RIDE SAFE", 10f, muted, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(8))
        })
        content.addView(label("หมายเหตุ: แบตเตอรี่, DSP และอินเตอร์คอมขึ้นอยู่กับการรองรับของอุปกรณ์", 10f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), dp(10))
        })

        scroll.addView(content)
        page.addView(scroll, LinearLayout.LayoutParams(-1, -1))
        setContentView(page)
    }

    private fun makeText(value: String, size: Float) = TextView(this).apply {
        text = value; textSize = size; setTextColor(0xFFF6F3ED.toInt())
        setPadding(0, 14, 0, 14)
    }

    private fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }
        parent.addView(button, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 7 })
    }

    private fun requestNeededPermissions() {
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (needed.isNotEmpty()) ActivityCompat.requestPermissions(this, needed.toTypedArray(), permissionRequest)
    }

    private fun refreshBluetooth() {
        try {
            val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
            val adapter: BluetoothAdapter? = manager.adapter
            if (adapter == null) {
                status.text = "Bluetooth: โทรศัพท์ไม่รองรับ"
                return
            }
            if (Build.VERSION.SDK_INT >= 31 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                status.text = "Bluetooth: กรุณาอนุญาต Nearby devices"
                return
            }
            status.text = if (adapter.isEnabled) "Bluetooth: เปิดใช้งานแล้ว • จับคู่ H6 ในการตั้งค่า Bluetooth" else "Bluetooth: ปิดอยู่"
        } catch (e: SecurityException) {
            status.text = "Bluetooth: ยังไม่ได้รับสิทธิ์"
        }
    }

    private fun startGps() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestNeededPermissions()
            toast("กรุณาอนุญาตตำแหน่ง แล้วกดเริ่ม GPS อีกครั้ง")
            return
        }
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1f, this)
            toast("เริ่มติดตาม GPS แล้ว")
        } catch (e: Exception) {
            toast("เปิด GPS ไม่สำเร็จ: ${e.message}")
        }
    }

    override fun onLocationChanged(location: Location) {
        lastLocation = location
        speed.text = "%.1f".format(Locale.US, location.speed * 3.6f)
    }

    private fun openNavigation() {
        val loc = lastLocation
        val uri = if (loc != null) {
            android.net.Uri.parse("google.navigation:q=${loc.latitude},${loc.longitude}")
        } else {
            android.net.Uri.parse("google.navigation:q=destination")
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps"))
        } catch (e: Exception) {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://maps.google.com")))
        }
    }

    private fun sendMediaKey(keyCode: Int) {
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, keyCode))
        toast("ส่งคำสั่งควบคุมเพลงแล้ว")
    }

    private fun startVoiceInput() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestNeededPermissions(); return
        }
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "th-TH")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "พูดคำสั่งที่ต้องการ")
            }
            startActivityForResult(intent, 702)
        } catch (e: Exception) { toast("ไม่พบบริการรู้จำเสียงในเครื่อง") }
    }

    @Deprecated("Deprecated by Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 702 && resultCode == RESULT_OK) {
            val phrase = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (phrase.isNotBlank()) {
                speak("คุณพูดว่า $phrase")
                toast("รับคำสั่ง: $phrase")
            }
        }
    }

    private fun speak(message: String) {
        if (::tts.isInitialized) tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, "h6-tts")
    }

    override fun onInit(statusCode: Int) {
        if (statusCode == TextToSpeech.SUCCESS) tts.language = Locale("th", "TH")
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        try { locationManager.removeUpdates(this) } catch (_: Exception) {}
        super.onDestroy()
    }
}
