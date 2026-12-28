param(
    [string]$SigningDirectory = "$env:USERPROFILE\.android\SnJakEye",
    [string]$OutputDirectory = (Join-Path (Split-Path $PSScriptRoot) 'dist')
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$tools = Join-Path $env:ANDROID_HOME 'build-tools\35.0.0'
$keystore = Join-Path $SigningDirectory 'release.p12'
$password = Join-Path $SigningDirectory 'release.password.xml'
if (!(Test-Path -LiteralPath $keystore) -or !(Test-Path -LiteralPath $password)) {
    throw 'Provide the existing release.p12 and its Windows-protected SecureString in release.password.xml. Never generate a replacement key for an update.'
}

& "$root\android\gradlew.bat" -p "$root\android" :app:assembleRelease :app:lintRelease
if ($LASTEXITCODE) { throw 'Android release build failed.' }

$unsigned = "$root\android\app\build\outputs\apk\release\app-release-unsigned.apk"
& "$tools\zipalign.exe" -c -P 16 4 $unsigned
if ($LASTEXITCODE) { throw 'APK alignment check failed.' }

New-Item -ItemType Directory -Force $OutputDirectory | Out-Null
$apk = Join-Path $OutputDirectory 'SnJakEye-Android.apk'
$credential = [PSCredential]::new('snjakeye', (Import-Clixml -LiteralPath $password))
try {
    $env:SNJAKEYE_APKSIGNER_PASS = $credential.GetNetworkCredential().Password
    & "$tools\apksigner.bat" sign --ks $keystore --ks-key-alias snjakeye --ks-pass env:SNJAKEYE_APKSIGNER_PASS --v4-signing-enabled false --out $apk $unsigned
    if ($LASTEXITCODE) { throw 'APK signing failed.' }
}
finally {
    $env:SNJAKEYE_APKSIGNER_PASS = $null
}

& "$tools\apksigner.bat" verify --verbose --print-certs $apk
if ($LASTEXITCODE) { throw 'APK signature check failed.' }
Write-Host "Signed $apk"
