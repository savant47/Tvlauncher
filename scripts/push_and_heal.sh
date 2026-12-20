#!/usr/bin/env bash
set -euo pipefail

# AsserLauncher Pre-Push Verify -> Local Build -> Auto Push -> CI Watch
# Zero hardcoded tokens or credentials (uses git credential fill via ci_watch.sh).

COMMIT_MSG="${1:-Update AsserLauncher and verify CI}"
BRANCH="${2:-main}"

if [ -f "./gradlew" ]; then
  chmod +x ./gradlew
  GRADLE_BIN="./gradlew"
elif command -v gradle >/dev/null 2>&1; then
  GRADLE_BIN="gradle"
else
  echo "ERROR: Neither ./gradlew nor gradle found in PATH."
  exit 1
fi

echo "==> [1/4] Static check (Zero AndroidX/GMS, balanced delimiters, valid XML)"
python3 - << 'EOF'
import os, re, xml.etree.ElementTree as ET

bad_refs = re.compile(r'\b(androidx|com\.google\.android\.gms|com\.google\.firebase|kotlin)\b')
errors = []

for mod in ['tv-launcher', 'phone-remote']:
    src_root = os.path.join(mod, 'src', 'main')
    if not os.path.isdir(src_root):
        continue
    for root, _, files in os.walk(src_root):
        for fn in files:
            path = os.path.join(root, fn)
            if fn.endswith('.java'):
                with open(path, 'r', encoding='utf-8') as f:
                    txt = f.read()
                if bad_refs.search(txt):
                    errors.append(f"Forbidden ref in {path}")
                cleaned = re.sub(r'//.*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'', '', txt)
                for a, b in [('{', '}'), ('(', ')'), ('[', ']')]:
                    if cleaned.count(a) != cleaned.count(b):
                        errors.append(f"Unbalanced {a}{b} in {path}")
            elif fn.endswith('.xml'):
                try:
                    ET.parse(path)
                except Exception as e:
                    errors.append(f"XML error in {path}: {e}")

if errors:
    for e in errors:
        print("STATIC_ERROR:", e)
    raise SystemExit(1)
print("STATIC_OK")
EOF

echo "==> [2/4] Local release APK build test"
"$GRADLE_BIN" :tv-launcher:assembleRelease :phone-remote:assembleRelease --no-daemon

if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  echo "INFO: No local .git repo in this environment. Sync changes using AI Studio GitHub button."
  exit 0
fi

echo "==> [3/4] Commit and push to origin/${BRANCH}"
git add -A
if ! git diff --cached --quiet; then
  git commit -m "$COMMIT_MSG"
fi
git push origin "$BRANCH"

echo "==> [4/4] Watching GitHub Actions CI"
bash scripts/ci_watch.sh "$(git rev-parse HEAD)"
