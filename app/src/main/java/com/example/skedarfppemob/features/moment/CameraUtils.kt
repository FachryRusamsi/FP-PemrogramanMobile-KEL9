package com.example.skedarfppemob.features.moment

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.LifecycleCameraController
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

private val captureExecutor = Executors.newSingleThreadExecutor()

/** Ambil foto lalu kembalikan bitmap yang sudah tegak (dirotasi) dan di-mirror untuk kamera depan. */
suspend fun LifecycleCameraController.captureUpright(mirror: Boolean, maxEdge: Int = 1600): Bitmap =
    suspendCancellableCoroutine { cont ->
        takePicture(captureExecutor, object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val result = runCatching { image.toUprightBitmap(mirror, maxEdge) }
                image.close()
                result.fold({ cont.resume(it) }, { cont.resumeWithException(it) })
            }

            override fun onError(exception: ImageCaptureException) {
                cont.resumeWithException(exception)
            }
        })
    }

private fun ImageProxy.toUprightBitmap(mirror: Boolean, maxEdge: Int): Bitmap {
    val buffer = planes[0].buffer
    val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }

    // Decode dengan inSampleSize supaya foto 12–50 MP tidak bikin OutOfMemory.
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: error("Gagal decode foto")

    val scale = (maxEdge.toFloat() / max(raw.width, raw.height)).coerceAtMost(1f)
    val m = Matrix().apply {
        postScale(scale, scale)
        postRotate(imageInfo.rotationDegrees.toFloat())
        if (mirror) postScale(-1f, 1f)
    }
    val out = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true)
    if (out !== raw) raw.recycle()
    return out
}

/**
 * Gabungkan dua foto ala BeReal: [main] penuh, [pip] kecil di pojok kiri atas dengan sudut membulat,
 * ditambah label tempat & waktu di bawah.
 */
fun composeMoment(main: Bitmap, pip: Bitmap?, placeName: String?, timestamp: Long): Bitmap {
    val w = main.width
    val h = main.height
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    c.drawBitmap(main, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))

    if (pip != null) {
        val margin = w * 0.04f
        val pipW = w * 0.31f
        val pipH = pipW * pip.height / pip.width
        val rect = RectF(margin, margin, margin + pipW, margin + pipH)
        val radius = pipW * 0.13f
        val border = w * 0.008f

        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
        c.drawRoundRect(RectF(rect.left - border, rect.top - border, rect.right + border, rect.bottom + border), radius + border, radius + border, p)
        c.save()
        c.clipPath(Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) })
        c.drawBitmap(pip, null, rect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        c.restore()
    }

    // Gradien bawah + teks
    val gradH = h * 0.22f
    c.drawRect(0f, h - gradH, w.toFloat(), h.toFloat(), Paint().apply {
        shader = LinearGradient(0f, h - gradH, 0f, h.toFloat(), Color.TRANSPARENT, 0xB3000000.toInt(), Shader.TileMode.CLAMP)
    })
    val pad = w * 0.045f
    val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = w * 0.05f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(6f, 0f, 2f, 0x80000000.toInt())
    }
    val sub = Paint(title).apply { textSize = w * 0.033f; typeface = Typeface.DEFAULT; color = 0xDDFFFFFF.toInt() }
    val time = SimpleDateFormat("EEE, d MMM yyyy • HH.mm", Locale.forLanguageTag("id")).format(Date(timestamp))
    c.drawText(placeName?.let { "📍 $it" } ?: "skena hari ini.", pad, h - pad - sub.textSize * 1.4f, title)
    c.drawText(time, pad, h - pad, sub)

    // Brand kecil kanan atas
    val brand = Paint(sub).apply { textAlign = Paint.Align.RIGHT; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    c.drawText("SKEDAR.", w - pad, pad + brand.textSize, brand)
    return out
}
