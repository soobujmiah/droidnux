package io.droidnux.app.platform.ai

/**
 * Default sampling values mirrored from [io.droidnux.core.model.AppSettings] so the native bridge can
 * be called without the settings object (tests, benchmarks, probes).
 */
object LlamaSampling {
    const val DEFAULT_TOP_K = 40
    const val DEFAULT_TOP_P = 0.90f
    const val DEFAULT_REPEAT_PENALTY = 1.15f
}
