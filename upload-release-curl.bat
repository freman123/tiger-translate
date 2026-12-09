@echo off
chcp 65001 >nul
cd /d "%~dp0"
setlocal

echo ============================================
echo   Tiger Translate - upload APK (curl, with progress)
echo ============================================
echo.

set /p GH_TOKEN="Paste your ghp_ token here, then press Enter: "
if "%GH_TOKEN%"=="" (
  echo [ERROR] No token entered.
  pause
  exit /b 1
)

set "APK=%~dp0..\Tiger Translate-1.25bit-v1.7.apk"
if not exist "%APK%" (
  echo [ERROR] APK not found: %APK%
  pause
  exit /b 1
)

REM Get release id (reuse existing v1.7 release)
echo Looking up release id...
set "HDR=%TEMP%\tiger_gh_hdr.txt"
> "%HDR%" echo Authorization: token %GH_TOKEN%
>>"%HDR%" echo Accept: application/vnd.github+json
>>"%HDR%" echo User-Agent: tiger-translate-uploader

curl -s -H @"%HDR%" "https://api.github.com/repos/freman123/tiger-translate/releases/tags/v1.7" -o "%TEMP%\tiger_rel.json"
for /f "usebackq tokens=1 delims=," %%A in (`findstr /b "  \"id\":" "%TEMP%\tiger_rel.json"`) do set "REL_LINE=%%A"
for /f "tokens=2 delims=:" %%a in ("%REL_LINE%") do set "REL_ID=%%a"
set "REL_ID=%REL_ID: =%"
if not defined REL_ID (
  echo [ERROR] Could not find release id. Is v1.7 release created?
  pause
  exit /b 1
)
echo Release id: %REL_ID%

echo.
echo Uploading 763MB with progress bar...
echo (You will see live speed/percentage. Ctrl+C to abort.)
echo.

set "UHDR=%TEMP%\tiger_gh_upl_hdr.txt"
> "%UHDR%" echo Authorization: token %GH_TOKEN%
>>"%UHDR%" echo Accept: application/vnd.github+json
>>"%UHDR%" echo User-Agent: tiger-translate-uploader
>>"%UHDR%" echo Content-Type: application/octet-stream

curl --fail --retry 3 --retry-delay 5 -# ^
  -H @"%UHDR%" ^
  --data-binary "@%APK%" ^
  "https://uploads.github.com/repos/freman123/tiger-translate/releases/%REL_ID%/assets?name=Tiger%%20Translate-1.25bit-v1.7.apk"

echo.
if %ERRORLEVEL%==0 (
  echo ============================================
  echo   UPLOAD_OK - check:
  echo   https://github.com/freman123/tiger-translate/releases/tag/v1.7
  echo ============================================
) else (
  echo ============================================
  echo   UPLOAD_FAILED - see error above.
  echo   Try: phone hotspot, then re-run this script.
  echo ============================================
)
del "%HDR%" "%UHDR%" "%TEMP%\tiger_rel.json" >nul 2>&1
echo.
pause
