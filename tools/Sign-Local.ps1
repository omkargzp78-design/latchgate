# Run only on Windows under the same account for future releases.
$ErrorActionPreference = 'Stop'
$base = Join-Path $env:LOCALAPPDATA 'LatchGateSigning'
$store = Join-Path $base 'latchgate.p12'
$pw = Join-Path $base 'password.dpapi'
$root = Split-Path $PSScriptRoot
$inputApk = Join-Path $root 'app/build/outputs/apk/release/app-release-unsigned.apk'
$apk = Join-Path $root 'LatchGate-v1.0.0-beta.1.apk'
$signer = Join-Path $env:ANDROID_HOME 'build-tools/35.0.0/apksigner.bat'
if (!(Test-Path -LiteralPath $inputApk)) { throw "Build assembleRelease first." }
if (!(Test-Path -LiteralPath $base)) { New-Item -ItemType Directory -Path $base | Out-Null }
if (!(Test-Path -LiteralPath $pw)) {
    if (Test-Path -LiteralPath $store) { throw "Missing signing password. Restore the original file." }
    $bytes = New-Object byte[] 32
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    [Convert]::ToBase64String($bytes) | ConvertTo-SecureString -AsPlainText -Force | ConvertFrom-SecureString | Set-Content -LiteralPath $pw
}
$secret = Get-Content -LiteralPath $pw | ConvertTo-SecureString
try {
    $env:LATCH_PASSWORD = [Net.NetworkCredential]::new('', $secret).Password
    if (!(Test-Path -LiteralPath $store)) {
        if (Test-Path -LiteralPath $apk) { throw "Restore the existing keystore before updating." }
        & "$env:JAVA_HOME/bin/keytool.exe" -genkeypair -keystore $store -storetype PKCS12 -alias latchgate -keyalg RSA -keysize 3072 -validity 10000 -storepass:env LATCH_PASSWORD -dname 'CN=LatchGate'
        if ($LASTEXITCODE) { throw 'Key creation failed' }
    }
    & $signer sign --ks $store --ks-key-alias latchgate --ks-pass env:LATCH_PASSWORD --out $apk $inputApk
    if ($LASTEXITCODE) { throw 'Signing failed' }
    & $signer verify --verbose --print-certs $apk
    if ($LASTEXITCODE) { throw 'Signature verification failed' }
    Get-FileHash $apk
} finally { Remove-Item Env:LATCH_PASSWORD -ErrorAction SilentlyContinue }
