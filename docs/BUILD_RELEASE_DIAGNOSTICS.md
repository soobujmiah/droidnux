# Build, Release and Diagnostic Export Contract

- Project: DroidNux
- Delivery model: cloud/GitHub Actions-based builds with owner-run APK acceptance.
- Status: normative workflow specification; CI workflow and app implementation are not yet claimed to exist.

## 1. Milestone delivery

Each milestone is delivered independently. The implementation scope, feature IDs, acceptance criteria and known limitations must be documented before its candidate build.

The canonical artifact is produced by GitHub Actions/CI from a recorded source commit. A release candidate must identify:
- repository and source commit SHA;
- workflow name, run ID and run URL;
- build variant and Android application ID;
- versionName and versionCode;
- artifact filename, byte size and SHA-256;
- build timestamp and toolchain versions.

Do not label a candidate as milestone-complete merely because CI succeeds. CI establishes reproducible build evidence; the owner’s runtime test report establishes the acceptance evidence.

## 2. Owner acceptance loop

1. Engineering implements the scoped milestone.
2. CI runs static checks, unit tests and build tasks applicable to the source state.
3. CI publishes the APK and a machine-readable build manifest with the metadata above.
4. Owner downloads the exact APK, verifies its identity/digest where practical, and installs/tests it.
5. Owner exports diagnostics from the APK and provides a test report with PASS/FAIL/BLOCKED/NOT RUN outcomes.
6. Engineering reproduces and triages failures, updates code/docs/tests, and generates a new CI artifact.
7. The milestone is closed only after all required acceptance cases pass or explicitly accepted limitations are recorded.

The owner controls installation, permissions and device interaction. No autonomous download, install, UI interaction, permission grant, reboot, service restart, data deletion or unrelated storage scan is implied by this contract.

## 3. In-app diagnostic export

Every APK must include a diagnostic export facility appropriate to the features implemented in that milestone. It should be reachable from a clear Diagnostics/Support area and initiated explicitly by the owner.

### Required baseline fields

- diagnostic schema version and export timestamp;
- app versionName/versionCode, build variant and application ID;
- source commit SHA and CI workflow/run identifier;
- Android API level, device model and ABI summary;
- feature/capability state relevant to the tested functionality;
- subsystem, provider, driver or runtime versions when applicable;
- structured error code, severity, operation state and safe reproduction context;
- bounded, sanitized app-owned logs relevant to the selected diagnostic window.

### Conditional fields

Include only when relevant and available:
- CPU/GPU/NPU backend selection and actual execution placement;
- model identifier and digest (never model content or user prompts by default);
- inference latency/throughput and measurement methodology;
- resource usage, thermal state and battery-impact measurements;
- terminal/PTY operation status, process exit code and workspace health;
- service/job lifecycle transitions and reason codes;
- network endpoint category and connection outcome, excluding credentials and sensitive payloads.

### Privacy and security requirements

- Export is opt-in and user-initiated; explain what will be included before generation.
- Provide a preview/summary and allow the owner to inspect the bundle before sharing.
- Never include passwords, API keys, OAuth tokens, cookies, private keys, session credentials or signing material.
- Do not include private messages, user prompts, document contents, model input/output, screenshots or clipboard contents by default.
- Do not scan or package unrelated files, shared storage, SD-card contents or arbitrary directories.
- Keep logs app-owned, bounded by size/time, and apply redaction before export.
- Prefer pseudonymous or coarse device details; omit serial numbers, Android IDs, phone numbers, account identifiers and precise location unless a future narrowly scoped feature has a separately approved need.
- Use a documented archive format and manifest; include per-file hashes for integrity.
- Do not silently upload diagnostics. Sharing or upload must be a separate explicit owner action.

## 4. Diagnostic manifest example

A future implementation may emit a JSON manifest with this shape (values are illustrative placeholders, not actual build evidence):

```json
{
  "schema_version": 1,
  "exported_at": "2026-01-01T00:00:00Z",
  "app": {
    "application_id": "replace.with.actual.application.id",
    "version_name": "0.1.0",
    "version_code": 1,
    "build_variant": "debug"
  },
  "build": {
    "source_commit": "<commit-sha>",
    "workflow": "<workflow-name>",
    "run_id": "<run-id>",
    "artifact_sha256": "<sha256>"
  },
  "device": {
    "android_api": 36,
    "model": "<coarse-model-name>",
    "abi": "arm64-v8a"
  },
  "diagnostics": {
    "feature_states": {},
    "subsystems": {},
    "errors": [],
    "log_files": []
  },
  "redactions_applied": []
}
```

The example is a schema sketch only. Production code must use actual values, validate the schema, and ensure the archive cannot contain secrets or out-of-scope user data.

## 5. Milestone acceptance report

The owner report should identify:
- milestone and test candidate;
- APK version, CI run, source commit and SHA-256;
- device model and Android API;
- test case, preconditions and steps;
- expected and observed behavior;
- PASS / FAIL / BLOCKED / NOT RUN;
- diagnostic export reference;
- relevant screenshots or reproduction notes, with sensitive content redacted;
- limitations and owner acceptance decision.

## 6. Build security and provenance

- Pin and record build toolchain versions.
- Use least-privilege GitHub Actions permissions and protected secrets.
- Never put signing keys, credentials or tokens in the APK, logs or diagnostic export.
- Separate debug/test signing from production signing; production signing material must remain in protected CI secrets or a dedicated signing service.
- Generate artifact checksums and retain source-to-artifact provenance.
- Avoid untrusted pull-request code paths receiving privileged secrets.
- Keep dependency and licence checks in CI as the project adds dependencies.

## 7. Completion semantics

- CI_PASS: build and configured CI checks passed.
- APK_READY: artifact and manifest are available to the owner.
- OWNER_TESTED: owner supplied a report for the exact artifact.
- ACCEPTED: all milestone acceptance criteria passed or explicitly accepted exceptions are recorded.
- MILESTONE_COMPLETE: ACCEPTED state has been reviewed and recorded in the progress ledger.

These states must not be conflated. Hardware/backend claims require evidence from the owner-tested APK and must name the exact device, Android version, runtime/provider and tested workload.
