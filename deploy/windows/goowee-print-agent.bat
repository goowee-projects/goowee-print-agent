@echo off
setlocal

for %%I in ("%~dp0..") do set "ROOT_DIR=%%~fI"
set "APP_NAME=run"
pushd "%ROOT_DIR%"
set "JAVA_OPTS=-Dspring.config.location=config.yml"

call "%ROOT_DIR%\bin\%APP_NAME%.bat"
set "APP_EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %APP_EXIT_CODE%
