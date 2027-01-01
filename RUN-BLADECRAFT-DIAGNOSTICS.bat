@echo off
setlocal
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0BladeCraft-Run-Checks-And-Client.ps1"
echo.
echo Diagnostic runner finished.
pause
