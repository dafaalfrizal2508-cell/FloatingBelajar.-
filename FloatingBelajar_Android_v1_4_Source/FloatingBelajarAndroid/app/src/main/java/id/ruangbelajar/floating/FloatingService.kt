package id.ruangbelajar.floating

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.util.Base64
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.min

class FloatingService : Service() {
    private lateinit var wm: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var bubble: View? = null
    private var panel: View? = null
    private val channelId = "floating_study_assistant"

    // Foto soal pilihan pengguna (disimpan di cache aplikasi) dan draft panel,
    // supaya isi panel tidak hilang saat panel disembunyikan untuk membuka galeri.
    private var imagePath: String? = null
    private var imageBox: LinearLayout? = null
    private var imageThumb: ImageView? = null
    private var imageLabel: TextView? = null
    private var questionInput: EditText? = null
    private var webSearchBox: CheckBox? = null
    private var resultView: TextView? = null
    private var draftQuestion = ""
    private var draftWebSearch = false
    private var draftResult = ""

    companion object {
        const val ACTION_IMAGE_PICKED = "id.ruangbelajar.floating.IMAGE_PICKED"
        const val EXTRA_IMAGE_PATH = "image_path"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(41, buildNotification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        try { File(cacheDir, "foto_soal.jpg").delete() } catch (_: Exception) {}
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_IMAGE_PICKED) {
            intent.getStringExtra(EXTRA_IMAGE_PATH)?.let { imagePath = it }
            if (panel == null) showPanel()
            refreshImagePreview()
        }
        return START_STICKY
    }

    private fun overlayType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

    private fun params(width: Int, height: Int, gravity: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(width, height, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply {
            this.gravity = gravity
            x = 24
            y = 180
        }

    private fun rounded(color: Int, radius: Float = 24f): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun showBubble() {
        if (bubble != null) return
        val density = resources.displayMetrics.density
        val size = (58 * density).toInt()
        val b = TextView(this).apply {
            text = "RB"
            textSize = 17f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(93, 112, 255), 100f)
            elevation = 12f
        }
        val p = params(size, size, Gravity.TOP or Gravity.START)
        makeDraggable(b, p, true)
        wm.addView(b, p)
        bubble = b
    }

    private fun togglePanel() {
        if (panel == null) showPanel() else hidePanel()
    }

    private fun showPanel() {
        if (panel != null) return
        val density = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(Color.rgb(17, 26, 46), 22f)
            setPadding((12*density).toInt(), (10*density).toInt(), (12*density).toInt(), (10*density).toInt())
            elevation = 18f
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Color.rgb(37, 50, 80), 14f)
            setPadding((10*density).toInt(), (7*density).toInt(), (6*density).toInt(), (7*density).toInt())
        }
        val title = TextView(this).apply {
            text = "RuangBelajar AI"
            textSize = 16f
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val close = Button(this).apply {
            text = "×"
            textSize = 18f
            setOnClickListener { hidePanel() }
        }
        header.addView(title)
        header.addView(close)
        root.addView(header)

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (8*density).toInt(), 0, 0)
        }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val hint = TextView(this).apply {
            text = "Ketik soal atau pilih foto soal dari galeri untuk dipelajari. Panel ini tidak membaca layar aplikasi lain."
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(4, 0, 4, (8*density).toInt())
        }
        content.addView(hint)

        val endpoint = EditText(this).apply {
            this.hint = "URL backend AI, contoh https://domainmu/api/solve"
            textSize = 12f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setSingleLine(true)
            setPadding(12, 10, 12, 10)
            background = rounded(Color.rgb(29, 41, 65), 12f)
            setText(getSharedPreferences("floatingbelajar", MODE_PRIVATE).getString("endpoint", ""))
        }
        content.addView(endpoint)

        val accessToken = EditText(this).apply {
            this.hint = "Token aplikasi (samakan dengan APP_API_TOKEN di server)"
            textSize = 12f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setSingleLine(true)
            setPadding(12, 10, 12, 10)
            background = rounded(Color.rgb(29, 41, 65), 12f)
            setText(getSharedPreferences("floatingbelajar", MODE_PRIVATE).getString("app_token", ""))
        }
        val tokenParams = LinearLayout.LayoutParams(-1, -2)
        tokenParams.topMargin = (7*density).toInt()
        content.addView(accessToken, tokenParams)

        val question = EditText(this).apply {
            this.hint = "Tulis atau tempel soal di sini…"
            setText(draftQuestion)
            textSize = 14f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setPadding(12, 10, 12, 10)
            minLines = 3
            maxLines = 5
            gravity = Gravity.TOP
            background = rounded(Color.rgb(29, 41, 65), 12f)
        }
        val qParams = LinearLayout.LayoutParams(-1, (100*density).toInt())
        qParams.topMargin = (8*density).toInt()
        content.addView(question, qParams)
        questionInput = question

        val pickImage = Button(this).apply {
            text = "📷 Pilih foto soal dari galeri"
            setOnClickListener {
                hidePanel() // panel disembunyikan supaya tidak menutupi galeri; isinya disimpan
                startActivity(
                    Intent(this@FloatingService, PickImageActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
        content.addView(pickImage)

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, 4, 0, 4)
        }
        val thumb = ImageView(this).apply {
            adjustViewBounds = true
            maxHeight = (140 * density).toInt()
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = rounded(Color.rgb(29, 41, 65), 12f)
            setPadding(6, 6, 6, 6)
        }
        val label = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.LTGRAY)
            setPadding(4, 4, 4, 0)
        }
        val removeImage = Button(this).apply {
            text = "Hapus foto"
            setOnClickListener { clearImage() }
        }
        box.addView(thumb)
        box.addView(label)
        box.addView(removeImage)
        content.addView(box)
        imageBox = box
        imageThumb = thumb
        imageLabel = label

        val save = Button(this).apply {
            text = "Simpan URL backend"
            setOnClickListener {
                val value = endpoint.text.toString().trim()
                getSharedPreferences("floatingbelajar", MODE_PRIVATE).edit().putString("endpoint", value).apply()
                Toast.makeText(this@FloatingService, "URL backend disimpan", Toast.LENGTH_SHORT).show()
            }
        }
        content.addView(save)

        val webSearch = CheckBox(this).apply {
            text = "Izinkan AI mencari referensi web"
            isChecked = draftWebSearch
            textSize = 12f
            setTextColor(Color.LTGRAY)
            buttonTintList = android.content.res.ColorStateList.valueOf(Color.rgb(93, 224, 193))
            setPadding(2, 4, 2, 4)
        }
        content.addView(webSearch)
        webSearchBox = webSearch

        val result = TextView(this).apply {
            text = draftResult.ifBlank { "Jawaban AI atau kerangka belajar akan muncul di sini." }
            textSize = 12f
            setTextColor(Color.rgb(215, 225, 245))
            setPadding(10, 10, 10, 10)
            background = rounded(Color.rgb(25, 37, 59), 12f)
        }
        val rParams = LinearLayout.LayoutParams(-1, -2)
        rParams.topMargin = (8*density).toInt()
        content.addView(result, rParams)
        resultView = result

        val ask = Button(this).apply {
            text = "Tanya AI"
            setOnClickListener {
                val q = question.text.toString().trim()
                val ep = endpoint.text.toString().trim()
                if (q.isBlank() && imagePath == null) {
                    result.text = "Masukkan soal atau pilih foto soal terlebih dahulu."
                } else if (!ep.startsWith("https://")) {
                    result.text = "Masukkan URL backend HTTPS yang valid."
                } else {
                    val token = accessToken.text.toString().trim()
                    if (token.isBlank()) {
                        result.text = "Isi token aplikasi yang sama dengan APP_API_TOKEN di server."
                        return@setOnClickListener
                    }
                    getSharedPreferences("floatingbelajar", MODE_PRIVATE).edit()
                        .putString("endpoint", ep)
                        .putString("app_token", token)
                        .apply()
                    result.text = "Sedang menghubungi AI…"
                    isEnabled = false
                    requestAi(ep, q, token, webSearch.isChecked, imagePath, result) { isEnabled = true }
                }
            }
        }
        content.addView(ask)

        val localGuide = Button(this).apply {
            text = "Buat kerangka tanpa AI"
            setOnClickListener {
                val q = question.text.toString().trim()
                result.text = if (q.isBlank()) (if (imagePath != null) "Kerangka tanpa AI tidak bisa membaca foto. Ketik soalnya, atau pakai tombol Tanya AI." else "Masukkan soal terlebih dahulu.") else
                    "KERANGKA PEMBAHASAN\n\n1. Diketahui: catat data dan informasi pada soal.\n2. Ditanya: tulis hal yang harus dicari.\n3. Konsep: tentukan rumus atau teori yang sesuai.\n4. Penyelesaian: masukkan data, hitung bertahap, sertakan satuan.\n5. Kesimpulan: tulis hasil akhir dan periksa kembali.\n\nSoal: $q"
            }
        }
        content.addView(localGuide)

        val resize = TextView(this).apply {
            text = "Tarik pegangan ini untuk ubah ukuran ↘"
            textSize = 11f
            gravity = Gravity.END
            setTextColor(Color.rgb(160, 178, 211))
            setPadding(0, 8, 2, 0)
        }
        root.addView(resize)

        val w = min((330*density).toInt(), resources.displayMetrics.widthPixels - (24*density).toInt())
        val h = min((520*density).toInt(), (resources.displayMetrics.heightPixels*0.78f).toInt())
        val p = params(w, h, Gravity.TOP or Gravity.START).apply {
            x = (12*density).toInt()
            y = (80*density).toInt()
            flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        }
        makeDraggable(header, p, false)
        makeResizable(resize, p, density)
        wm.addView(root, p)
        panel = root
        refreshImagePreview()
    }

    private fun requestAi(endpoint: String, question: String, appToken: String, webSearch: Boolean, imageFile: String?, output: TextView, onDone: () -> Unit) {
        Thread {
            var connection: HttpURLConnection? = null
            val answer = try {
                connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 90000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Authorization", "Bearer $appToken")
                }
                val payload = JSONObject().put("question", question).put("webSearch", webSearch)
                if (imageFile != null) {
                    val bytes = File(imageFile).readBytes()
                    payload.put("imageBase64", Base64.encodeToString(bytes, Base64.NO_WRAP))
                    payload.put("imageMime", "image/jpeg")
                }
                val body = payload.toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() } ?: ""
                if (code !in 200..299) {
                    val msg = try { JSONObject(raw).optString("error", "HTTP $code") } catch (_: Exception) { "HTTP $code" }
                    "Permintaan gagal: $msg"
                } else {
                    val json = JSONObject(raw)
                    json.optString("answer").ifBlank { "Server tidak mengirim field answer." }
                }
            } catch (e: Exception) {
                "Gagal terhubung ke backend: ${e.localizedMessage ?: "periksa koneksi dan URL"}"
            } finally {
                connection?.disconnect()
            }
            mainHandler.post {
                draftResult = answer
                output.text = answer
                resultView?.text = answer
                onDone()
            }
        }.start()
    }

    private fun hidePanel() {
        if (panel != null) {
            draftQuestion = questionInput?.text?.toString().orEmpty()
            draftWebSearch = webSearchBox?.isChecked ?: false
            draftResult = resultView?.text?.toString().orEmpty()
        }
        panel?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        panel = null
        imageBox = null
        imageThumb = null
        imageLabel = null
        questionInput = null
        webSearchBox = null
        resultView = null
    }

    private fun refreshImagePreview() {
        val box = imageBox ?: return
        val file = imagePath?.let { File(it) }
        if (file == null || !file.exists()) {
            imageThumb?.setImageDrawable(null)
            box.visibility = View.GONE
            return
        }
        val bmp = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = 4 })
        imageThumb?.setImageBitmap(bmp)
        imageLabel?.text = "Foto soal terpilih (${file.length() / 1024} KB). Foto dikirim ke server AI untuk dibaca."
        box.visibility = View.VISIBLE
    }

    private fun clearImage() {
        imagePath?.let { try { File(it).delete() } catch (_: Exception) {} }
        imagePath = null
        refreshImagePreview()
    }

    private fun makeDraggable(view: View, p: WindowManager.LayoutParams, isBubble: Boolean) {
        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0
        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    sx = event.rawX; sy = event.rawY; ox = p.x; oy = p.y; true
                }
                MotionEvent.ACTION_MOVE -> {
                    p.x = ox + (event.rawX - sx).toInt()
                    p.y = oy + (event.rawY - sy).toInt()
                    try { wm.updateViewLayout(if (isBubble) bubble else panel, p) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isBubble && kotlin.math.abs(event.rawX-sx) < 8 && kotlin.math.abs(event.rawY-sy) < 8) togglePanel()
                    true
                }
                else -> true
            }
        }
    }

    private fun makeResizable(handle: View, p: WindowManager.LayoutParams, density: Float) {
        var sx=0f; var sy=0f; var sw=0; var sh=0
        handle.setOnTouchListener { _, e ->
            when(e.action) {
                MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; sw=p.width; sh=p.height; true }
                MotionEvent.ACTION_MOVE -> {
                    p.width = max((250*density).toInt(), min(resources.displayMetrics.widthPixels, sw+(e.rawX-sx).toInt()))
                    p.height = max((300*density).toInt(), min((resources.displayMetrics.heightPixels*0.9f).toInt(), sh+(e.rawY-sy).toInt()))
                    try { panel?.let { wm.updateViewLayout(it,p) } } catch (_: Exception) {}
                    true
                }
                else -> true
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "Floating study assistant", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, channelId) else @Suppress("DEPRECATION") Notification.Builder(this)
        return builder.setContentTitle("FloatingBelajar aktif")
            .setContentText("Ketuk bubble RB untuk membuka panel belajar.")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true).build()
    }

    override fun onDestroy() {
        hidePanel()
        imagePath?.let { try { File(it).delete() } catch (_: Exception) {} }
        imagePath = null
        bubble?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
