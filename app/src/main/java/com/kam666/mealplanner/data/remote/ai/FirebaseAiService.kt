package com.kam666.mealplanner.data.remote.ai

import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.content
import kotlinx.coroutines.delay

/**
 * Gemini via Firebase AI Logic (Gemini Developer API backend).
 *
 * No API key ships in the APK: requests go through Firebase and are protected
 * by App Check (see AppCheckInstaller). Uses a model that does not require
 * billing, so the app runs on the free Spark plan.
 */
class FirebaseAiService : AiApiService {

    private val ai by lazy { Firebase.ai(backend = GenerativeBackend.googleAI()) }

    private fun model(name: String, systemPrompt: String) = ai.generativeModel(
        modelName = name,
        systemInstruction = content { text(systemPrompt) }
    )

    /**
     * Free-tier models are sometimes overloaded ("model is experiencing high
     * demand") or briefly rate limited. Retry each model with a short backoff,
     * then fall back to the next one before giving up.
     */
    private suspend fun generate(systemPrompt: String, prompt: Content): String {
        var lastError: Exception? = null
        for (name in MODELS) {
            repeat(ATTEMPTS_PER_MODEL) { attempt ->
                try {
                    return model(name, systemPrompt).generateContent(prompt).text.orEmpty()
                } catch (e: ServerException) {
                    lastError = e
                } catch (e: QuotaExceededException) {
                    lastError = e
                }
                delay(BACKOFF_MS * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("AI request failed")
    }

    override suspend fun complete(systemPrompt: String, userMessage: String): String =
        generate(systemPrompt, content { text(userMessage) })

    override suspend fun completeWithImage(
        systemPrompt: String,
        imageBase64: String,
        mimeType: String,
        userMessage: String
    ): String {
        val bytes = Base64.decode(imageBase64, Base64.DEFAULT)
        val prompt = content {
            inlineData(bytes, mimeType)
            text(userMessage.ifBlank { "Analiza la imagen siguiendo las instrucciones." })
        }
        return generate(systemPrompt, prompt)
    }

    private companion object {
        // Stable models available without billing on the Gemini Developer API, in order of preference.
        // https://firebase.google.com/docs/ai-logic/models
        val MODELS = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite")
        const val ATTEMPTS_PER_MODEL = 2
        const val BACKOFF_MS = 1_500L
    }
}
