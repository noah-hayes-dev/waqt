package dev.noah.waqt

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
* The one place the phone talks to the thinking. The key is the user's own,
* pasted once and kept on the device; it is never in this file, the APK or
* the repo. Plain HttpURLConnection so the app carries no dependencies.
*/
object Bridge {
private const val MODEL = "gemini-3.8-flash"

fun ask(key: String, system: String, question: String): String {
val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent")
val conn = url.openConnection() as HttpURLConnection
conn.requestMethod = "POST"
conn.connectTimeout = 15000
conn.readTimeout = 30000
conn.doOutput = true
conn.setRequestProperty("content-type", "application/json")
conn.setRequestProperty("x-goog-api-key", key)
val body = JSONObject().apply {
put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
put("contents", JSONArray().put(JSONObject().apply {
put("role", "user")
put("parts", JSONArray().put(JSONObject().put("text", question)))
}))
put("generationConfig", JSONObject().put("temperature", 0.6).put("maxOutputTokens", 300))
}
conn.outputStream.use { it.write(body.toString().toByteArray()) }
val code = conn.responseCode
val stream = if (code in 200..299) conn.inputStream else conn.errorStream
val raw = stream?.bufferedReader()?.readText() ?: ""
if (code !in 200..299) throw IllegalStateException("HTTP $code ${raw.take(160)}")
val parts = JSONObject(raw).getJSONArray("candidates").getJSONObject(0)
.getJSONObject("content").getJSONArray("parts")
val sb = StringBuilder()
for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
return sb.toString().trim()
}
}
