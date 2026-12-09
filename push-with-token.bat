@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo ============================================
echo   Tiger Translate - push to GitHub (token)
echo ============================================
echo.

REM ---- Locate git (WorkBuddy portable git, not on system PATH) ----
set "GITBIN=C:\Users\frema\AppData\Local\Programs\WorkBuddy\versions\5.12.3\resources\vendor\PortableGit\mingw64\bin"
if not exist "%GITBIN%\git.exe" set "GITBIN=C:\Users\frema\.workbuddy\binaries\PortableGit\versions\1.3.0\bin"
set "PATH=%GITBIN%;%PATH%"

where git >nul 2>&1
if errorlevel 1 (
  echo [ERROR] git.exe not found at:
  echo   %GITBIN%
  echo.
  pause
  exit /b 1
)
echo Using git: %GITBIN%\git.exe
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
echo Repo is now slim (only ~650KB), push should be fast and reliable.
echo Pushing with token (no login window will appear)...
echo.

REM Push using token embedded in URL - bypasses credential manager entirely
REM --force: history was rewritten to drop the 52MB AAR, overwrite remote if any
git push --force "https://freman123:%GH_TOKEN%@github.com/freman123/tiger-translate.git" main

echo.
if %ERRORLEVEL%==0 (
  echo ============================================
  echo   SUCCESS! Code is on GitHub.
  echo ============================================
) else (
  echo ============================================
  echo   PUSH FAILED - see error above.
  echo   Window stays open. Send screenshot to WorkBuddy.
  echo ============================================
)
echo.
pause
