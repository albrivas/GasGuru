#!/usr/bin/env bash
set -uo pipefail

if [ "$#" -gt 0 ] && { [ "$1" = "./gradlew" ] || [ "$1" = "gradlew" ]; }; then
  shift
fi

if [ "$#" -eq 0 ]; then
  echo "Uso: gradle-summary.sh <tareas y opciones de Gradle>" >&2
  exit 64
fi

ROOT="$(git rev-parse --show-toplevel 2>/dev/null || pwd)"
LOG_DIR="/private/tmp/claude-$(id -u)/gradle-summary"
LOG="$LOG_DIR/gradle-$(date +%Y%m%d-%H%M%S)-$$.log"
MARKER="$LOG.start"
if ! mkdir -p "$LOG_DIR" || ! touch "$MARKER" "$LOG"; then
  echo "No se puede escribir el log en $LOG_DIR" >&2
  exit 70
fi
find "$LOG_DIR" -type f -mmin +720 -delete 2>/dev/null

START=$(date +%s)
(cd "$ROOT" && ./gradlew "$@" --console=plain --warning-mode=none >"$LOG" 2>&1)
STATUS=$?
ELAPSED=$(( $(date +%s) - START ))

if [ "$STATUS" -eq 0 ]; then
  echo "BUILD SUCCESSFUL en ${ELAPSED}s: $*"
  rm -f "$LOG" "$MARKER"
  exit 0
fi

echo "BUILD FAILED en ${ELAPSED}s: $*"
echo

FAILED_TASKS=$(grep -E "^> Task .* FAILED$|Execution failed for task" "$LOG" | sed -E "s/^.*(Execution failed for task '|> Task )([^' ]+).*/\2/" | sort -u)
if [ -n "$FAILED_TASKS" ]; then
  echo "Tareas que fallan:"
  echo "$FAILED_TASKS" | sed 's/^/  /'
  echo
fi

COMPILE_ERRORS=$(grep -E "^e: " "$LOG" | sed "s|file://$ROOT/||; s|$ROOT/||" | sort -u)
if [ -n "$COMPILE_ERRORS" ]; then
  echo "Errores de compilación ($(echo "$COMPILE_ERRORS" | wc -l | tr -d ' ')):"
  echo "$COMPILE_ERRORS" | head -20 | sed 's/^/  /'
  echo
fi

TEST_FAILURES=$(find "$ROOT" -path "*/build/test-results/*" -name "*.xml" -newer "$MARKER" -not -path "*/.claude/*" 2>/dev/null \
  | python3 -I -c '
import sys, xml.etree.ElementTree as ET
seen = 0
for path in (p.strip() for p in sys.stdin if p.strip()):
    try:
        root = ET.parse(path).getroot()
    except ET.ParseError:
        continue
    for case in root.iter("testcase"):
        problem = case.find("failure")
        if problem is None:
            problem = case.find("error")
        if problem is None:
            continue
        seen += 1
        if seen > 15:
            continue
        lines = (problem.text or "").strip().splitlines()
        message = problem.get("message") or (lines[0] if lines else "")
        print("  %s.%s: %s" % (case.get("classname"), case.get("name"), message[:300]))
if seen > 15:
    print(f"  ... y {seen - 15} más")
')
if [ -n "$TEST_FAILURES" ]; then
  echo "Tests que fallan:"
  echo "$TEST_FAILURES"
  echo
fi

DETEKT=$(grep -E "^(/[^:]+|[A-Za-z0-9_.-]+/[^:]+)\.kts?:[0-9]+:[0-9]+: " "$LOG" | sed "s|$ROOT/||" | sort -u)
if [ -n "$DETEKT" ]; then
  echo "detekt ($(echo "$DETEKT" | wc -l | tr -d ' ')):"
  echo "$DETEKT" | head -20 | sed 's/^/  /'
  echo
fi

if [ -z "$FAILED_TASKS$COMPILE_ERRORS$TEST_FAILURES$DETEKT" ]; then
  echo "Sin errores reconocibles. Lo que dice Gradle:"
  grep -A 15 -E "^\* What went wrong:" "$LOG" | head -20 | sed 's/^/  /'
  echo
fi

rm -f "$MARKER"
echo "Log completo: $LOG"
exit "$STATUS"
