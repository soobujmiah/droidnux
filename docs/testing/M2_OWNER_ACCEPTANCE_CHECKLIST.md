# M2 Owner Physical-Device Acceptance Checklist

**Target Device:** Xiaomi `25053RT47C` (Redmi Turbo 4 Pro, Snapdragon 8s Gen 4, `arm64-v8a`, Android 16 / API 36)
**Artifact:** `droidnux-m2-debug.apk` (`io.droidnux.app.debug`, `0.2.0-m2`, `versionCode = 2`) — install **only** the exact artifact matching the SHA-256 published in the final acceptance report.

> **Safety reminder:** Do **not** install or grant permissions beyond `POST_NOTIFICATIONS` (optional). No root, Termux, PRoot, Shizuku, storage scan, or internet access is required.

## 1. Install & Provenance Check
- [ ] Download `droidnux-m2-debug.apk` and verify SHA-256 matches `SHA256SUMS.txt` from the CI run.
- [ ] Confirm Android App Info shows **only** `Notifications` permission (no `INTERNET`, no `Storage`/`All files`).
- [ ] Launch DroidNux offline (Airplane Mode or Wi-Fi off). Verify subtitle shows `M2 Independent Execution & Terminal`.
- [ ] Open `Settings` (top-right gear icon) -> `About`. Verify `Version Name = 0.2.0-m2`, `Version Code = 2`, and `Source Commit` matches the CI run.

## 2. Native L0 Terminal & PTY (`TERM-01`..`04`, `CORE-02`)
- [ ] Tap **Terminal** tab (bottom bar) or **Open Terminal (L0 Shell)** on Home.
- [ ] Tap **Environments** (`i` icon): verify `Android Native Bionic Shell (L0)` = `AVAILABLE`, `zproot` = `PENDING_DEVICE_SPIKE` (`MIT`), `PRoot v5.5.0` = `REFERENCE_ONLY_LICENCE_GATED` (`GPL-2.0`), `Rootfs Store` = empty, `Native Page Size` reported accurately (`4096` or `16384`).
- [ ] Tap **Start Shell** (or `+`). Verify prompt renders in dark ANSI viewport.
- [ ] Run basic commands:
  - `pwd` -> ends with `/files/workspace/projects`
  - `id` -> shows non-root app UID (`u0_a...`)
  - `env` -> verify allow-listed clean environment (no `LD_PRELOAD` or secret leakage)
  - `echo "hello droidnux" > test.txt && cat test.txt && rm test.txt`
  - `printf '\033[32mGREEN\033[0m \033[1;34mBOLD_BLUE\033[0m\n'` -> verify ANSI colors & bold text
  - `stty size` -> verify dimensions update after rotating phone portrait <-> landscape
- [ ] Test interactive foreground interrupt: run `sleep 30`, tap **`^C`** chip in extra-keys bar -> confirm `sleep` aborts and shell remains responsive (`echo STILL_ALIVE`).
- [ ] Test multi-session tabs: tap `+` to open `Shell 2`, switch between `Shell 1` and `Shell 2`, confirm independent state, close `Shell 2` with `×`.
- [ ] Test extra keys & history: `Tab`, `Esc`, `Copy`, `Paste`, `Clear`, and up/down arrow keys (with external keyboard if available).
- [ ] Test explicit exit status: run `exit 42` -> verify red/error banner displays **`Exited with code 42`** and **New Session** button starts cleanly.
- [ ] Test `Stop All` confirmation dialog with 2 running shells -> verify both terminate cleanly.

## 3. Capabilities, Workspace & Diagnostics (`LNX-01`..`02`, M1 Polish)
- [ ] Open **Workspace** -> run Integrity Check (from Home) with **1 file** present -> confirm message says **`1 file`** (not `"1 files"`).
- [ ] Open **Capabilities** -> **Workstation**: verify `Native Terminal & PTY (L0 Bionic)` = `AVAILABLE` (`E1`), `Linux Userspace Rootfs Engine (L1)` = `NOT_CONFIGURED` (`E0`), and all M3–M8 items remain `NOT_IMPLEMENTED`.
- [ ] Open **Diagnostics**: verify `PTY Page Size` and `Sessions / Rootfs` fields appear.
- [ ] Tap **Preview & Export** -> verify **Schema v2** preview -> tap **Save** (`droidnux-*.zip`).
- [ ] Test **new uploader-friendly plain-text controls**: tap **Copy Summary**, **Save Summary (.txt)**, **Save Logs (.txt)**, and **Save Checksums (.txt)** — share the `.txt` summary/logs (or `.zip`) back for verification!

## 4. Accessibility & Localization
- [ ] Switch language to **বাংলা** in `Settings` -> verify `টার্মিনাল` tab, extra-keys screen, and Diagnostics `.txt` buttons render cleanly without clipping.
- [ ] Switch Light / Dark theme and test large font size + TalkBack label announcements on `Terminal` viewport and bottom tabs.

## 5. Reporting Back
Record and share:
1. Pass/fail notes for sections 1–4 above (especially `sleep 30` + `^C`, `stty size` on rotation, `exit 42`, and `Native Page Size`).
2. `droidnux-summary.txt` + `droidnux-logs.txt` (or full `.zip` if convenient).
3. Any crash/ANR message or unexpected visual clipping screenshot.

## 6. Recorded Owner Acceptance (`2026-12-24`)

- **Verdict:** **M2 ACCEPTED & CLOSED** by owner (`"বাকি সব মোটামুটি কাজ করতেছে মনে হয় তো সেই হিসেবে তুমি এম টু ক্লোজ করতে পারো"`).
- **Build tested:** `io.droidnux.app.debug` `0.2.0-m2-debug` (code `2`, commit `7deef2c75b89f78b6a73a47b26c1dacb217f7f0f`, `Android M2 CI` run [`51527469971`](https://github.com/soobujmiah/droidnux/actions/runs/51527469971)).
- **Device:** Xiaomi `25053RT47C`, Android 16 (API 36), `arm64-v8a`, `3,725 / 11,233 MB` RAM free, `61,494 MB` free storage, `thermal_status: NONE`.
- **Uploaded evidence (local SHA-256 computed `2026-12-24`):**
  - `summary.txt`: `e01324ed62f68758560b0098f1adbf864b29341074afa2edfc219f8f93e64497`
  - `manifest-2.json`: `00f7a81f33495a9ed6fda2b8150bea73c81d5f570e5f521d4c3fc57182028121`
  - `capabilities-2.json`: `f75e86069b82f58a7dcd773a93ae6ee3004943d5b310569cf5e315d1e732b370`
- **Directly observed in diagnostic export (`2026-12-24T06:54:56.367Z`):**
  - `workstation.terminal_pty` = `AVAILABLE` (`E1`), `libdroidnux_pty.so` (`page_size_bytes: 4096`), 3 real PTY sessions spawned (`pid=22664`, `23060`, `23161`), 1 closed (`active_sessions: 2`), `errors: []`, `seccomp_failures: 0`.
  - `"Verified 6 dirs, 1 file (healthy)"` (`~11 ms`) and `"Verified 6 dirs, 2 files (healthy)"` (`~8 ms`).
  - Honest domain separation: `workstation.linux_userspace` = `NOT_CONFIGURED`, M3–M8 = `NOT_IMPLEMENTED`.
- **Logged follow-up defects (open; carried forward honestly):**
  - **`TERM-01` (`IN_PROGRESS`):** Owner reported typed text did not appear live inside the terminal viewport until Enter submitted it as a command (separate `OutlinedTextField` buffers until Enter). Fix via live keystroke echo / PTY streaming and/or `imePadding()` in the next increment.
  - Four stale `"in M1"` capability wording strings remain in `AndroidCapabilityProbes.kt`.
  - Items without separate attached logs (`sleep 30` + `^C`, `stty size` rotation, `exit 42`, `Stop All`, Bangla/TalkBack/theme checks) accepted on owner verbal summary; `last_exit_code` was `null` at export time.
