package com.litex.pro.ai

/**
 * Strong Local AI Engine (No API key required)
 * Uses smart heuristics for summarization, key points, Q&A etc.
 */
object LocalAI {

    fun summarize(title: String, content: String): String {
        val clean = cleanText(content)
        if (clean.length < 80) {
            return "Page \"$title\" has very little readable text. Try opening a different page."
        }

        val sentences = splitSentences(clean)
        if (sentences.isEmpty()) return "Could not generate summary."

        // Score sentences by importance
        val scored = sentences.map { sentence ->
            var score = 0.0
            val words = sentence.lowercase().split(Regex("\\s+"))

            // Prefer medium length sentences
            if (sentence.length in 60..220) score += 2.0
            // Prefer sentences with important keywords
            val important = listOf("important", "key", "main", "because", "however", "therefore",
                "result", "shows", "according", "research", "study", "found", "said", "report",
                "new", "first", "best", "major", "significant", "update", "announced")
            important.forEach { if (sentence.lowercase().contains(it)) score += 1.2 }

            // Slight boost for sentences near the beginning
            score += (1.0 / (sentences.indexOf(sentence) + 1)) * 1.5

            sentence to score
        }.sortedByDescending { it.second }

        val top = scored.take(4).map { it.first }
        val summary = top.joinToString(" ")

        return buildString {
            append("📄 Summary of \"$title\"\n\n")
            append(summary.take(700))
            if (summary.length > 700) append("...")
            append("\n\n⏱ Reading time: ~${estimateReadingTime(clean)} min")
        }
    }

    fun keyPoints(title: String, content: String): String {
        val clean = cleanText(content)
        val sentences = splitSentences(clean)
            .filter { it.length in 40..180 }
            .take(8)

        if (sentences.isEmpty()) {
            return "Not enough content to extract key points from \"$title\"."
        }

        val points = sentences.take(5)
        return buildString {
            append("🔑 Key Points from \"$title\":\n\n")
            points.forEachIndexed { index, point ->
                append("${index + 1}. ${point.trim()}\n\n")
            }
        }
    }

    fun explainSimply(title: String, content: String): String {
        val clean = cleanText(content)
        val firstPart = clean.take(350).trim()

        return buildString {
            append("🧠 Simple Explanation\n\n")
            append("This page is about: $title\n\n")
            append("In simple words:\n")
            append(firstPart)
            if (clean.length > 350) append("...")
        }
    }

    fun answer(question: String, title: String, content: String): String {
        val q = question.lowercase().trim()
        val clean = cleanText(content)

        return when {
            q.contains("summary") || q.contains("summarize") || q.contains("sum up") ->
                summarize(title, content)

            q.contains("key point") || q.contains("main point") || q.contains("important") ->
                keyPoints(title, content)

            q.contains("explain") || q.contains("simple") || q.contains("what is this") || q.contains("about") ->
                explainSimply(title, content)

            q.contains("how long") || q.contains("reading time") || q.contains("read") ->
                "⏱ Estimated reading time for this page is about ${estimateReadingTime(clean)} minutes."

            q.contains("translate") || q.contains("urdu") || q.contains("hindi") ->
                "Local AI currently works best in English. For translation, please add a free Gemini or Groq API key in Settings."

            q.contains("who") || q.contains("what") || q.contains("when") || q.contains("where") || q.contains("why") || q.contains("how") -> {
                // Try to find relevant sentences
                val keywords = q.split(Regex("\\s+")).filter { it.length > 3 }
                val relevant = splitSentences(clean)
                    .filter { sentence ->
                        keywords.any { keyword -> sentence.lowercase().contains(keyword) }
                    }
                    .take(3)

                if (relevant.isNotEmpty()) {
                    "Based on the page content:\n\n" + relevant.joinToString("\n\n")
                } else {
                    "I couldn't find a direct answer in the page content for: \"$question\"\n\nPage is about: $title"
                }
            }

            else -> {
                // General helpful response
                val snippet = clean.take(400)
                "Here's what I found related to your question on \"$title\":\n\n$snippet..."
            }
        }
    }

    fun detectContentType(title: String, content: String): String {
        val text = (title + " " + content).lowercase()
        return when {
            text.contains("price") || text.contains("buy") || text.contains("cart") || text.contains("₹") || text.contains("$") -> "Shopping / Product page"
            text.contains("published") || text.contains("reporter") || text.contains("breaking") -> "News Article"
            text.contains("tutorial") || text.contains("how to") || text.contains("step") -> "Tutorial / Guide"
            text.contains("recipe") || text.contains("ingredients") -> "Recipe"
            text.contains("review") || text.contains("rating") -> "Review"
            else -> "General Article / Webpage"
        }
    }

    // ---------- Helpers ----------

    private fun cleanText(text: String): String {
        return text
            .replace(Regex("\\\\n"), " ")
            .replace(Regex("\\\\t"), " ")
            .replace(Regex("\\s+"), " ")
            .replace(Regex("[^\\x20-\\x7E\\u00A0-\\u024F\\u0400-\\u04FF]"), " ") // keep basic + latin + cyrillic
            .trim()
    }

    private fun splitSentences(text: String): List<String> {
        return text.split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.length > 25 }
    }

    private fun estimateReadingTime(text: String): Int {
        val words = text.split(Regex("\\s+")).size
        return (words / 200).coerceAtLeast(1) // average 200 wpm
    }
}
