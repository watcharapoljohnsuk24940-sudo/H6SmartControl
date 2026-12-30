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
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 28, 24, 24)
            setBackgroundColor(0xFF101B32.toInt())
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = TextView(this).apply {
            text = "H6 SMART CONTROL"
            textSize = 25f
            setTextColor(0xFFC9A96E.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "GEARELEC H6 • SMART HELMET"
            textSize = 13f
            setTextColor(0xFFF6F3ED.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 22)
        }
        status = makeText("Bluetooth: กำลังตรวจสอบ…", 17f)
        speed = makeText("ความเร็ว GPS: -- km/h", 22f)
        content.addView(title); content.addView(subtitle); content.addView(status); content.addView(speed)
        addButton(content, "ตรวจสอบ Bluetooth") { refreshBluetooth() }
        addButton(content, "ตั้งค่า Bluetooth") { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        addButton(content, "เริ่มติดตาม GPS") { startGps() }
        addButton(content, "เปิดนำทาง Google Maps") { openNavigation() }
        addButton(content, "เล่น / หยุดเพลง") { sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) }
        addButton(content, "เพลงถัดไป") { sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_NEXT) }
        addButton(content, "เพลงก่อนหน้า") { sendMediaKey(android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS) }
        addButton(content, "สั่งงานด้วยเสียง") { startVoiceInput() }
        addButton(content, "ทดสอบเสียงพูด") { speak("ระบบ H6 Smart Control พร้อมใช้งาน") }
        val note = makeText(
            "หมายเหตุ: แอปนี้ควบคุมเสียงผ่าน Android และแสดงข้อมูล GPS เบื้องต้น " +
            "ไม่ได้แก้เฟิร์มแวร์หรือ DSP ของ GEARELEC H6 และยังไม่สามารถอ่านแบตเตอรี่/ควบคุมอินเตอร์คอม " +
            "หากอุปกรณ์ไม่เปิดเผยข้อมูลดังกล่าวผ่าน Bluetooth",
            13f
        )
        note.setPadding(0, 18, 0, 0)
        content.addView(note)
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
