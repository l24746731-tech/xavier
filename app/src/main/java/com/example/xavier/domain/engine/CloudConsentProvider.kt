package com.example.xavier.domain.engine

/**
 * Dedicated interface for managing user consent to transmit prompt and context data
 * to external cloud LLM providers (e.g. Gemini, OpenAI, Anthropic).
 *
 * Privacy Invariant: Default must always evaluate to false unless explicitly granted.
 */
fun interface CloudConsentProvider {
    /**
     * Returns true ONLY if the user has explicitly authorized transmission of conversation
     * and sensory data to external cloud AI providers.
     */
    fun isCloudDataConsentGranted(): Boolean
}

/**
 * Dedicated interface for managing user consent to persist and retrieve long-term
 * user facts, preferences, and episodic memory.
 */
fun interface MemoryConsentProvider {
    /**
     * Returns true if the user has authorized persistent memory storage and recall.
     */
    fun isMemoryStorageConsentGranted(): Boolean
}
