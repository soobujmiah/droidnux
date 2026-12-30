package io.droidnux.core.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The E14 self-test reported `pass=13 fail=0` while the tab strip, key bar, zoom and GPU chat path had
 * never been executed. This test keeps the checklist and the automated suite tied together.
 */
class SelfTestCoverageTest {

    @Test
    fun everyChecklistItemHasASelfTestStep() {
        val ids = QualificationChecklistCatalog.definitions.map { it.id }
        assertTrue("checklist must stay populated", ids.size >= 20)
        assertEquals(emptyList<String>(), SelfTestCoverage.uncoveredIds(ids))
    }

    @Test
    fun coverageMapReferencesOnlyDeclaredSteps() {
        val referenced = SelfTestCoverage.checklistToSteps.values.flatten().toSet()
        val declared = SelfTestCoverage.selfTestStepIds.toSet()
        assertEquals(emptySet<String>(), referenced - declared)
        assertEquals(emptyList<String>(), SelfTestCoverage.declaredStepsNotRun(declared))
    }

    @Test
    fun newFeaturesAreCovered() {
        // The features added in this round must have a step behind them, not just a checkbox.
        listOf("TERM-03", "TERM-04", "TERM-05", "TERM-06", "AI-06").forEach { id ->
            assertTrue("$id must be mapped", !SelfTestCoverage.checklistToSteps[id].isNullOrEmpty())
        }
        assertTrue("terminal_keys_order" in SelfTestCoverage.selfTestStepIds)
        assertTrue("terminal_zoom" in SelfTestCoverage.selfTestStepIds)
        assertTrue("terminal_tabs_lock" in SelfTestCoverage.selfTestStepIds)
        assertTrue("gpu_backend_status" in SelfTestCoverage.selfTestStepIds)
        assertTrue("chat_answer_guard" in SelfTestCoverage.selfTestStepIds)
        assertTrue("log_redaction" in SelfTestCoverage.selfTestStepIds)
        assertTrue("credential_envelope" in SelfTestCoverage.selfTestStepIds)
        assertTrue("diagnostic_export_canary" in SelfTestCoverage.selfTestStepIds)
        assertTrue("workmanager_enqueue" in SelfTestCoverage.selfTestStepIds)
        assertTrue("model_pin_verify" in SelfTestCoverage.selfTestStepIds)
        assertTrue("backup_exclusion" in SelfTestCoverage.selfTestStepIds)
        assertTrue("capability_registry" in SelfTestCoverage.selfTestStepIds)
        assertTrue("audit_trail" in SelfTestCoverage.selfTestStepIds)
        assertTrue("logstore_bounds" in SelfTestCoverage.selfTestStepIds)
        assertTrue("settings_persist" in SelfTestCoverage.selfTestStepIds)
        assertTrue("locale_theme" in SelfTestCoverage.selfTestStepIds)
        assertTrue("remote_keyring" in SelfTestCoverage.selfTestStepIds)
        assertTrue("network_gate" in SelfTestCoverage.selfTestStepIds)
        assertTrue("remote_codecs" in SelfTestCoverage.selfTestStepIds)
        assertTrue("prompt_policy" in SelfTestCoverage.selfTestStepIds)
        assertTrue("rootfs_provenance" in SelfTestCoverage.selfTestStepIds)
        assertTrue("diagnostics_persist" in SelfTestCoverage.selfTestStepIds)
        assertTrue("model_store_catalog" in SelfTestCoverage.selfTestStepIds)
        assertTrue("llm_eval_battery" in SelfTestCoverage.selfTestStepIds)
        assertTrue("extended_bench_quick" in SelfTestCoverage.selfTestStepIds)
        assertEquals(39, SelfTestCoverage.selfTestStepIds.size)
        assertTrue("checklist_coverage" in SelfTestCoverage.selfTestStepIds)
    }

    @Test
    fun missingDefinitionIsReportedAsUncovered() {
        assertEquals(listOf("NOPE-01"), SelfTestCoverage.uncoveredIds(listOf("TERM-03", "NOPE-01")))
    }

    @Test
    fun duplicatedStepIdsAreRejected() {
        assertEquals(
            SelfTestCoverage.selfTestStepIds.size,
            SelfTestCoverage.selfTestStepIds.distinct().size,
        )
    }
}
