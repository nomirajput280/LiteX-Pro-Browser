package com.litex.pro.ai

data class AIRequest(
    val prompt: String,
    val pageText: String? = null,
    val selection: String? = null
)

data class AIResponse(val text: String)

interface AIProvider {
    val id: String
    suspend fun complete(request: AIRequest): Result<AIResponse>
}
