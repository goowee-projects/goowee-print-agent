#!/usr/bin/env bash
set -euo pipefail

SERVICE_NAME="goowee-print-agent"
SERVICE_USER="goowee-print-agent"
SERVICE_FILE="/etc/systemd/system/${SERVICE_NAME}.service"
SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)"
APP_DIR="$(cd -- "${SCRIPT_DIR}/../.." && pwd -P)"
APP_EXECUTABLE="${APP_DIR}/bin/run"
CONFIG_FILE="${APP_DIR}/config.yml"
SERVICE_SOURCE="${APP_DIR}/bin/${SERVICE_NAME}.service"

if [[ "${EUID}" -ne 0 ]]; then
    echo "Run this script as root, for example: sudo $0" >&2
    exit 1
fi

if ! command -v systemctl >/dev/null 2>&1; then
    echo "systemctl was not found. This installer requires systemd." >&2
    exit 1
fi

if ! getent group lp >/dev/null 2>&1; then
    echo "The lp group is required by the systemd service for printer access." >&2
    exit 1
fi

if [[ ! -x "${APP_EXECUTABLE}" ]]; then
    echo "Application launcher not found or not executable: ${APP_EXECUTABLE}" >&2
    exit 1
fi

if [[ ! -f "${CONFIG_FILE}" ]]; then
    echo "Configuration not found: ${CONFIG_FILE}" >&2
    echo "Create it by copying config.yml.example to config.yml and configuring the agent first." >&2
    exit 1
fi

if [[ ! -f "${SERVICE_SOURCE}" ]]; then
    echo "Systemd unit file not found: ${SERVICE_SOURCE}" >&2
    exit 1
fi

systemd_escape() {
    local value="$1"
    value="${value//\\/\\\\}"
    value="${value//\"/\\\"}"
    value="${value//%/%%}"
    printf '%s' "${value}"
}

sed_escape_replacement() {
    local value="$1"
    value="${value//\\/\\\\}"
    value="${value//&/\\&}"
    value="${value//|/\\|}"
    printf '%s' "${value}"
}

SYSTEMD_APP_DIR="$(sed_escape_replacement "$(systemd_escape "${APP_DIR}")")"
TEMP_SERVICE="$(mktemp)"
trap 'rm -f "${TEMP_SERVICE}"' EXIT
sed "s|@APP_DIR@|${SYSTEMD_APP_DIR}|g" "${SERVICE_SOURCE}" >"${TEMP_SERVICE}"

if ! id "${SERVICE_USER}" >/dev/null 2>&1; then
    NOLOGIN_SHELL="$(command -v nologin || true)"
    if [[ -z "${NOLOGIN_SHELL}" ]]; then
        NOLOGIN_SHELL="/bin/false"
    fi
    useradd --system --user-group --home-dir "/var/lib/${SERVICE_NAME}" \
        --no-create-home --shell "${NOLOGIN_SHELL}" "${SERVICE_USER}"
fi

if ! getent group "${SERVICE_USER}" >/dev/null 2>&1; then
    groupadd --system "${SERVICE_USER}"
fi
usermod --append --groups "${SERVICE_USER}" "${SERVICE_USER}"

# Keep the configured API key readable by the service account only.
chown root:"${SERVICE_USER}" "${CONFIG_FILE}"
chmod 640 "${CONFIG_FILE}"

install -m 0644 "${TEMP_SERVICE}" "${SERVICE_FILE}"

systemctl daemon-reload
systemctl enable --now "${SERVICE_NAME}.service"

echo "Installed and started ${SERVICE_NAME}.service"
echo "Check status with: systemctl status ${SERVICE_NAME}.service"
