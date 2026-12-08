@echo off
setlocal

set "APP_SERVICE_NAME=goowee-print-agent"
set "NSSM=%~dp0nssm.exe"

net session >nul 2>&1
if errorlevel 1 (
    echo Run this uninstaller as Administrator.
    exit /b 1
)

"%NSSM%" remove "%APP_SERVICE_NAME%" confirm
if errorlevel 1 exit /b 1

echo Removed %APP_SERVICE_NAME%. Application files and configuration were left in place.
