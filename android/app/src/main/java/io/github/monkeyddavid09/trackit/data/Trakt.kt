package io.github.monkeyddavid09.trackit.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.KeyStore
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

object TraktConfig {
    // Trakt Production app 302319 (granted 2027-01-02). The Client ID is
    // a PUBLIC identifier — safe to embed, it is not a secret. Auth is
    // PKCE/device-code with no client secret anywhere in the app, so
    // anyone in Rohit's circle can download TrackIt and sign in with
    // their own Trakt account.
    const val CLIENT_ID = "y9mwbpcHOLWGIlfAvGkI1ew42xYcPTeFDALDOSZPztM"
    const val BASE = "https://api.trakt.tv"
}

/** AES-GCM token storage backed by AndroidKeyStore. */
class SecureStore(context: Context) {
    private val prefs = context.getSharedPreferences("trackit_secure", Context.MODE_PRIVATE)
    private val alias = "trackit_token_key"

    private fun key(): javax.crypto.SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }

    fun put(name: String, value: String?) {
        if (value == null) { prefs.edit().remove(name).apply(); return }
        runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val enc = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val stored = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(enc, Base64.NO_WRAP)
            prefs.edit().putString(name, stored).apply()
        }
    }

    fun get(name: String): String? {
        val stored = prefs.getString(name, null) ?: return null
        return runCatching {
            val (ivB64, dataB64) = stored.split(":", limit = 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE, key(),
                GCMParameterSpec(128, Base64.decode(ivB64, Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(dataB64, Base64.NO_WRAP)), Charsets.UTF_8)
        }.getOrNull()
    }

    fun clear() { prefs.edit().clear().apply() }
}

@Entity(tableName = "cache")
data class CacheEntity(@PrimaryKey val key: String, val json: String, val updatedAt: Long)

@Dao
interface CacheDao {
    @Query("SELECT * FROM cache WHERE key = :key") suspend fun get(key: String): CacheEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(entity: CacheEntity)
    @Query("DELETE FROM cache") suspend fun clear()
    @Query("DELETE FROM cache WHERE key = :key") suspend fun delete(key: String)
    @Query("DELETE FROM cache WHERE key LIKE :prefix || '%'") suspend fun deleteLike(prefix: String)
}

@Database(entities = [CacheEntity::class], version = 1, exportSchema = false)
abstract class TrackItDb : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    companion object {
        @Volatile private var instance: TrackItDb? = null
        fun get(context: Context): TrackItDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, TrackItDb::class.java, "trackit.db")
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}

data class ApiResult(val code: Int, val body: JsonElement?, val headers: Map<String, String>)

class TraktClient(private val secure: SecureStore) {
    private val http = OkHttpClient.Builder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 24; maxRequestsPerHost = 6 })
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    var accessToken: String?
        get() = secure.get("access_token")
        set(v) = secure.put("access_token", v)
    var refreshToken: String?
        get() = secure.get("refresh_token")
        set(v) = secure.put("refresh_token", v)

    val isLoggedIn get() = !accessToken.isNullOrBlank()

    /** Called when an authenticated request still 401s after a refresh
     *  attempt (e.g. a token issued under the old dev app). Store turns
     *  this into a one-time re-login prompt; nothing local is wiped. */
    var onAuthFailure: (() -> Unit)? = null

    @Volatile private var refreshing = false

    /** Refresh-token grant (public client, no secret). True on success. */
    suspend fun refreshAccessToken(): Boolean {
        val refresh = refreshToken?.takeIf { it.isNotBlank() } ?: return false
        if (refreshing) return false
        refreshing = true
        try {
            val body = JsonObject().apply {
                addProperty("refresh_token", refresh)
                addProperty("client_id", TraktConfig.CLIENT_ID)
                addProperty("grant_type", "refresh_token")
            }
            val res = rawRequest("POST", "/oauth/token", body, auth = false)
            val obj = res.body as? JsonObject ?: return false
            if (res.code !in 200..299) return false
            val access = obj.s("access_token")?.takeIf { it.isNotBlank() }
                ?: return false
            accessToken = access
            obj.s("refresh_token")?.takeIf { it.isNotBlank() }
                ?.let { refreshToken = it }
            return true
        } finally {
            refreshing = false
        }
    }

    suspend fun request(
        method: String, path: String, body: JsonObject? = null, auth: Boolean = true,
    ): ApiResult {
        val first = rawRequest(method, path, body, auth)
        if (first.code != 401 || !auth || accessToken.isNullOrBlank()) return first
        // Expired token, or one issued under the old dev app: try one
        // refresh, retry once, then ask for a fresh login (no wipe).
        if (refreshAccessToken()) {
            val retry = rawRequest(method, path, body, auth)
            if (retry.code != 401) return retry
        }
        onAuthFailure?.invoke()
        return first
    }

    private suspend fun rawRequest(
        method: String, path: String, body: JsonObject? = null, auth: Boolean = true,
    ): ApiResult = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(TraktConfig.BASE + path)
            .header("Content-Type", "application/json")
            .header("trakt-api-version", "2")
            .header("trakt-api-key", TraktConfig.CLIENT_ID)
            .header("User-Agent", "TrackIt/2.0 (Android)")
        if (auth) accessToken?.let { builder.header("Authorization", "Bearer $it") }
        when (method) {
            "POST" -> builder.post((body?.toString() ?: "{}").toRequestBody("application/json".toMediaType()))
            "PUT" -> builder.put((body?.toString() ?: "{}").toRequestBody("application/json".toMediaType()))
            "DELETE" -> if (body != null) builder.delete(body.toString().toRequestBody("application/json".toMediaType())) else builder.delete()
            else -> builder.get()
        }
        runCatching {
            http.newCall(builder.build()).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                val json = if (text.isBlank()) null else runCatching { JsonParser.parseString(text) }.getOrNull()
                ApiResult(resp.code, json, resp.headers.toMap())
            }
        }.getOrElse { ApiResult(-1, null, emptyMap()) }
    }

    suspend fun get(path: String): JsonElement? = request("GET", path).body
    suspend fun getArray(path: String): List<JsonElement> =
        (get(path) as? JsonArray)?.toList() ?: emptyList()
    suspend fun getObject(path: String): JsonObject? = get(path) as? JsonObject
    suspend fun post(path: String, body: JsonObject): ApiResult = request("POST", path, body)
}
