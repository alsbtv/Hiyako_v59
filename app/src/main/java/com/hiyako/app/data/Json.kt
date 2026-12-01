package com.hiyako.app.data

import org.json.JSONArray
import org.json.JSONObject

/** org.json turns a JSON null into the text "null"; these helpers return a real null instead. */
fun JSONObject.str(key: String): String? {
    if (isNull(key)) return null
    val s = optString(key)
    return if (s.isEmpty()) null else s
}

fun JSONObject.int(key: String): Int? {
    if (isNull(key)) return null
    return optInt(key)
}

fun JSONObject.bool(key: String, default: Boolean = false): Boolean {
    if (isNull(key)) return default
    return optBoolean(key, default)
}

fun JSONArray.objects(): List<JSONObject> {
    val out = ArrayList<JSONObject>(length())
    for (i in 0 until length()) {
        val o = optJSONObject(i)
        if (o != null) out.add(o)
    }
    return out
}

fun JSONArray.strings(): List<String> {
    val out = ArrayList<String>(length())
    for (i in 0 until length()) {
        if (isNull(i)) continue
        val s = optString(i)
        if (s.isNotEmpty()) out.add(s)
    }
    return out
}
