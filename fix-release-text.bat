@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo ============================================
echo   Fix Chinese text in GitHub Release v1.7
echo ============================================
echo.

set /p GH_TOKEN="Paste your ghp_ token here, then press Enter: "
if "%GH_TOKEN%"=="" (
  echo [ERROR] No token entered.
  pause
  exit /b 1
)

echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0fix-release-text.ps1" -Token "%GH_TOKEN%"

echo.
pause
