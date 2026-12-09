@echo off
chcp 65001 >nul

echo ============================================
echo   Clean GitHub entries from hosts file
echo ============================================
echo.
echo  This script MUST be run as Administrator:
echo    Right-click this file -^> "Run as administrator"
echo.

net session >nul 2>&1
if errorlevel 1 (
  echo [ERROR] NOT running as Administrator!
  echo.
  echo Right-click the file and choose "Run as administrator".
  echo.
  pause
  exit /b 1
)

echo Running as Administrator. Cleaning hosts...
echo.

set "HOSTS=C:\Windows\System32\drivers\etc\hosts"
set "TMPH=%TEMP%\hosts_tiger_clean.tmp"

REM Back up first
copy /y "%HOSTS%" "%HOSTS%.tiger-backup" >nul
if errorlevel 1 (
  echo [ERROR] Could not back up hosts file.
  pause
  exit /b 1
)
echo Backup saved to: %HOSTS%.tiger-backup

REM Remove all lines with the stale GitHub IPs
findstr /v /i "20.205.243.166 140.82.114.6 185.199.108.153" "%HOSTS%" > "%TMPH%"
if errorlevel 1 (
  echo [ERROR] findstr failed.
  pause
  exit /b 1
)

copy /y "%TMPH%" "%HOSTS%" >nul
if errorlevel 1 (
  echo [ERROR] Could not write hosts file.
  pause
  exit /b 1
)
del "%TMPH%" >nul 2>&1

echo.
echo [OK] Stale GitHub IP entries removed.
echo Remaining github entries (should be empty):
findstr /i "github" "%HOSTS%" 2>nul
echo.
echo ============================================
echo   DONE. Now:
echo   1. Switch to phone hotspot (or run ipconfig /flushdns)
echo   2. Re-run push-with-token.bat
echo ============================================
echo.
pause
