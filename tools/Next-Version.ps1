param([ValidateSet('beta','stable','patch','minor','major')][string]$Bump='beta', [switch]$Apply)
$ErrorActionPreference = 'Stop'
$file = Join-Path $PSScriptRoot '../app/build.gradle.kts'
$source = Get-Content $file -Raw
$version = [regex]::Match($source, 'versionName = "(\d+)\.(\d+)\.(\d+)(?:-beta\.(\d+))?"')
$code = [regex]::Match($source, 'versionCode = (\d+)')
if (!$version.Success -or !$code.Success) { throw 'Unrecognized Gradle version' }
$major,$minor,$patch,$beta = 1..4 | ForEach-Object { [int]$version.Groups[$_].Value }
switch ($Bump) {
    beta { if (!$beta) { $patch++ }; $beta++ }
    stable { if (!$beta) { throw 'Already stable' }; $beta=0 }
    patch { $patch++; $beta=0 }
    minor { $minor++; $patch=0; $beta=0 }
    major { $major++; $minor=0; $patch=0; $beta=0 }
}
$name = "$major.$minor.$patch"
if ($beta) { $name += "-beta.$beta" }
$next = 1 + [int]$code.Groups[1].Value
Write-Output "v$name (Android version code $next)"
if ($Apply) {
    if (git tag --list "v$name") { throw 'This version is already tagged' }
    if ($LASTEXITCODE) { throw 'Unable to check Git tags' }
    $updated=$source.Replace($version.Value, 'versionName = "' + $name + '"').Replace($code.Value,"versionCode = $next")
    [IO.File]::WriteAllText($file,$updated,[Text.UTF8Encoding]::new($false))
}
