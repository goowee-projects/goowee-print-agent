#!/usr/bin/env bash
set -euo pipefail

SERVICE_NAME="goowee-print-agent"
SERVICE_FILE="/etc/systemd/system/${SERVICE_NAME}.service"

if [[ "${EUID}" -ne 0 ]]; then
    echo "Run this script as root, for example: sudo $0" >&2
    exit 1
fi

if ! command -v systemctl >/dev/null 2>&1; then
    echo "systemctl was not found. This uninstaller requires systemd." >&2
    exit 1
fi

if [[ -f "${SERVICE_FILE}" ]]; then
    systemctl daemon-reload
    systemctl disable --now "${SERVICE_NAME}.service"
    rm "${SERVICE_FILE}"
    systemctl daemon-reload
    systemctl reset-failed "${SERVICE_NAME}.service" || true
    echo "Removed ${SERVICE_NAME}.service"
else
    echo "${SERVICE_NAME}.service is not installed"
fi

echo "Application files, configuration, and service data were left in place."
