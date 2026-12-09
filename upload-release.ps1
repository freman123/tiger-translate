param([Parameter(Mandatory=$true)][string]$Token)

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$headers = @{
    'Authorization' = "token $Token"
    'Accept'        = 'application/vnd.github+json'
    'User-Agent'    = 'tiger-translate-uploader'
}

$tag  = 'v1.7'
$name = '虎的翻译助理 v1.7'
$body = "完全离线的安卓翻译 App。`n`n基于腾讯混元 HY-MT1.5-1.8B 的 1.25-bit 量化模型，所有翻译在本机完成。`n`n- 37 种语言互译`n- 离线语音识别（SenseVoice + 可选 Omnilingual 小语种）`n- 界面语言：中 / 英 / 日 / 韩`n`n要求：Android 10+，arm64-v8a。首次启动需预留约 700MB 空间。"

Write-Host '============================================'
Write-Host '  Tiger Translate - upload APK to Release'
Write-Host '============================================'
Write-Host ''

# ---- Step 1: find or create the release ----
Write-Host "[$tag] Checking existing release..."
$release = $null
try {
    $release = Invoke-RestMethod -Method Get `
        -Uri "https://api.github.com/repos/freman123/tiger-translate/releases/tags/$tag" `
        -Headers $headers -UseBasicParsing
    Write-Host "RELEASE_EXISTS id=$($release.id)"
} catch {
    Write-Host 'No existing release, creating one...'
    $payload = @{
        tag_name = $tag
        name     = $name
        body     = $body
        draft    = $false
        prerelease = $false
    } | ConvertTo-Json -Depth 5
    $utf8Bytes = [System.Text.Encoding]::UTF8.GetBytes($payload)
    try {
        $release = Invoke-RestMethod -Method Post `
            -Uri 'https://api.github.com/repos/freman123/tiger-translate/releases' `
            -Headers $headers -Body $utf8Bytes `
            -ContentType 'application/json; charset=utf-8' -UseBasicParsing
        Write-Host "RELEASE_CREATED id=$($release.id)"
    } catch {
        Write-Host "RELEASE_FAILED: $($_.Exception.Message)"
        if ($_.ErrorDetails.Message) { Write-Host $_.ErrorDetails.Message }
        exit 1
    }
}

# ---- Step 2: upload the APK asset ----
$apk = Join-Path (Split-Path $PSScriptRoot -Parent) 'Tiger Translate-1.25bit-v1.7.apk'
if (-not (Test-Path $apk)) {
    Write-Host "APK_NOT_FOUND: $apk"
    exit 1
}
$sizeMB = [math]::Round((Get-Item $apk).Length / 1MB, 1)
Write-Host "APK found: $sizeMB MB"
Write-Host 'Uploading (this may take several minutes, please wait)...'

$assetName = 'Tiger Translate-1.25bit-v1.7.apk'
$uri = "https://uploads.github.com/repos/freman123/tiger-translate/releases/$($release.id)/assets?name=" + [uri]::EscapeDataString($assetName)
$upHeaders = @{
    'Authorization' = "token $Token"
    'Accept'        = 'application/vnd.github+json'
    'User-Agent'    = 'tiger-translate-uploader'
    'Content-Type'  = 'application/octet-stream'
}

try {
    $asset = Invoke-RestMethod -Method Post -Uri $uri -Headers $upHeaders `
        -InFile $apk -UseBasicParsing -TimeoutSec 3600
    Write-Host ''
    Write-Host '============================================'
    Write-Host '  UPLOAD_OK'
    Write-Host "  $($asset.browser_download_url)"
    Write-Host "  https://github.com/freman123/tiger-translate/releases/tag/$tag"
    Write-Host '============================================'
} catch {
    Write-Host ''
    Write-Host "UPLOAD_FAILED: $($_.Exception.Message)"
    if ($_.ErrorDetails.Message) { Write-Host $_.ErrorDetails.Message }
    Write-Host 'Tip: check your network (try phone hotspot) and re-run.'
    exit 1
}
