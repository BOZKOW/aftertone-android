package io.github.bozkow.vibevisualizer.lyrics

/** Proposed source-aware policy for review, NOT an assertion of provider permission and NOT enforced yet.
 * Applying it requires a separately reviewed behavior change with an explanation to users. */
object ExternalLyricsProcessing {
    enum class Recipient { GOOGLE_TRANSLATION, GOOGLE_ROMANIZATION, DEEPL, LIBRETRANSLATE, OPENAI_COMPATIBLE, GEMINI }
    enum class Review { EXISTING_BEHAVIOR, NEEDS_SPICY_CLARIFICATION }
    fun proposedReview(result: LyricsResult, recipient: Recipient): Review =
        if (result.spicyDerived()) Review.NEEDS_SPICY_CLARIFICATION else Review.EXISTING_BEHAVIOR
}
