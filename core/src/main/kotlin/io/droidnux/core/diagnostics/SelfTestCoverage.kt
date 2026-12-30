package io.droidnux.core.diagnostics

/**
 * Which self-test step stands behind each checklist item.
 *
 * The owner's complaint was concrete: the self-test reported `pass=13 fail=0` while the terminal tabs,
 * the key bar, the pinch zoom and the GPU chat path had never been executed by it - the checklist
 * looked "green" because nothing tested those features. This map is the machine-checkable link between
 * the export's checklist and the export's self-test, and [checklist_coverage] (a real self-test step)
 * fails when a checklist item has no step behind it.
 */
object SelfTestCoverage {

    /**
     * Every step id the automated suite must run. The runner asserts at the end that its own result
     * list contains all of these, so a step that is silently dropped fails the run instead of shrinking
     * `pass=` without anyone noticing.
     */
    val selfTestStepIds: List<String> = listOf(
        "workspace_rw",
        "workmanager_state",
        "pty_smoke",
        "terminal_keys_order",
        "terminal_zoom",
        "terminal_tabs_lock",
        "cpu_kernels",
        "gpu_vulkan",
        "broker_fallback",
        "hw_benchmarks",
        "npu_safe_refusal",
        "gpu_backend_status",
        "gguf_parser",
        "llm_gen_cancel",
        "chat_answer_guard",
        "embeddings_rerank",
        "log_redaction",
        "agent_policy_suite",
        "manifest_audit",
        // Machine-verified security invariants (2026-12-29 expansion). These steps guard
        // least-privilege/security behaviour that has no owner-manual checklist counterpart,
        // so they are deliberately not referenced from [checklistToSteps].
        "credential_envelope",
        "diagnostic_export_canary",
        "workmanager_enqueue",
        "model_pin_verify",
        "backup_exclusion",
        // Machine-verified platform/ai/core invariants + bounded quick BENCH suite
        // (2026-12-30 completeness expansion). Like the security steps above, most have
        // no owner-manual checklist counterpart and stay unmapped; HW-03/AI-01 also map here.
        "capability_registry",
        "audit_trail",
        "logstore_bounds",
        "settings_persist",
        "locale_theme",
        "remote_keyring",
        "network_gate",
        "remote_codecs",
        "prompt_policy",
        "rootfs_provenance",
        "diagnostics_persist",
        "model_store_catalog",
        "llm_eval_battery",
        "extended_bench_quick",
        "checklist_coverage",
    )

    /** Checklist id -> the step(s) that exercise the same behaviour. */
    val checklistToSteps: Map<String, List<String>> = mapOf(
        "TERM-01a" to listOf("pty_smoke", "terminal_keys_order"),
        "TERM-01b" to listOf("terminal_keys_order"),
        "TERM-01c" to listOf("pty_smoke"),
        "TERM-01d" to listOf("pty_smoke", "terminal_keys_order"),
        "TERM-01e" to listOf("terminal_keys_order"),
        "TERM-02" to listOf("terminal_tabs_lock"),
        "TERM-03" to listOf("terminal_tabs_lock", "terminal_keys_order"),
        "TERM-04" to listOf("terminal_zoom"),
        "TERM-05" to listOf("terminal_keys_order"),
        "TERM-06" to listOf("terminal_tabs_lock"),
        "GPU-01" to listOf("gpu_vulkan"),
        "GPU-02" to listOf("gpu_vulkan", "broker_fallback"),
        "GPU-02-DRILL" to listOf("broker_fallback"),
        "HW-02" to listOf("broker_fallback"),
        "HW-03" to listOf("hw_benchmarks", "extended_bench_quick"),
        "NPU-03" to listOf("npu_safe_refusal"),
        "SYS-01" to listOf("terminal_tabs_lock"),
        "AI-01" to listOf("gguf_parser", "model_store_catalog"),
        "AI-04" to listOf("llm_gen_cancel", "chat_answer_guard"),
        "AI-05" to listOf("embeddings_rerank"),
        "AI-06" to listOf("gpu_backend_status", "chat_answer_guard"),
        "AGT-05" to listOf("agent_policy_suite"),
    )

    /** Checklist ids that no step covers, optionally limited to the definitions present in this build. */
    fun uncoveredIds(definitionIds: Collection<String>): List<String> =
        definitionIds.filter { checklistToSteps[it].isNullOrEmpty() }.sorted()

    /** Step ids referenced by the map that the runner does not actually run (typo detector). */
    fun stepsMissingFromRunner(ranStepIds: Collection<String>): List<String> {
        val ran = ranStepIds.toSet()
        val referenced = checklistToSteps.values.flatten().toSet()
        return referenced.filterNot { it in ran }.sorted()
    }

    /** Steps declared in [selfTestStepIds] that the last run did not produce. */
    fun declaredStepsNotRun(ranStepIds: Collection<String>): List<String> {
        val ran = ranStepIds.toSet()
        return selfTestStepIds.filterNot { it in ran }
    }
}
