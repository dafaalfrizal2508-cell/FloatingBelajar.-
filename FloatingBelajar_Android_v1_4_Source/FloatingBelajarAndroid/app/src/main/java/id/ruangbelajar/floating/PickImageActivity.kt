package id.ruangbelajar.floating

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.math.max

/**
 * Activity transparan untuk memilih foto soal dari galeri.
 * Pengguna memilih sendiri satu foto; foto diperkecil lalu diserahkan ke FloatingService.
 */
class PickImageActivity : Activity() {
    private val requestPick = 702
    private val maxSide = 1600

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return // picker sudah terbuka, tunggu hasilnya
        val pick = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        try {
            startActivityForResult(Intent.createChooser(pick, "Pilih foto soal"), requestPick)
        } catch (e: Exception) {
            Toast.makeText(this, "Tidak ada aplikasi galeri yang bisa dibuka.", Toast.LENGTH_LONG).show()
            notifyService(null)
            finish()
        }
    }

    @Deprecated("Deprecated in Android API, retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode != requestPick || resultCode != RESULT_OK || uri == null) {
            notifyService(null)
            finish()
            return
        }
        Thread {
            val path = try { prepareImage(uri) } catch (e: Exception) { null }
            runOnUiThread {
                if (path == null) {
                    Toast.makeText(this, "Foto tidak bisa dibaca. Coba foto lain.", Toast.LENGTH_LONG).show()
                }
                notifyService(path)
                finish()
            }
        }.start()
    }

    private fun notifyService(path: String?) {
        val intent = Intent(applicationContext, FloatingService::class.java)
            .setAction(FloatingService.ACTION_IMAGE_PICKED)
        if (path != null) intent.putExtra(FloatingService.EXTRA_IMAGE_PATH, path)
        applicationContext.startService(intent)
    }

    private fun prepareImage(uri: Uri): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp = contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val rotation = contentResolver.openInputStream(uri)?.use { exifRotation(it) } ?: 0
        val longest = max(bmp.width, bmp.height)
        val scale = if (longest > maxSide) maxSide.toFloat() / longest else 1f
        if (scale < 1f || rotation != 0) {
            val m = Matrix().apply {
                postScale(scale, scale)
                if (rotation != 0) postRotate(rotation.toFloat())
            }
            val out = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            if (out !== bmp) bmp.recycle()
            bmp = out
        }

        // JPEG tidak punya transparansi: PNG transparan diberi latar putih supaya tulisan tetap terbaca.
        if (bmp.hasAlpha()) {
            val flat = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
            Canvas(flat).apply {
                drawColor(Color.WHITE)
                drawBitmap(bmp, 0f, 0f, null)
            }
            bmp.recycle()
            bmp = flat
        }

        val file = File(cacheDir, "foto_soal.jpg")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bmp.recycle()
        return file.absolutePath
    }

    private fun exifRotation(input: InputStream): Int = try {
        when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } catch (_: Exception) {
        0
    }
}
