#!/usr/bin/env bash
# Retry transient artifact transfers only. Never retry a failed test or run it during cache preparation.
set -euo pipefail
log=$(mktemp)
trap 'rm -f "$log"' EXIT
for attempt in 1 2 3; do
    if mvn -B -ntp -U test-compile |& tee "$log"; then
        exit 0
    fi
    if ((attempt == 3)) || ! grep -Eiq '(transfer|download|resolve).*(429|50[0234]|timed out|connection reset)' "$log"; then
        exit 1
    fi
    sleep "$((attempt * 10 + RANDOM % 6))"
done
