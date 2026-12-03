package com.kam666.mealplanner.data.remote.ai

import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content

/**
 * Gemini via Firebase AI Logic (Gemini Developer API backend).
 *
 * No API key ships in the APK: requests go through Firebase and are protected
 * by App Check (see AppCheckInstaller). Uses a model that does not require
 * billing, so the app runs on the free Spark plan.
 */
class FirebaseAiService : AiApiService {

    private val ai by lazy { Firebase.ai(backend = GenerativeBackend.googleAI()) }

    private fun model(systemPrompt: String) = ai.generativeModel(
        modelName = MODEL_NAME,
        systemInstruction = content { text(systemPrompt) }
    )

    override suspend fun complete(systemPrompt: String, userMessage: String): String {
        val response = model(systemPrompt).generateContent(userMessage)
        return response.text.orEmpty()
    }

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
        val response = model(systemPrompt).generateContent(prompt)
        return response.text.orEmpty()
    }

    private companion object {
        // Stable flash model that is available without billing on the Gemini Developer API.
        // https://firebase.google.com/docs/ai-logic/models
        const val MODEL_NAME = "gemini-3.8-flash"
    }
}
