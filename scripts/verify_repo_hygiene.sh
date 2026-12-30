#!/usr/bin/env bash
set -euo pipefail

echo "==> Checking for forbidden committed signing material or secrets..."
forbidden_files="$(git ls-files | grep -E '\.(jks|keystore|p12|pfx)$|(^|/)(keystore|signing)\.properties$|(^|/)google-services\.json$|(^|/)\.repo/' || true)"
if [[ -n "$forbidden_files" ]]; then
  echo "ERROR: Forbidden files tracked in repository:"
  echo "$forbidden_files"
  exit 1
fi

echo "==> Scanning tracked source files for hardcoded private keys or tokens..."
if git grep -nE 'BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY|gh[pousr]_[A-Za-z0-9]{20,}|AKIA[0-9A-Z]{16}' -- \
  '*.kt' '*.java' '*.xml' '*.kts' '*.toml' '*.yml' '*.yaml' '*.properties' '*.sh' '*.pro' ':!*/test/*' ':!*/androidTest/*'; then
  echo "ERROR: Potential secret detected in tracked files."
  exit 1
fi

echo "==> Checking gradlew executable bit..."
if [[ ! -x gradlew ]]; then
  echo "ERROR: gradlew is not executable."
  exit 1
fi

echo "==> Checking trailing whitespace in code/config files..."
ws_hits="$(git grep -n '[[:blank:]]$' -- '*.kt' '*.xml' '*.kts' '*.toml' '*.yml' '*.yaml' '*.properties' '*.pro' || true)"
if [[ -n "$ws_hits" ]]; then
  echo "ERROR: Trailing whitespace found:"
  echo "$ws_hits"
  exit 1
fi

echo "==> Checking M1 manifest least-privilege invariants..."
manifest="app/src/main/AndroidManifest.xml"
# E17: INTERNET is declared but inert unless the in-app master opt-in is on; it is allowed
# exactly once, directly in the app manifest (never via a library/tool dependency merge).
internet_count="$(grep -c 'android.permission.INTERNET' "$manifest" || true)"
if [[ "$internet_count" -gt 1 ]]; then
  echo "ERROR: INTERNET permission declared more than once in $manifest"
  exit 1
fi
for forbidden_perm in \
  "android.permission.READ_EXTERNAL_STORAGE" \
  "android.permission.WRITE_EXTERNAL_STORAGE" \
  "android.permission.MANAGE_EXTERNAL_STORAGE" \
  "android.permission.RECEIVE_BOOT_COMPLETED" \
  "android.permission.FOREGROUND_SERVICE" \
  "android.permission.SCHEDULE_EXACT_ALARM" \
  "android.permission.SYSTEM_ALERT_WINDOW" \
  "android.permission.BIND_ACCESSIBILITY_SERVICE"; do
  # A mention inside tools:node="remove" is a library-merge removal, not a declaration;
  # any other direct declaration of a forbidden permission fails the check.
  if grep "$forbidden_perm" "$manifest" | grep -qv 'tools:node="remove"'; then
    echo "ERROR: Forbidden M1 permission declared directly in $manifest: $forbidden_perm"
    exit 1
  fi
done

echo "All repository hygiene checks passed."
