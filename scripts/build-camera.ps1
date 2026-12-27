$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$source = Join-Path $root '.build\softcam'
$revision = '35349254167528884873e41c0b7e6b1939c74d26'
$vswhere = "${env:ProgramFiles(x86)}\Microsoft Visual Studio\Installer\vswhere.exe"
$msbuild = & $vswhere -latest -products '*' -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -find 'MSBuild\**\Bin\MSBuild.exe' | Select-Object -First 1
if (!$msbuild) { throw 'Install Visual Studio 2022 with Desktop development with C++.' }

if (!(Test-Path "$source\.git")) {
    git clone --no-checkout https://github.com/tshino/softcam.git $source
    if ($LASTEXITCODE) { throw 'Could not download Softcam.' }
}
git -C $source checkout --quiet --detach $revision
if ($LASTEXITCODE) { throw 'Could not check out the pinned Softcam revision.' }

# Give our filter its own COM class, mutex and frame buffer. Leave other Softcam installations alone.
foreach ($file in 'softcam\softcam.cpp','softcamcore\FrameBuffer.cpp','softcamcore\DShowSoftcam.cpp') {
    $path = "$source\src\$file"
    $cpp = [IO.File]::ReadAllText($path).Replace('DirectShow Softcam', 'SnJakEye Camera')
    $cpp = $cpp.Replace('AEF3B972-5FA5-4647-9571-358EB472BC9E', '6CD7C004-BCAF-414D-B5B1-00C3E7E1848B')
    $cpp = $cpp.Replace('0xaef3b972, 0x5fa5, 0x4647, 0x95, 0x71, 0x35, 0x8e, 0xb4, 0x72, 0xbc, 0x9e',
                        '0x6cd7c004, 0xbcaf, 0x414d, 0xb5, 0xb1, 0x00, 0xc3, 0xe7, 0xe1, 0x84, 0x8b')
    if ([IO.File]::ReadAllText($path) -ne $cpp) { [IO.File]::WriteAllText($path, $cpp) }
}

# Link the runtime into both filters. The consuming process may not have a VC++ runtime.
foreach ($file in Get-ChildItem "$source\src\*\*.vcxproj" -Exclude '*_vs2019*') {
    $project = [IO.File]::ReadAllText($file.FullName)
    if (!$project.Contains('<RuntimeLibrary>MultiThreaded</RuntimeLibrary>')) {
        $project = $project.Replace('<ClCompile>', '<ClCompile><RuntimeLibrary>MultiThreaded</RuntimeLibrary>')
        [IO.File]::WriteAllText($file.FullName, $project.Replace(';msvcrt.lib;', ';'))
    }
}

foreach ($platform in 'x64','Win32') {
    & $msbuild "$source\softcam.sln" /t:softcam /m /nologo /v:minimal /p:Configuration=Release /p:Platform=$platform /p:PostBuildEventUseInBuild=false
    if ($LASTEXITCODE) { throw "Softcam build failed for $platform." }
    $out = New-Item -ItemType Directory -Force "$root\.build\camera\$platform"
    Copy-Item "$source\$platform\Release\softcam.dll" "$out\SnJakEyeCamera.dll"
}
Copy-Item "$source\LICENSE" "$root\.build\camera\Softcam-LICENSE.txt"
