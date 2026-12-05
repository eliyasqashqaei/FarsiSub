package com.example.translation

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.awaitTask
import com.example.model.TranslationMode
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

private const val TAG = "PersianTranslator"

// کلید API Gemini خودتان را از https://aistudio.google.com بگیرید و در اینجا بگذارید.
// بدون این کلید، حالت ترجمه آنلاین (Gemini) فعال نمی‌شود.
private var GEMINI_API_KEY = ""

fun setGeminiApiKey(key: String) {
    GEMINI_API_KEY = key.trim()
}

// آدرس مستقیم Gemini (بدون نیاز به Firebase App Check)
private const val GEMINI_API_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash-latest:generateContent?key="

data class TranslationResult(
    val persianText: String,
    val usedEngineLabel: String,
    val isOffline: Boolean,
    val networkWarning: String? = null
)

class SmartPersianTranslator(private val context: Context) {

    private val cache = object : LinkedHashMap<String, String>(200, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean {
            return size > 200
        }
    }

    private var mlKitTranslator: Translator? = null
    private var mlKitPrepared = false

    private fun getOrCreateMlKit(): Translator {
        return mlKitTranslator ?: Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.PERSIAN)
                .build()
        ).also { mlKitTranslator = it }
    }

    suspend fun prepareOfflineModelIfNeeded(): Boolean {
        return try {
            val translator = getOrCreateMlKit()
            val conditions = DownloadConditions.Builder().build()
            translator.downloadModelIfNeeded(conditions).awaitTask()
            mlKitPrepared = true
            true
        } catch (e: Exception) {
            Log.w(TAG, "Offline ML Kit model prepare failed", e)
            mlKitPrepared = false
            false
        }
    }

    suspend fun translate(englishText: String, mode: TranslationMode): TranslationResult {
        val normalized = englishText.trim()
        if (normalized.isEmpty()) {
            return TranslationResult("", "آماده", isOffline = true)
        }

        synchronized(cache) {
            cache[normalized]?.let { cached ->
                return TranslationResult(cached, "کش سریع", isOffline = true)
            }
        }

        return when (mode) {
            TranslationMode.OFFLINE_MLKIT -> translateOffline(normalized)
            TranslationMode.ONLINE_GEMINI -> translateOnline(normalized)
            TranslationMode.AUTO_SMART -> {
                if (isNetworkAvailable()) {
                    try {
                        translateOnline(normalized)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Online Gemini failed in AUTO_SMART, falling back to offline ML Kit", e)
                        val offline = translateOffline(normalized)
                        offline.copy(
                            networkWarning = "اتصال آنلاین ناموفق بود؛ ترجمه با مدل آفلاین انجام شد"
                        )
                    }
                } else {
                    val offline = translateOffline(normalized)
                    offline.copy(networkWarning = "اینترنت قطع است؛ ترجمه با مدل آفلاین انجام شد")
                }
            }
        }
    }

    private suspend fun translateOffline(english: String): TranslationResult {
        val translator = getOrCreateMlKit()
        if (!mlKitPrepared) {
            val ready = prepareOfflineModelIfNeeded()
            if (!ready) {
                throw IllegalStateException("مدل ترجمه آفلاین فارسی دانلود نشده است. از بخش مدیریت مدل‌ها دانلود کنید.")
            }
        }
        val translated = translator.translate(english).awaitTask().trim()
        if (translated.isNotEmpty()) {
            synchronized(cache) { cache[english] = translated }
        }
        return TranslationResult(
            persianText = translated,
            usedEngineLabel = "ML Kit آفلاین",
            isOffline = true
        )
    }

    private suspend fun translateOnline(english: String): TranslationResult {
        if (GEMINI_API_KEY.isBlank()) {
            throw IllegalStateException("کلید API Gemini تنظیم نشده است. کد را باز کنید و در GEMINI_API_KEY کلید خودتان از https://aistudio.google.com بگذارید.")
        }
        if (!isNetworkAvailable()) {
            throw IllegalStateException("اتصال اینترنت برقرار نیست")
        }
        val response = withTimeout(15_000L) {
            val url = URL(GEMINI_API_URL + GEMINI_API_KEY)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.doOutput = true
            connection.connectTimeout = 10_000
            connection.readTimeout = 12_000

            val escaped = english.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
            val prompt = "Translate the following live English subtitle into natural, fluent, concise Persian. Output ONLY the Persian translation without quotes, explanations, or English words unless a proper noun.\n\n$escaped"
            val escapedPrompt = prompt.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
            val json = """{"contents":[{"parts":[{"text":"$escapedPrompt"}]}]""".trimIndent()

            val os: OutputStream = connection.outputStream
            os.write(json.toByteArray(StandardCharsets.UTF_8))
            os.flush()
            os.close()

            val responseCode = connection.responseCode
            val inputStream = if (responseCode == 200) connection.inputStream else connection.errorStream
            val resp = inputStream.bufferedReader().readText()
            inputStream.close()
            connection.disconnect()

            if (responseCode == 200) resp else throw IllegalStateException("خطا در API (کد $responseCode): $resp")
        }
        // استخراج ساده متن از پاسخ JSON Gemini
        val translated = extractGeminiText(response)
        if (translated.isEmpty()) {
            throw IllegalStateException("پاسخی از سرویس ترجمه دریافت نشد")
        }
        synchronized(cache) { cache[english] = translated }
        return TranslationResult(
            persianText = translated,
            usedEngineLabel = "Gemini آنلاین (مستقیم)",
            isOffline = false
        )
    }

    private fun extractGeminiText(json: String): String {
        val start = json.indexOf("\"text\":\"")
        if (start == -1) return ""
        val after = json.substring(start + 8)
        val end = after.indexOf("\"")
        return if (end == -1) after else after.substring(0, end)
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun close() {
        try {
            mlKitTranslator?.close()
        } catch (_: Exception) {
        } finally {
            mlKitTranslator = null
            mlKitPrepared = false
        }
    }
}
