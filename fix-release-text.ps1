param([Parameter(Mandatory=$true)][string]$Token)

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$headers = @{
    'Authorization' = "token $Token"
    'Accept'        = 'application/vnd.github+json'
    'User-Agent'    = 'tiger-translate-uploader'
}

$repo = 'freman123/tiger-translate'
$tag  = 'v1.7'

$name = '虎的翻译助理 v1.7'
$body = "完全离线的安卓翻译 App。`n`n基于腾讯混元 HY-MT1.5-1.8B 的 1.25-bit 量化模型，所有翻译在本机完成。`n`n- 37 种语言互译`n- 离线语音识别（SenseVoice + 可选 Omnilingual 小语种）`n- 界面语言：中 / 英 / 日 / 韩`n`n要求：Android 10+，arm64-v8a。首次启动需预留约 700MB 空间。"

Write-Host 'Looking up release...'
$rel = Invoke-RestMethod -Method Get `
    -Uri "https://api.github.com/repos/$repo/releases/tags/$tag" `
    -Headers $headers -UseBasicParsing
Write-Host "Release id=$($rel.id)"

# KEY FIX: send body as UTF-8 bytes, otherwise PS 5.1 encodes CJK as '?'
$payload = @{ name = $name; body = $body } | ConvertTo-Json -Depth 5
$utf8Bytes = [System.Text.Encoding]::UTF8.GetBytes($payload)

Write-Host 'Patching release title and description with UTF-8...'
try {
    $r = Invoke-RestMethod -Method Patch `
        -Uri "https://api.github.com/repos/$repo/releases/$($rel.id)" `
        -Headers $headers -Body $utf8Bytes `
        -ContentType 'application/json; charset=utf-8' -UseBasicParsing
    Write-Host ''
    Write-Host 'TEXT_FIX_OK'
    Write-Host "  name: $($r.name)"
    Write-Host "  body: $($r.body.Substring(0, [Math]::Min(40, $r.body.Length)))..."
} catch {
    Write-Host ''
    Write-Host "TEXT_FIX_FAILED: $($_.Exception.Message)"
    if ($_.ErrorDetails.Message) { Write-Host $_.ErrorDetails.Message }
    exit 1
}
