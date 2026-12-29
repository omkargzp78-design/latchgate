param([ValidateSet('beta','rc','stable','patch','minor','major')][string]$Bump='beta', [switch]$Apply)
$ErrorActionPreference = 'Stop'
$file = Join-Path $PSScriptRoot '../app/build.gradle.kts'
$source = Get-Content $file -Raw
$version = [regex]::Match($source, 'versionName = "(\d+)\.(\d+)\.(\d+)(?:-(beta|rc)\.(\d+))?"')
$code = [regex]::Match($source, 'versionCode = (\d+)')
if (!$version.Success -or !$code.Success) { throw 'Unrecognized Gradle version' }
$major,$minor,$patch = 1..3 | ForEach-Object { [int]$version.Groups[$_].Value }
$channel = $version.Groups[4].Value
$preNum = if ($version.Groups[5].Success) { [int]$version.Groups[5].Value } else { 0 }
switch ($Bump) {
    beta {
        if (!$channel) { $patch++; $preNum = 0 }
        $channel = 'beta'; $preNum++
    }
    rc {
        if ($channel -eq 'rc') { $preNum++ }
        else { if (!$channel) { $patch++ }; $channel = 'rc'; $preNum = 1 }
    }
    stable { if (!$channel) { throw 'Already stable' }; $channel = ''; $preNum = 0 }
    patch { $patch++; $channel = ''; $preNum = 0 }
    minor { $minor++; $patch=0; $channel = ''; $preNum = 0 }
    major { $major++; $minor=0; $patch=0; $channel = ''; $preNum = 0 }
}
$name = "$major.$minor.$patch"
if ($channel) { $name += "-$channel.$preNum" }
$next = 1 + [int]$code.Groups[1].Value
Write-Output "v$name (Android version code $next)"
if ($Apply) {
    if (git tag --list "v$name") { throw 'This version is already tagged' }
    if ($LASTEXITCODE) { throw 'Unable to check Git tags' }
    $updated=$source.Replace($version.Value, 'versionName = "' + $name + '"').Replace($code.Value,"versionCode = $next")
    [IO.File]::WriteAllText($file,$updated,[Text.UTF8Encoding]::new($false))
}
