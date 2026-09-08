package com.litex.pro.ai

class AIService(private val provider: AIProvider) {
    suspend fun ask(question: String, pageText: String? = null): Result<String> =
        provider.complete(AIRequest(question, pageText)).map { it.text }

    suspend fun summarize(pageText: String): Result<String> =
        provider.complete(AIRequest(
            "Summarize this page in concise bullet points.",
            pageText = pageText
        )).map { it.text }
}
