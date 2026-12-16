$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot
if (-not (Get-Command gradle -ErrorAction SilentlyContinue)) {
    throw "Gradle 8.9를 설치하고 PATH에 등록하거나 Android Studio에서 프로젝트를 열어 빌드하세요."
}
if (-not (Get-Command npm -ErrorAction SilentlyContinue)) { throw "Node.js 22 / npm 설치 필요" }
Push-Location precision
try {
    npm ci --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { throw "npm ci 실패" }
    npm test
    if ($LASTEXITCODE -ne 0) { throw "정밀 엔진 테스트 실패" }
    npm run bundle
    if ($LASTEXITCODE -ne 0) { throw "정밀 엔진 번들 실패" }
} finally { Pop-Location }
gradle :app:assembleDebug --no-daemon
if ($LASTEXITCODE -ne 0) { throw "빌드 실패: 로그를 확인하세요." }
$apk = Join-Path $PSScriptRoot "app\build\outputs\apk\debug\app-debug.apk"
if (-not (Test-Path -LiteralPath $apk)) { throw "APK 파일을 찾지 못했습니다." }
Get-Item -LiteralPath $apk
