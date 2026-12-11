package com.example.skedarfppemob.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.example.skedarfppemob.model.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** Profil user + file foto profil dual-kamera, disimpan di penyimpanan internal aplikasi. */
class ProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("skedar_profile", Context.MODE_PRIVATE)
    private val dir = File(context.filesDir, "profile").apply { mkdirs() }
    private val resolver = context.contentResolver

    fun load(): Profile {
        if (!prefs.contains("joined")) prefs.edit().putLong("joined", System.currentTimeMillis()).apply()
        val main = prefs.getString("avatar_main", null)?.takeIf { File(it).exists() }
        return Profile(
            name = prefs.getString("name", "").orEmpty(),
            username = prefs.getString("username", "").orEmpty(),
            bio = prefs.getString("bio", "").orEmpty(),
            avatarMain = main,
            avatarPip = prefs.getString("avatar_pip", null)?.takeIf { main != null && File(it).exists() },
            avatarUpdatedAt = prefs.getLong("avatar_ts", 0L),
            joinedAt = prefs.getLong("joined", System.currentTimeMillis()),
        )
    }

    fun saveInfo(name: String, username: String, bio: String) {
        prefs.edit().putString("name", name).putString("username", username).putString("bio", bio).apply()
    }

    /** Simpan foto baru (nama file pakai timestamp supaya tampilan langsung ter-refresh), hapus yang lama. */
    suspend fun saveAvatar(main: Bitmap, pip: Bitmap?): Unit = withContext(Dispatchers.IO) {
        val ts = System.currentTimeMillis()
        val mainFile = File(dir, "avatar_main_$ts.jpg")
        mainFile.outputStream().use { scaled(main).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val pipFile = pip?.let { File(dir, "avatar_pip_$ts.jpg").also { f -> f.outputStream().use { o -> scaled(it).compress(Bitmap.CompressFormat.JPEG, 90, o) } } }
        dir.listFiles()?.filter { it != mainFile && it != pipFile }?.forEach { it.delete() }
        prefs.edit()
            .putString("avatar_main", mainFile.absolutePath)
            .putString("avatar_pip", pipFile?.absolutePath)
            .putLong("avatar_ts", ts)
            .apply()
    }

    /** Pakai foto momen yang sudah ada sebagai foto profil (tanpa foto kecil). */
    suspend fun avatarFromFile(path: String): Unit = withContext(Dispatchers.IO) {
        val ts = System.currentTimeMillis()
        val mainFile = File(dir, "avatar_main_$ts.jpg")
        File(path).copyTo(mainFile, overwrite = true)
        dir.listFiles()?.filter { it != mainFile }?.forEach { it.delete() }
        prefs.edit().putString("avatar_main", mainFile.absolutePath).remove("avatar_pip").putLong("avatar_ts", ts).apply()
    }

    /** Foto profil dari galeri: dikecilkan, diputar sesuai EXIF, lalu disimpan. */
    suspend fun avatarFromUri(uri: Uri): Unit = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 720) sample *= 2
        val raw = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Gambar tidak bisa dibaca")
        val degrees = runCatching {
            resolver.openInputStream(uri)?.use {
                when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)
        val img = if (degrees == 0f) raw
        else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(degrees) }, true)
        saveAvatar(img, null)
    }

    /** Thumbnail persegi kecil (JPEG Base64, ~10 KB) untuk profil publik di Firestore. */
    fun thumbBase64(path: String?, px: Int = 160): String? {
        if (path == null) return null
        return runCatching {
            val b = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 }) ?: return null
            val side = minOf(b.width, b.height)
            val square = Bitmap.createBitmap(b, (b.width - side) / 2, (b.height - side) / 2, side, side)
            val small = Bitmap.createScaledBitmap(square, px, px, true)
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, 72, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    /** Foto profil cukup 720px — hemat memori & penyimpanan. */
    private fun scaled(b: Bitmap): Bitmap {
        val max = 720
        val longest = maxOf(b.width, b.height)
        if (longest <= max) return b
        val f = max.toFloat() / longest
        return Bitmap.createScaledBitmap(b, (b.width * f).toInt(), (b.height * f).toInt(), true)
    }
}
