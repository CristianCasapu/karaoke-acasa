package ro.cristiancasapu.karaoke.log

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

@Suppress("PropertyName")
@Serializable
data class Device(val model: String, val android: String, val app_version: String, val install_id: String)

@Serializable
private class TelemetryBatch(val device: Device, val events: List<LogEvent>)

/** `POST /api/v1/telemetry`: true only when the server kept the events (204). */
class TelemetryApi(private val baseUrl: String, private val token: String, private val client: OkHttpClient) {
    private val json = Json { encodeDefaults = true }

    suspend fun send(device: Device, events: List<LogEvent>): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(TelemetryBatch.serializer(), TelemetryBatch(device, events))
                .toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url("$baseUrl/api/v1/telemetry").header("Authorization", "Bearer $token").post(body).build()
            // 413: this batch is too big and will be every time; it is given up so the log behind it can go (audit 2026-12-09).
            client.newCall(req).execute().use { it.code == 204 || it.code == 413 }
        }.getOrDefault(false)
    }

    /** `POST /api/v1/devices`: true when the server kept the profile (200). */
    suspend fun register(profile: DeviceProfile): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val body = json.encodeToString(DeviceProfile.serializer(), profile).toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url("$baseUrl/api/v1/devices").header("Authorization", "Bearer $token").post(body).build()
            client.newCall(req).execute().use { it.code == 200 }
        }.getOrDefault(false)
    }
}
