@echo off
chcp 65001 >nul
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0deepseek_probe.ps1"
echo.
echo If the window closes too fast, run the .ps1 from PowerShell instead.
pause
