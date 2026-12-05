set APP_SERVICE_NAME=goowee-print-agent
set APP_DIR=C:\goowee-print-agent
set APP_NAME=service

"%~dp0nssm.exe" install "%APP_SERVICE_NAME%" "%APP_DIR%\bin\%APP_NAME%.bat"
pause