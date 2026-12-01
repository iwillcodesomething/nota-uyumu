#!/usr/bin/env bash
# Otomatik uyum kontrolleri (docs/UYUM-GOREVI.md §3). Ayrıntı: scripts/uyum_kontrol.py
set -euo pipefail
cd "$(dirname "$0")/.."
exec python3 scripts/uyum_kontrol.py "$@"
