# Physical-Device Diagnostic Evidence Archive

Canonical raw archive of owner-submitted, redacted diagnostic exports from physical Android devices. Zero raw prompts, secrets, tokens, or PII are committed.

> **Looking for the single consolidated report across all releases?** Read **[`../DEVICE_EVIDENCE_AND_TEST_REPORTS.md`](../DEVICE_EVIDENCE_AND_TEST_REPORTS.md)**.

| Build | Commit / CI Run | Device | Status | Archived Bundle |
|---|---|---|---|---|
| `0.1.0-m1-debug` (code `1`) | PR #2 `d8a17d1` (tested `5a7bcd2`) / [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249) | Xiaomi `25053RT47C` (API 36) | Owner-accepted M1 | Summarized in [Consolidated Report](../DEVICE_EVIDENCE_AND_TEST_REPORTS.md) & [M1 checklist](../M1_OWNER_ACCEPTANCE_CHECKLIST.md) |
| `0.2.0-m2-debug` (code `2`) | PR #3 `e19cf6a` (tested `7deef2c`) / [`51527469971`](https://github.com/soobujmiah/droidnux/actions/runs/51527469971) | Xiaomi `25053RT47C` (API 36) | Owner-accepted M2 (L0) | Summarized in [Consolidated Report](../DEVICE_EVIDENCE_AND_TEST_REPORTS.md) & [M2 checklist](../M2_OWNER_ACCEPTANCE_CHECKLIST.md) |
| `0.3.0-m3-debug` (code `4`) | PR #5 `15fdfd2` / [`51550642406`](https://github.com/soobujmiah/droidnux/actions/runs/51550642406) | Xiaomi `25053RT47C` (API 36) | 6/8 M3 verified | SHA-256 digests in [Consolidated Report](../DEVICE_EVIDENCE_AND_TEST_REPORTS.md) & [M3 report](../M3_HARDWARE_QUALIFICATION_REPORT.md) |
| `0.4.1-m4-debug` (code `6`) | PR #8 `7444b28` / [`51640774732`](https://github.com/soobujmiah/droidnux/actions/runs/51640774732) | Xiaomi `25053RT47C` (API 36) | `15/15` checklist PASS (foundation) | Summarized in [Consolidated Report](../DEVICE_EVIDENCE_AND_TEST_REPORTS.md) & [M4 report](../M4_AI_PLATFORM_QUALIFICATION_REPORT.md) |
| **`0.4.2-m4-debug` (code `7`)** | PR #9 `dde7d8f` (tested `852398a`) / [`51648584630`](https://github.com/soobujmiah/droidnux/actions/runs/51648584630) | Xiaomi `25053RT47C` (API 36) | **`AI-04` CPU `VERIFIED` (`30.24–63.38 tok/s`)** | [**`0.4.2-m4-2026-12-24/`**](0.4.2-m4-2026-12-24/) |
| **`0.4.3-m4-debug` (code `8`)** | PR #10 `bff76e2` (tested `a7ca117`) / [`51662160979`](https://github.com/soobujmiah/droidnux/actions/runs/51662160979) | Xiaomi `25053RT47C` (API 36) | **`AI-05` `dim=896` neural embeddings + `SD 1.5` rejection + `512 MiB` quota finding** | [**`0.4.3-m4-2026-12-24/`**](0.4.3-m4-2026-12-24/) |
| **`0.5.0-m4-debug` (code `9`)** | PR #11 `9f9e6c0821be` / [`51676058302`](https://github.com/soobujmiah/droidnux/actions/runs/51676058302) | Xiaomi `25053RT47C` (API 36) | **`12 PASS / 1 WARN / 0 FAIL` (`st-d4809349`); `AUD-01/02/03/04/06` & `AI-09` verified** | [**`0.5.0-m4-2026-12-25/`**](0.5.0-m4-2026-12-25/) |
| **`0.5.1-m4-debug` (code `10`)** | PR #12 → `main` `833b09f` / [`51683132965`](https://github.com/soobujmiah/droidnux/actions/runs/51683132965) | Xiaomi `25053RT47C` (API 36) | **`13/13 PASS` Self-Test (`st-c1ca782f`), `Errors=0`; Bangla answer defect reported** | [**`0.5.1-m4-2026-12-26/`**](0.5.1-m4-2026-12-26/README.md) |
| **`0.5.2-m4-debug` (code `11`)** | PR #13 → `main` `55def55` / [`51729481900`](https://github.com/soobujmiah/droidnux/actions/runs/51729481900) | Xiaomi `25053RT47C` (API 36) | **`13/13 PASS` Self-Test (`st-9af48da8`, `2200 ms`); GPU `CORRECT_EXECUTION`, NPU `UNAVAILABLE`; M3 GPU routing observation recorded** | [**`0.5.2-m4-2026-12-26/`**](0.5.2-m4-2026-12-26/README.md) |

From `0.4.2-m4` onward, every owner-submitted diagnostic export is archived verbatim under `docs/testing/evidence/<version>-<date>/` alongside its original SHA-256 checksums.
