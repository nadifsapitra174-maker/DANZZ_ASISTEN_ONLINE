package com.danzz.assistant

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.Gravity
import android.view.ViewGroup
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.widget.*
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var chat: LinearLayout
    private lateinit var input: EditText
    private lateinit var key: EditText
    private lateinit var status: TextView
    private lateinit var photoStatus: TextView

    private var selectedImage: String? = null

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
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(100, 190, 255))
        }
        root.addView(title)

        status = TextView(this).apply {
            text = "ASISTEN ONLINE • GROQ AI"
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
                Toast.makeText(
                    this@MainActivity,
                    "API Key tersimpan",
                    Toast.LENGTH_SHORT
                ).show()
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

        addMessage("DANZZ", "Halo! Aku DANZZ AI. Sekarang aku bisa menerima foto juga!")

        photoStatus = TextView(this).apply {
            text = "Belum ada foto dipilih"
            setTextColor(Color.LTGRAY)
        }
        root.addView(photoStatus)

        val choosePhoto = Button(this).apply {
            text = "📷 PILIH FOTO DARI GALERI"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "image/*"
                }
                startActivityForResult(intent, 100)
            }
        }
        root.addView(choosePhoto)

        input = EditText(this).apply {
            hint = "Tulis pertanyaan..."
            setSingleLine()
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setBackgroundColor(Color.rgb(35, 40, 55))
        }
        root.addView(input, LinearLayout.LayoutParams(-1, 55))

        val send = Button(this).apply {
            text = "KIRIM KE DANZZ AI ➤"
            setOnClickListener { sendMessage() }
        }
        root.addView(send)

        setContentView(root)
    }

    @Deprecated("Legacy picker callback")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 100 && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return

            try {
                val stream = contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(stream)
                stream?.close()

                if (bitmap == null) {
                    Toast.makeText(this, "Foto gagal dibaca", Toast.LENGTH_SHORT).show()
                    return
                }

                val maxSize = 1024
                val scale = minOf(
                    1f,
                    maxSize.toFloat() / maxOf(bitmap.width, bitmap.height)
                )

                val resized = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )

                val output = ByteArrayOutputStream()
                resized.compress(Bitmap.CompressFormat.JPEG, 80, output)

                selectedImage = "data:image/jpeg;base64," +
                    Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)

                photoStatus.text = "✓ Foto berhasil dipilih"

                if (resized !== bitmap) resized.recycle()
                bitmap.recycle()

            } catch (e: Exception) {
                Toast.makeText(this, "Gagal memilih foto", Toast.LENGTH_SHORT).show()
            }
        }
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
            -1,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(0, 8, 0, 8)
        chat.addView(tv, params)
    }

    private fun sendMessage() {
        val question = input.text.toString().trim()
        val apiKey = key.text.toString().trim()
        val image = selectedImage

        if (question.isEmpty()) {
            Toast.makeText(this, "Tulis pertanyaan dahulu", Toast.LENGTH_SHORT).show()
            return
        }

        if (apiKey.isEmpty()) {
            Toast.makeText(this, "Masukkan API Key Groq", Toast.LENGTH_SHORT).show()
            return
        }

        input.setText("")
        selectedImage = null
        photoStatus.text = "Belum ada foto dipilih"

        addMessage("KAMU", question)
        if (image != null) addMessage("FOTO", "Foto dilampirkan")

        status.text = "DANZZ sedang berpikir..."

        executor.execute {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(
                    "https://api.groq.com/openai/v1/chat/completions"
                ).openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 60000
                connection.setRequestProperty("Authorization", "Bearer $apiKey")
                connection.setRequestProperty("Content-Type", "application/json")
                connection.doOutput = true

                val messages = JSONArray()

                messages.put(
                    JSONObject()
                        .put("role", "system")
                        .put(
                            "content",
                            "Kamu DANZZ AI. Jawab dengan jelas, ramah, " +
                            "dan gunakan bahasa Indonesia."
                        )
                )

                val userContent: Any

                if (image != null) {
                    val content = JSONArray()

                    content.put(
                        JSONObject()
                            .put("type", "text")
                            .put("text", question)
                    )

                    content.put(
                        JSONObject()
                            .put("type", "image_url")
                            .put(
                                "image_url",
                                JSONObject().put("url", image)
                            )
                    )

                    userContent = content
                } else {
                    userContent = question
                }

                messages.put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", userContent)
                )

                val model = if (image != null) {
                    "qwen/qwen3.8-27b"
                } else {
                    "llama-3.3-70b-versatile"
                }

                val body = JSONObject()
                    .put("model", model)
                    .put("messages", messages)
                    .put("temperature", 0.7)
                    .put("max_completion_tokens", 1024)

                connection.outputStream.use {
                    it.write(body.toString().toByteArray(Charsets.UTF_8))
                }

                val responseCode = connection.responseCode

                val stream = if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

                val response = stream.bufferedReader().use {
                    it.readText()
                }

                val result = JSONObject(response)

                val answer = if (responseCode in 200..299) {
                    result.getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                } else {
                    result.optJSONObject("error")
                        ?.optString("message")
                        ?: "Permintaan gagal: HTTP $responseCode"
                }

                runOnUiThread {
                    addMessage("DANZZ AI", answer)
                    status.text = "ONLINE • SIAP MENJAWAB"
                }

            } catch (e: Exception) {
                runOnUiThread {
                    addMessage("ERROR", e.message ?: "Koneksi gagal")
                    status.text = "KONEKSI GAGAL"
                }
            } finally {
                connection?.disconnect()
            }
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }
}
