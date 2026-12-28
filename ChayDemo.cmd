@echo off
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\run-demo.ps1" -OpenClient
if errorlevel 1 (
    pause
    exit /b 1
)
