@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo ============================================
echo   Tiger Translate - upload APK to Release
echo ============================================
echo.

echo ------------------------------------------------------------
echo  HOW TO GET A TOKEN:
echo  1. Open  https://github.com/settings/tokens
echo  2. Generate new token ^> classic
echo  3. Check ONLY "repo", set expiration 90 days
echo  4. Generate, then COPY the ghp_... string
echo ------------------------------------------------------------
echo.

set /p GH_TOKEN="Paste your ghp_ token here, then press Enter: "

if "%GH_TOKEN%"=="" (
  echo [ERROR] No token entered.
  pause
  exit /b 1
)

echo.
echo Starting upload (this can take several minutes for 763MB)...
echo.

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0upload-release.ps1" -Token "%GH_TOKEN%"

echo.
echo ============================================
echo   DONE - check the result above.
echo   If UPLOAD_OK, the README download link works.
echo ============================================
echo.
pause
