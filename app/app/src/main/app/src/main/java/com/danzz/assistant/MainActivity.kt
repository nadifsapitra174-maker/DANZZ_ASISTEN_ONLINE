
package com.danzz.assistant

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import android.view.ViewGroup
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var chat: LinearLayout
    private lateinit var input: EditText
    private lateinit var key: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12, 15, 25)
        window.navigationBarColor = Color.rgb(12, 15, 25)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 20, 18, 12)
            setBackgroundColor(Color.rgb(12, 15, 25))
        }

        val title = TextView(this).apply {
            text = "✦ DANZZ AI"
            textSize = 27f
            setTextColor(Color.rgb(100, 190, 255))
            gravity = Gravity.CENTER
        }
        root.addView(title)

        status = TextView(this).apply {
            text = "ASISTEN ONLINE • GROQ AI"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
        }
        root.addView(status)

        key = EditText(this).apply {
            hint = "Masukkan Groq API Key"
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.rgb(35, 40, 55))
            setPadding(12, 8, 12, 8)
            setText(getPreferences(0).getString("key", ""))
        }
        root.addView(key, LinearLayout.LayoutParams(-1, 55))

        val save = Button(this).apply {
            text = "SIMPAN API KEY"
            setOnClickListener {
                getPreferences(0).edit()
                    .putString("key", key.text.toString().trim())
                    .apply()
                Toast.makeText(this@MainActivity, "API Key tersimpan", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(save)

        val scroll = ScrollView(this)
        chat = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(5, 10, 5, 10)
        }
        scroll.addView(chat)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        addMessage("DANZZ", "Halo! Aku DANZZ AI. Tanyakan apa saja.")

        input = EditText(this).apply {
            hint = "Tulis pertanyaan..."
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.rgb(35, 40, 55))
        }
        root.addView(input, LinearLayout.LayoutParams(-1, 55))

        val send = Button(this).apply {
            text = "KIRIM PERTANYAAN ➤"
            setOnClickListener { sendMessage() }
        }
        root.addView(send)

        setContentView(root)
    }

    private fun addMessage(who: String, message: String) {
        val tv = TextView(this).apply {
            text = "$who\n$message"
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(14, 12, 14, 12)
            setBackgroundColor(Color.rgb(35, 40, 55))
        }
        val params = LinearLayout.LayoutParams(
            -1, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(0, 8, 0, 8)
        chat.addView(tv, params)
    }

    private fun sendMessage() {
        val question = input.text.toString().trim()
        val apiKey = key.text.toString().trim()

        if (question.isEmpty()) return
        if (apiKey.isEmpty()) {
            Toast.makeText(this, "Masukkan API Key Groq dahulu", Toast.LENGTH_LONG).show()
            return
        }

        input.setText("")
        addMessage("KAMU", question)
        status.text = "DANZZ sedang berpikir..."

        executor.execute {
            try {
                val connection = URL(
                    "https://api.groq.com/openai/v1/chat/completions"
                ).openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 45000
                connection.setRequestProperty("Authorization", "Bearer $apiKey")
                connection.setRequestProperty("Content-Type", "application/json")
                connection.doOutput = true

                val messages = JSONArray()
                    .put(JSONObject()
                        .put("role", "system")
                        .put("content", "Kamu DANZZ AI. Jawab dengan jelas, ramah, dan gunakan bahasa Indonesia jika pengguna menggunakan bahasa Indonesia."))
                    .put(JSONObject()
                        .put("role", "user")
                        .put("content", question))

                val body = JSONObject()
                    .put("model", "llama-3.3-70b-versatile")
                    .put("messages", messages)
                    .put("temperature", 0.7)

                connection.outputStream.use {
                    it.write(body.toString().toByteArray(Charsets.UTF_8))
                }

                val stream = if (connection.responseCode in 200..299)
                    connection.inputStream else connection.errorStream

                val result = JSONObject(stream.bufferedReader().use { it.readText() })
                val answer = if (connection.responseCode in 200..299) {
                    result.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                } else {
                    result.optJSONObject("error")
                        ?.optString("message") ?: "Permintaan gagal"
                }

                connection.disconnect()

                runOnUiThread {
                    addMessage("DANZZ AI", answer)
                    status.text = "ONLINE • SIAP MENJAWAB"
                }
            } catch (e: Exception) {
                runOnUiThread {
                    addMessage("ERROR", e.message ?: "Koneksi gagal")
                    status.text = "KONEKSI GAGAL"
                }
            }
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
