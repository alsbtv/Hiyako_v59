package com.hiyako.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Application-wide scope for work that must outlive a screen. Never use GlobalScope. */
object AppScope {
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

object Net {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Like execute, but an answer with a non-2xx code is returned too, together with its code.
     * AniList answers 404 with partial data plus an errors list when one alias finds nothing.
     */
    suspend fun executeAny(request: Request): Pair<Int, String> = suspendCancellableCoroutine { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { r ->
                        val text = r.body?.string().orEmpty()
                        if (cont.isActive) cont.resume(Pair(r.code, text))
                    }
                } catch (e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }
            }
        })
    }

    /** Runs one HTTP call; cancelling the coroutine cancels the call. Returns the response body text. */
    suspend fun execute(request: Request): String = suspendCancellableCoroutine { cont ->
        val call = client.newCall(request)
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isActive) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    response.use { r ->
                        if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
                        val text = r.body?.string().orEmpty()
                        if (cont.isActive) cont.resume(text)
                    }
                } catch (e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }
            }
        })
    }
}

object AniListApi {
    private const val URL = "https://graphql.anilist.co"
    private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()

    /** Sends one GraphQL query and returns the "data" object. Failures are thrown as IOException. */
    suspend fun query(query: String, variables: JSONObject? = null): JSONObject {
        val payload = JSONObject().put("query", query)
        if (variables != null) payload.put("variables", variables)
        val request = Request.Builder()
            .url(URL)
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_TYPE))
            .build()
        val (code, text) = Net.executeAny(request)
        try {
            val root = JSONObject(text)
            val msg = root.optJSONArray("errors")?.optJSONObject(0)?.optString("message")
            val data = root.optJSONObject("data")
            if (data == null) {
                throw IOException("HTTP $code: " + if (msg.isNullOrEmpty()) "empty response" else msg)
            }
            if (!msg.isNullOrEmpty() || code !in 200..299) {
                Log.w("AniList", "partial answer, HTTP $code: $msg")
            }
            return data
        } catch (e: JSONException) {
            throw IOException("HTTP $code: bad json", e)
        }
    }
}

/** Small local cache kept in its own preferences file, separate from user data in Store. */
object LocalCache {
    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("hiyako_cache", Context.MODE_PRIVATE)
    }

    fun put(key: String, value: String) {
        prefs?.edit()?.putString(key, value)?.putLong("t_$key", System.currentTimeMillis())?.apply()
    }

    fun get(key: String): String? = prefs?.getString(key, null)

    /** Milliseconds since the entry was stored; Long.MAX_VALUE when there is none. */
    fun ageMillis(key: String): Long {
        val t = prefs?.getLong("t_$key", 0L) ?: 0L
        return if (t == 0L) Long.MAX_VALUE else System.currentTimeMillis() - t
    }
}
