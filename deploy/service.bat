@echo off
@echo Running application...

set ROOT_DIR="C:\goowee-print-agent"
set APP_NAME="goowee-print-agent"
cmd /C "set JAVA_OPTS="-Dspring.config.location=%ROOT_DIR%\config.yml" && %ROOT_DIR%\bin\%APP_NAME%.bat"