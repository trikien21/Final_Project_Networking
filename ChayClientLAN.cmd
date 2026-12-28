@echo off
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\run-client.ps1" -Lan
if errorlevel 1 (
    pause
    exit /b 1
)
