#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build
log=build/verify.log
: > "$log"
check_step() {
    printf 'Running %s\n' "$*" >> "$log"
    if ! "$@" >> "$log" 2>&1; then
        printf 'Failed %s (see %s)\n' "$*" "$log" >&2
        tail -n 25 "$log" >&2
        exit 1
    fi
}
check_step python3 tools/pack.py
check_step bash tools/compile.sh
for test in check tdm_fixtures tdm_parity worlds world_settings installer; do
    check_step python3 "tests/$test.py"
done
check_step bash tools/client.sh
check_step python3 tests/fps.py
printf 'Gunz checks passed (%s)\n' "$log"
