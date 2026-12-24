# Physical-Device Diagnostic Evidence Archive

Canonical archive of owner-submitted, redacted diagnostic exports from physical Android devices. Zero raw prompts, secrets, tokens, or PII are committed.

| Build | Commit / CI Run | Device | Status | Archived Bundle |
|---|---|---|---|---|
| `0.1.0-m1-debug` (code `1`) | `5a7bcd2` / [`51451434249`](https://github.com/soobujmiah/droidnux/actions/runs/51451434249) | Xiaomi `25053RT47C` (API 36) | Owner-accepted M1 | Recorded in [M1 checklist](../M1_OWNER_ACCEPTANCE_CHECKLIST.md) & `CURRENT_STATE.md` (earlier screenshots/uploads; not archived as raw JSON in repo) |
| `0.2.0-m2-debug` (code `2`) | `7deef2c` / [`51527469971`](https://github.com/soobujmiah/droidnux/actions/runs/51527469971) | Xiaomi `25053RT47C` (API 36) | Owner-accepted M2 (L0) | Recorded in [M2 checklist](../M2_OWNER_ACCEPTANCE_CHECKLIST.md) |
| `0.3.0-m3-debug` (code `4`) | `15fdfd2` / [`51550642406`](https://github.com/soobujmiah/droidnux/actions/runs/51550642406) | Xiaomi `25053RT47C` (API 36) | 6/8 M3 verified | SHA-256 checksums recorded in [M3 report](../M3_HARDWARE_QUALIFICATION_REPORT.md) |
| `0.4.1-m4-debug` (code `6`) | `7444b28` / [`51640774732`](https://github.com/soobujmiah/droidnux/actions/runs/51640774732) | Xiaomi `25053RT47C` (API 36) | `15/15` checklist PASS (foundation) | SHA-256 checksums recorded in [M4 report](../M4_AI_PLATFORM_QUALIFICATION_REPORT.md) |
| **`0.4.2-m4-debug` (code `7`)** | **`852398a` / [`51648584630`](https://github.com/soobujmiah/droidnux/actions/runs/51648584630)** | **Xiaomi `25053RT47C` (API 36)** | **`AI-04` CPU `VERIFIED` (`30.24–63.38 tok/s`)** | [**`0.4.2-m4-2026-12-24/`**](0.4.2-m4-2026-12-24/) |
| **`0.4.3-m4-debug` (code `8`)** | **`a7ca117` / [`51662160979`](https://github.com/soobujmiah/droidnux/actions/runs/51662160979)** | **Xiaomi `25053RT47C` (API 36)** | **`AI-05` `dim=896` neural embeddings + `SD 1.5` rejection + `512 MiB` quota finding** | [**`0.4.3-m4-2026-12-24/`**](0.4.3-m4-2026-12-24/) |

From `0.4.2-m4` onward, every owner-submitted diagnostic export is archived verbatim under `docs/testing/evidence/<version>-<date>/` alongside its original SHA-256 checksums.
