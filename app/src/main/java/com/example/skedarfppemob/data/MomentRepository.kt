package com.example.skedarfppemob.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import com.example.skedarfppemob.model.Moment
import com.example.skedarfppemob.model.PlaceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Menyimpan momen dual-kamera (foto + lokasi + tempat) di penyimpanan internal aplikasi. */
class MomentRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("skedar_moments", Context.MODE_PRIVATE)
    private val dir = File(context.filesDir, "moments").apply { mkdirs() }

    fun load(): List<Moment> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
                .filter { File(it.filePath).exists() }
                .sortedByDescending { it.timestamp }
        } catch (_: Exception) { emptyList() }
    }

    suspend fun add(
        bitmap: Bitmap,
        placeName: String?,
        placeType: PlaceType?,
        lat: Double?,
        lng: Double?,
        caption: String?,
        frontFirst: Boolean,
        placeId: String? = null,
    ): Moment = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val file = File(dir, "$id.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val m = Moment(id, file.absolutePath, System.currentTimeMillis(), placeName, placeType, lat, lng, caption, frontFirst, placeId)
        persist(load() + m)
        m
    }

    fun delete(m: Moment) {
        File(m.filePath).delete()
        persist(load().filterNot { it.id == m.id })
    }

    /** Salin ke galeri (Pictures/SKEDAR). Android 10+ tidak butuh izin tambahan. */
    suspend fun exportToGallery(m: Moment): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "SKEDAR_${m.timestamp}.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SKEDAR")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext false
        context.contentResolver.openOutputStream(uri)?.use { out -> File(m.filePath).inputStream().use { it.copyTo(out) } }
        true
    }

    private fun persist(list: List<Moment>) {
        val arr = JSONArray()
        list.forEach { arr.put(toJson(it)) }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private fun toJson(m: Moment) = JSONObject().apply {
        put("id", m.id); put("file", m.filePath); put("ts", m.timestamp)
        put("place", m.placeName ?: ""); put("ptype", m.placeType?.name ?: "")
        m.latitude?.let { put("lat", it) }; m.longitude?.let { put("lng", it) }
        put("caption", m.caption ?: ""); put("front", m.frontFirst)
        put("pid", m.placeId ?: "")
    }

    private fun fromJson(o: JSONObject) = Moment(
        id = o.optString("id"),
        filePath = o.optString("file"),
        timestamp = o.optLong("ts"),
        placeName = o.optString("place").ifBlank { null },
        placeType = o.optString("ptype").takeIf { it.isNotBlank() }?.let { runCatching { PlaceType.valueOf(it) }.getOrNull() },
        latitude = if (o.has("lat")) o.optDouble("lat") else null,
        longitude = if (o.has("lng")) o.optDouble("lng") else null,
        caption = o.optString("caption").ifBlank { null },
        frontFirst = o.optBoolean("front"),
        placeId = o.optString("pid").ifBlank { null },
    )

    companion object { private const val KEY = "moments_v1" }
}
