# DroidNux M1 Owner Physical-Device Acceptance Checklist

Use the **exact CI-generated `droidnux-m1-debug.apk`** and verify its SHA-256 digest before installing. Do **not** install `app-release-unsigned.apk` (it is unsigned for R8 build verification only).

### Reference M1 Build Candidate (code commit `a1c0b7e`)

- **CI workflow / run:** `Android M1 CI` — [`51450040015`](https://github.com/soobujmiah/droidnux/actions/runs/51450040015) (`job 158988911534`)
- **Artifact name:** `droidnux-m1-debug-apk` (contains `droidnux-m1-debug.apk`, `SHA256SUMS.txt`, `build-manifest.json`, `debug-badging.txt`, `merged-permissions.txt`)
- **Installable APK:** `droidnux-m1-debug.apk` (`io.droidnux.app.debug`, `0.1.0-m1-debug`, `versionCode 1`, `41,832,011` bytes)
- **SHA-256:** `0e7e8d55980ab5ff3a71dae8077cc12b6e16b046830d3835cfadb9365ed42e27`
- **Note:** If you download from the latest PR head run (triggered by subsequent docs commits), compare against the `SHA256SUMS.txt` and `build-manifest.json` bundled in *that* exact run.

## 1. Pre-install Verification

- [ ] Download `droidnux-m1-debug-apk` artifact from the GitHub Actions run listed in the PR/final report.
- [ ] Verify SHA-256 matches `SHA256SUMS.txt` and `build-manifest.json`.
  - Linux/macOS: `sha256sum droidnux-m1-debug.apk`
  - PowerShell: `Get-FileHash .\droidnux-m1-debug.apk -Algorithm SHA256`
- [ ] Confirm source commit SHA and CI run ID match the PR.

## 2. Installation & Startup (`APP-01`, `APP-02`, `APP-06`)

- [ ] Install `droidnux-m1-debug.apk` on the reference device (e.g. Redmi Turbo 4 Pro / Android 16) — or another Android 10–16 device.
- [ ] Launch DroidNux with Wi-Fi / Mobile Data **OFF** (confirm full offline startup).
- [ ] Confirm onboarding banner displays privacy/independence summary and dismisses persistently across app restart.
- [ ] Confirm Home shows actual build version, commit SHA, real storage free space, and honest `M1 — Awaiting Device Acceptance` banner.

## 3. Responsive UI, Accessibility & Localization (`APP-03`, `APP-04`)

- [ ] Rotate device to landscape / split-screen and verify layout remains usable (NavigationRail appears at width >= 600dp).
- [ ] Test with TalkBack / large font size (130%–200%): verify labels remain readable without overlap or clipped controls.
- [ ] In Settings, switch Theme (`System` / `Light` / `Dark` and `Dynamic color` if Android 12+), kill app, reopen, confirm persistence.
- [ ] In Settings, switch Language to `বাংলা` (Bangla), review copy accuracy and truncation, switch back to `English` / `System`.

## 4. App-Owned Workspace & SAF (`CORE-01`)

- [ ] Open Workspace, create a note in `projects/`, tap to preview it, kill app, reopen, confirm note persists.
- [ ] Try creating a note with invalid path `../bad.txt` — confirm error banner and no crash.
- [ ] Tap `runtime/` chip — confirm it is marked reserved/read-only and `New Note` is disabled.
- [ ] Tap `Import via SAF`, select one small user-chosen file — confirm copy appears under `imports/` and grant appears under `User-Selected SAF Grants`.
- [ ] Tap `Revoke` on the SAF grant — confirm status updates to `REVOKED` and audit log records the revocation.
- [ ] Delete the test note via confirmation dialog; tap `Clear Cache`.

## 5. Lifecycle & Background Task (`WorkManager`)

- [ ] Tap `Run Integrity Check` on Home or Workspace.
- [ ] Background or rotate the app while task runs (or immediately after) and verify status updates to `SUCCEEDED (100%)` and integrity report appears under Workspace.
- [ ] Confirm no persistent notification lock or unexpected foreground service appears.

## 6. Permissions & Capabilities (`APP-05`, `AND-01`, `AND-07`)

- [ ] Open Capabilities -> **Android Native**: confirm `Shizuku` shows `NOT_CONFIGURED` and `AccessibilityService` shows `UNAVAILABLE` (policy excluded).
- [ ] On Android 13+, tap `Authorize` on Optional Task Notifications, verify rationale dialog appears first, test **Deny** (confirm app continues normally and status reflects `PERMISSION_REQUIRED` / `DENIED`), then optionally grant and re-check.
- [ ] Switch to **Workstation** tab: confirm all M2–M7 items honestly report `NOT_IMPLEMENTED`.
- [ ] Verify Recent Capability Audit Log records permission/workspace/SAF events cleanly without secrets.

## 7. Diagnostics Export & Privacy Review (`OPS-01`)

- [ ] Open Diagnostics, tap `Preview & Export`, review included/excluded items and redaction rules.
- [ ] Tap `Save ZIP (SAF)` and save the diagnostic ZIP to a chosen folder, OR tap `Share ZIP`.
- [ ] Open the ZIP locally and verify:
  - `manifest.json` has `schema_version: 1`, matching `source_commit`, `run_id`, `android_api`, `primary_abi`, coarse `model`.
  - `checksums.sha256` matches every file inside the ZIP.
  - No passwords, tokens, serial numbers, ANDROID_ID, workspace file contents, or unrelated personal files appear.

## 8. Owner Report Template

Reply with:
- Exact APK filename & SHA-256 verified:
- Device model & Android API / OEM build:
- Pass / Fail / Blocked per section above:
- Attached diagnostic ZIP filename & SHA-256 (after your review):
- Defects, Bangla wording fixes, or UX notes:
- Final acceptance decision (`ACCEPT M1` / `CHANGES REQUESTED`):
