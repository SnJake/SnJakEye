param(
    [string]$SigningDirectory = "$env:USERPROFILE\.android\SnJakEye"
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$listing = "$root\docs\rustore"
$staging = "$root\.build\rustore"
$images = @(Get-ChildItem "$listing\screenshots" -File -Filter '*.png' | Sort-Object Name)
if ($images.Count -lt 3 -or $images.Count -gt 10) { throw 'Expected 3 to 10 screenshots.' }
foreach ($field in @{short=80; description=4000}.GetEnumerator()) {
    $text = (Get-Content "$listing\$($field.Key).txt" -Raw -Encoding UTF8).Trim()
    if (!$text -or $text.Length -gt $field.Value) { throw "Check the $($field.Key) text." }
}

& "$PSScriptRoot\build-android-release.ps1" -SigningDirectory $SigningDirectory -OutputDirectory $staging
$metadata = Get-Content "$root\android\app\build\outputs\apk\release\output-metadata.json" -Raw | ConvertFrom-Json
$version = $metadata.elements[0].versionName
$name = "SnJakEye-RuStore-$version"
$package = "$root\dist\$name"
New-Item -ItemType Directory -Force "$package\screenshots" | Out-Null
$apk = "SnJakEye-$version.apk"
Copy-Item -LiteralPath "$staging\SnJakEye-Android.apk" -Destination "$package\$apk"
Copy-Item -LiteralPath "$root\docs\privacy\ru.md" -Destination "$package\privacy-ru.md"

# Include only the reviewed store files, even if dist already contains other builds.
$files = 'short.txt','description.txt','changes.txt','faq.txt','icon.png'
foreach ($note in 'README.md','moderation.txt') {
    if (Test-Path -LiteralPath "$listing\$note" -PathType Leaf) { $files += $note }
}
$files += @($images | ForEach-Object { "screenshots/$($_.Name)" })
foreach ($file in $files) { Copy-Item -LiteralPath "$listing\$file" -Destination "$package\$file" }
Add-Type -AssemblyName System.IO.Compression,System.IO.Compression.FileSystem
$stream = [IO.File]::Create("$package.zip")
try {
    $archive = [IO.Compression.ZipArchive]::new($stream, 'Create')
    foreach ($file in ($files + $apk + 'privacy-ru.md')) {
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, "$package\$file", $file) | Out-Null
    }
}
finally {
    if ($archive) { $archive.Dispose() }
    $stream.Dispose()
}
Write-Host "RuStore files in $package and $package.zip"
