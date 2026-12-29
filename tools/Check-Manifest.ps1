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
foreach ($tileName in 'com.omkar.latchgate.FocusTileService','com.omkar.latchgate.ShieldsTileService') {
    $tile = $app.SelectNodes('service') | Where-Object { $_.GetAttribute('name',$android) -eq $tileName }
    if (!$tile -or $tile.GetAttribute('permission',$android) -ne 'android.permission.BIND_QUICK_SETTINGS_TILE') { throw "Tile permission missing for $tileName" }
}
foreach ($privateReceiver in 'com.omkar.latchgate.WidgetActionReceiver','com.omkar.latchgate.FocusActionReceiver','com.omkar.latchgate.ReminderActionReceiver') {
    $recv = $app.SelectNodes('receiver') | Where-Object { $_.GetAttribute('name',$android) -eq $privateReceiver }
    if (!$recv -or $recv.GetAttribute('exported',$android) -ne 'false') { throw "$privateReceiver must be non-exported" }
}
$fileProvider = $app.SelectNodes('provider') | Where-Object { $_.GetAttribute('name',$android) -eq 'androidx.core.content.FileProvider' }
if (!$fileProvider -or $fileProvider.GetAttribute('exported',$android) -ne 'false') { throw 'FileProvider must be non-exported' }
$allowedExported = @(
    'com.omkar.latchgate.MainActivity',
    $guard,
    'com.omkar.latchgate.ProgressWidget',
    'com.omkar.latchgate.ChecklistWidget',
    'com.omkar.latchgate.FocusTimerWidget',
    'com.omkar.latchgate.ShieldStatusWidget',
    'com.omkar.latchgate.HabitCalendarWidget',
    'com.omkar.latchgate.PassWalletWidget',
    'com.omkar.latchgate.FocusTileService',
    'com.omkar.latchgate.ShieldsTileService'
)
$unexpected = $exported | Where-Object { $_ -notin $allowedExported }
$missing = $allowedExported | Where-Object { $_ -notin $exported }
if ($unexpected -or $missing) {
    throw "Unexpected exported components: $($exported -join ', ')"
}
Write-Output "Verified $Variant manifest. Backups disabled, no network permissions, action receivers and FileProvider non-exported, only MainActivity, system-bound guard, Quick Settings tiles and 6 widget providers exported."
