@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo ============================================
echo   Tiger Translate - push README update
echo ============================================
echo.

set "GITBIN=C:\Users\frema\AppData\Local\Programs\WorkBuddy\versions\5.12.3\resources\vendor\PortableGit\mingw64\bin"
if not exist "%GITBIN%\git.exe" set "GITBIN=C:\Users\frema\.workbuddy\binaries\PortableGit\versions\1.3.0\bin"
set "PATH=%GITBIN%;%PATH%"

set /p GH_TOKEN="Paste your ghp_ token here, then press Enter: "
if "%GH_TOKEN%"=="" (
  echo [ERROR] No token entered.
  pause
  exit /b 1
)

echo.
echo Pushing README update (normal push, no force)...
echo.

git push "https://freman123:%GH_TOKEN%@github.com/freman123/tiger-translate.git" main

echo.
if %ERRORLEVEL%==0 (
  echo ============================================
  echo   SUCCESS! README updated on GitHub.
  echo ============================================
) else (
  echo ============================================
  echo   PUSH FAILED - see error above.
  echo ============================================
)
echo.
pause
