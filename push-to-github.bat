@echo off
chcp 65001 >nul
cd /d "%~dp0"

echo ============================================
echo   Tiger Translate - push to GitHub
echo ============================================
echo.

REM ---- Locate git (WorkBuddy ships a portable git not on system PATH) ----
set "GITBIN=C:\Users\frema\AppData\Local\Programs\WorkBuddy\versions\5.12.3\resources\vendor\PortableGit\mingw64\bin"
if not exist "%GITBIN%\git.exe" set "GITBIN=C:\Users\frema\.workbuddy\binaries\PortableGit\versions\1.3.0\bin"
set "PATH=%GITBIN%;%PATH%"

where git >nul 2>&1
if errorlevel 1 (
  echo [ERROR] git.exe not found. Tried:
  echo   %GITBIN%
  echo.
  pause
  exit /b 1
)
echo Using git: %GITBIN%\git.exe
echo.

echo  Repo: https://github.com/freman123/tiger-translate
echo  Branch: main
echo.
echo  Make sure you have created an EMPTY public repo
echo  named "tiger-translate" on GitHub first.
echo.
pause

echo.
echo Setting up credential helper...
git config --global credential.helper manager

echo.
echo Pushing to GitHub...
echo (A login window may pop up - sign in with your GitHub account)
echo.

git push -u origin main

echo.
if %ERRORLEVEL%==0 (
  echo ============================================
  echo   SUCCESS! Code is on GitHub.
  echo   Next: go to DEPLOY.md step 3 to upload the APK to Releases.
  echo ============================================
) else (
  echo ============================================
  echo   PUSH FAILED.
  echo   Check: 1) repo created  2) repo URL  3) GitHub login
  echo ============================================
)
echo.
pause
