param([ValidateSet('debug','release')][string]$Variant = 'debug')
$ErrorActionPreference = 'Stop'
$folder = Join-Path $PSScriptRoot "../app/build/intermediates/packaged_manifests/$Variant"
$path = Get-ChildItem -LiteralPath $folder -Recurse -Filter AndroidManifest.xml |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (!$path) { throw "Build $Variant before checking its manifest." }
[xml]$doc = Get-Content -LiteralPath $path.FullName -Raw
$android = 'http://schemas.android.com/apk/res/android'
$app = $doc.manifest.application
if ($app.GetAttribute('allowBackup', $android) -ne 'false') { throw 'Backup is enabled' }
foreach ($permission in $doc.SelectNodes('/manifest/uses-permission | /manifest/uses-permission-sdk-23')) {
    $name = $permission.GetAttribute('name', $android)
    if ($name -in 'android.permission.INTERNET','android.permission.ACCESS_NETWORK_STATE') {
        throw "Unexpected permission $name"
    }
}
$exported = @()
foreach ($component in $app.SelectNodes('activity|activity-alias|service|provider|receiver')) {
    $name = $component.GetAttribute('name', $android)
    if ($component.GetAttribute('exported',$android) -eq 'true') { $exported += $name }
}
$guard = 'com.omkar.latchgate.DoomscrollAccessibilityService'
$service = $app.SelectNodes('service') | Where-Object { $_.GetAttribute('name',$android) -eq $guard }
if (!$service -or $service.GetAttribute('permission',$android) -ne 'android.permission.BIND_ACCESSIBILITY_SERVICE') { throw 'Guard permission missing' }
if ($exported.Count -ne 2 -or $exported -notcontains 'com.omkar.latchgate.MainActivity' -or $exported -notcontains $guard) {
    throw "Unexpected exported components $exported"
}
Write-Output "Verified $Variant manifest. Backups disabled, no network permissions, only MainActivity and system-bound guard exported."
