@echo off
setlocal

set "APP_SERVICE_NAME=goowee-print-agent"
for %%I in ("%~dp0..\..") do set "APP_DIR=%%~fI"
set "NSSM=%~dp0nssm.exe"
set "SERVICE_SCRIPT=%APP_DIR%\bin\goowee-print-agent.bat"

net session >nul 2>&1
if errorlevel 1 (
    echo Run this installer as Administrator.
    exit /b 1
)

if not exist "%NSSM%" (
    echo NSSM was not found: "%NSSM%"
    exit /b 1
)
if not exist "%APP_DIR%\config.yml" (
    echo Configuration not found: "%APP_DIR%\config.yml"
    echo Copy config.yml.example to config.yml and configure it before installing.
    exit /b 1
)
if not exist "%APP_DIR%\bin\run.bat" (
    echo Application launcher not found: "%APP_DIR%\bin\run.bat"
    exit /b 1
)
if not exist "%SERVICE_SCRIPT%" (
    echo Service launcher not found: "%SERVICE_SCRIPT%"
    exit /b 1
)

"%NSSM%" install "%APP_SERVICE_NAME%" "%SERVICE_SCRIPT%"
if errorlevel 1 exit /b 1

"%NSSM%" set "%APP_SERVICE_NAME%" AppDirectory "%APP_DIR%"
if errorlevel 1 exit /b 1

"%NSSM%" start "%APP_SERVICE_NAME%"
if errorlevel 1 (
    echo Service installed, but could not be started. Check the Windows service logs.
    exit /b 1
)

echo Installed and started %APP_SERVICE_NAME%.
