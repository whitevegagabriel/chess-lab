#!/usr/bin/env bash
set -euo pipefail

# Backward-compatible wrapper delegating to build_android_all.sh.
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
exec "$SCRIPT_DIR/build_android_all.sh" --abis x86_64 "$@"
