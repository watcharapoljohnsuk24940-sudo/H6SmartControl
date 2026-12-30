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
        val navy = 0xFF080D18.toInt()
        val panel = 0xFF131D2D.toInt()
        val gold = 0xFFD6B36A.toInt()
        val white = 0xFFF4F1E8.toInt()
        val muted = 0xFF91A0B5.toInt()

        fun cardBackground(color: Int, stroke: Int = 0xFF26364C.toInt()) =
            android.graphics.drawable.GradientDrawable().apply {
                setColor(color); cornerRadius = 22f; setStroke(1, stroke)
            }

        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 26, 20, 24)
            setBackgroundColor(navy)
        }
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(0, 4, 0, 20)
        }
        header.addView(TextView(this).apply {
            text = "H6"; textSize = 15f; setTextColor(gold); gravity = Gravity.CENTER
            letterSpacing = 0.35f
        })
        header.addView(TextView(this).apply {
            text = "SMART CONTROL"; textSize = 29f; setTextColor(white)
            gravity = Gravity.CENTER; setTypeface(null, android.graphics.Typeface.BOLD)
            letterSpacing = 0.08f
        })
        header.addView(TextView(this).apply {
            text = "GEARELEC  •  SMART HELMET SYSTEM"; textSize = 10f
            setTextColor(muted); gravity = Gravity.CENTER; letterSpacing = 0.16f
            setPadding(0, 5, 0, 0)
        })
        content.addView(header)

        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(18, 15, 18, 15)
            background = cardBackground(panel)
        }
        statusCard.addView(TextView(this).apply {
            text = "DEVICE CONNECTION"; textSize = 10f; setTextColor(gold)
            letterSpacing = 0.12f; setTypeface(null, android.graphics.Typeface.BOLD)
        })
        status = TextView(this).apply {
            text = "Bluetooth: กำลังตรวจสอบ…"; textSize = 15f
            setTextColor(white); setPadding(0, 8, 0, 0)
        }
        statusCard.addView(status)
        content.addView(statusCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 14 })

        val speedCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(18, 20, 18, 20)
            background = cardBackground(0xFF17263A.toInt(), gold)
        }
        speedCard.addView(TextView(this).apply {
            text = "LIVE GPS SPEED"; textSize = 11f; setTextColor(gold)
            letterSpacing = 0.16f; gravity = Gravity.CENTER
        })
        speed = TextView(this).apply {
            text = "--"; textSize = 58f; setTextColor(white)
            gravity = Gravity.CENTER; setTypeface(null, android.graphics.Typeface.BOLD)
        }
        speedCard.addView(speed)
        speedCard.addView(TextView(this).apply {
            text = "KM / H"; textSize = 11f; setTextColor(muted)
            gravity = Gravity.CENTER; letterSpacing = 0.2f
        })
        content.addView(speedCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 })

        content.addView(TextView(this).apply {
            text = "RIDE CONTROL"; textSize = 12f; setTextColor(gold)
            setTypeface(null, android.graphics.Typeface.BOLD); letterSpacing = 0.12f
            setPadding(2, 0, 0, 10)
        })
        fun actionButton(label: String, detail: String, action: () -> Unit): TextView {
            return TextView(this).apply {
                text = "$label\n$detail"; textSize = 14f; setTextColor(white)
                gravity = Gravity.CENTER_VERTICAL; setPadding(15, 15, 12, 15)
                background = cardBackground(panel)
                setOnClickListener { action() }
            }
        }
        fun addPair(a: TextView, b: TextView) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(a, LinearLayout.LayoutParams(0, 66, 1f).apply { rightMargin = 6 })
            row.addView(b, LinearLayout.LayoutParams(0, 66, 1f).apply { leftMargin = 6 })
            content.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 })
        }
        addPair(
            actionButton("⌁  Bluetooth", "ตรวจสอบอุปกรณ์") { refreshBluetooth() },
            actionButton("⚙  ตั้งค่า", "Bluetooth settings") { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        )
        addPair(
            actionButton("◎  GPS Tracking", "เริ่มติดตามความเร็ว") { startGps() },
            actionButton("➤  Navigation", "เปิด Google Maps") { openNavigation() }
        )
        content.addView(TextView(this).apply {
            text = "AUDIO & VOICE"; textSize = 12f; setTextColor(gold)
            setTypeface(null, android.graphics.Typeface.BOLD); letterSpacing = 0.12f
            setPadding(2, 8, 0, 10)
        })
        addPair(
            actionButton("Ⅱ  Play / Pause", "ควบคุมเพลง") { sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) },
            actionButton("»  Next Track", "เพลงถัดไป") { sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT) }
        )
        addPair(
            actionButton("«  Previous", "เพลงก่อนหน้า") { sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS) },
            actionButton("◉  Voice AI", "สั่งงานภาษาไทย") { startVoiceInput() }
        )
        val voice = TextView(this).apply {
            text = "ทดสอบเสียงพูดภาษาไทย"; textSize = 13f; setTextColor(gold)
            gravity = Gravity.CENTER; setPadding(12, 14, 12, 14)
            background = cardBackground(navy, gold)
            setOnClickListener { speak("ระบบ H6 Smart Control พร้อมใช้งาน") }
        }
        content.addView(voice, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 2; bottomMargin = 14 })
        content.addView(TextView(this).apply {
            text = "H6 SMART HELMET  /  RIDE SAFE\nหมายเหตุ: การอ่านแบตเตอรี่ การปรับ DSP และอินเตอร์คอม ต้องอาศัยการรองรับจากตัวอุปกรณ์"
            textSize = 10f; setTextColor(muted); gravity = Gravity.CENTER
            setPadding(8, 8, 8, 12)
        })
        scroll.addView(content); page.addView(scroll); setContentView(page)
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
        speed.text = "ความเร็ว GPS: ${"%.1f".format(Locale.US, location.speed * 3.6f)} km/h"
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
