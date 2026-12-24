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
