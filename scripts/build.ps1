param([switch]$WindowsOnly)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$dist = Join-Path $root 'dist'
$desktop = Join-Path $dist 'SnJakEye-Windows'
$dotnet = Join-Path $root '.build\dotnet\dotnet.exe'
if (!(Test-Path -LiteralPath $dotnet)) { $dotnet = 'dotnet' }
Push-Location $root
try {
    & "$PSScriptRoot\build-camera.ps1"
    & $dotnet run --project tests -c Release
    if ($LASTEXITCODE) { throw 'Windows tests failed.' }
    & $dotnet publish windows -c Release -r win-x64 --self-contained true -o $desktop `
        -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true -p:DebugType=None
    if ($LASTEXITCODE) { throw 'Windows publish failed.' }

    $deps = Get-Content 'windows\bin\Release\net10.0-windows\win-x64\SnJakEye.deps.json' -Raw | ConvertFrom-Json
    $packages = (Get-Content 'windows\obj\project.assets.json' -Raw | ConvertFrom-Json).project.restore.packagesPath
    $notices = New-Item -ItemType Directory -Force "$desktop\licenses"
    foreach ($pack in $deps.libraries.psobject.Properties.Name -like 'runtimepack.*') {
        $relative = $pack.Substring('runtimepack.'.Length)
        $name = $relative.Split('/')[0]
        Get-ChildItem "$packages\$relative" -File | Where-Object Name -Match '^(LICENSE|THIRD-PARTY-NOTICES)' |
            ForEach-Object { Copy-Item $_.FullName "$notices\$name-$($_.Name)" }
    }

    $files = 'SnJakEye.exe','LICENSE.txt','camera','licenses' | ForEach-Object { Join-Path $desktop $_ }
    Compress-Archive -Path $files -DestinationPath "$dist\SnJakEye-Windows-x64.zip" -Force
    if (!$WindowsOnly) {
        & "$root\android\gradlew.bat" -p android :app:assembleDebug :app:lintDebug
        if ($LASTEXITCODE) { throw 'Android build failed.' }
        Copy-Item 'android\app\build\outputs\apk\debug\app-debug.apk' "$dist\SnJakEye-Android-debug.apk"
    }
    Write-Host "Built in $dist"
}
finally {
    Pop-Location
}
