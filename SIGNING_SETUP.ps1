# Run locally in PowerShell. Keep both the keystore and password private.
$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot
if (-not (Get-Command keytool -ErrorAction SilentlyContinue)) { throw "JDK의 keytool이 PATH에 있어야 합니다." }
$target = Join-Path $PSScriptRoot "rankone-release.p12"
if (Test-Path -LiteralPath $target) { throw "기존 서명 키가 있습니다. 덮어쓰지 않습니다." }
keytool -genkeypair -keystore $target -storetype PKCS12 -alias rankone -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Project Rank One"
if ($LASTEXITCODE -ne 0) { throw "키 생성 실패" }
$encoded=[Convert]::ToBase64String([System.IO.File]::ReadAllBytes($target))
Set-Clipboard -Value $encoded
Write-Host "생성한 암호화 키의 base64가 클립보드에 복사되었습니다. GitHub Actions의 RANKONE_KEYSTORE_B64 secret 값으로만 붙여넣으세요."
Write-Host "RANKONE_KEY_PASSWORD secret에는 방금 직접 입력한 비밀번호를 따로 저장하세요. 소스 커밋/채팅에 넣지 마세요."
