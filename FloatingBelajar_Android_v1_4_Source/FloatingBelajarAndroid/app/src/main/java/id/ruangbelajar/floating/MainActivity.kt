package id.ruangbelajar.floating

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private val requestOverlay = 701

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xFF10182B.toInt())
        }
        val title = TextView(this).apply {
            text = "FloatingBelajar"
            textSize = 28f
            setTextColor(0xFFFFFFFF.toInt())
        }
        val desc = TextView(this).apply {
            text = "Asisten belajar mengambang: bubble + panel yang bisa dipindah dan diubah ukurannya."
            textSize = 15f
            setTextColor(0xFFB8C4DE.toInt())
            setPadding(0, pad / 2, 0, pad)
        }
        val start = Button(this).apply {
            text = "Aktifkan floating assistant"
            setOnClickListener { enableOverlay() }
        }
        val stop = Button(this).apply {
            text = "Matikan floating assistant"
            setOnClickListener { stopService(Intent(this@MainActivity, FloatingService::class.java)) }
        }
        val note = TextView(this).apply {
            text = "Izin overlay diperlukan agar bubble tampil di atas aplikasi lain. Gunakan hanya untuk belajar; aplikasi tidak membaca layar, mengambil soal tersembunyi, atau melewati sistem ujian."
            textSize = 13f
            setTextColor(0xFF9EABC6.toInt())
            setPadding(0, pad, 0, 0)
        }
        layout.addView(title)
        layout.addView(desc)
        layout.addView(start)
        layout.addView(stop)
        layout.addView(note)
        setContentView(layout)
    }

    private fun enableOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivityForResult(intent, requestOverlay)
        } else {
            startAssistant()
        }
    }

    @Deprecated("Deprecated in Android API, retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestOverlay && Settings.canDrawOverlays(this)) startAssistant()
    }

    private fun startAssistant() {
        val intent = Intent(this, FloatingService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
        else startService(intent)
    }
}
