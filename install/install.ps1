# Installs Glubina TV over the network and makes it the home screen.
#   powershell -ExecutionPolicy Bypass -File install\install.ps1 192.168.1.50 download\glubina-tv.apk
#   ... install.ps1 192.168.1.50 -Theme examples\sunset     copy your config, pictures, sounds
#   ... install.ps1 192.168.1.50 -Undo                      bring the previous home screen back
# Needs adb from the Android platform tools and network debugging switched on in the TV.
param([Parameter(Mandatory)][string]$Tv, [string]$Apk, [string]$Theme, [switch]$Undo)
$pkg = 'tv.glubina.home'
$name = "$pkg/.HomeActivity"
$saved = Join-Path $PSScriptRoot 'previous-home.txt'
if ($Tv -notmatch ':') { $Tv = "${Tv}:5555" }

if (-not (Get-Command adb -ErrorAction SilentlyContinue)) { Write-Host 'adb was not found. Install the Android platform tools and add them to PATH.'; exit 1 }
$link = (& adb connect $Tv 2>&1 | Out-String).Trim()
Write-Host $link
if ($link -notmatch 'connected to') { Write-Host "No connection to $Tv. Is network debugging on? Did you allow it on the TV?"; exit 1 }

function Tv([string]$Command) { return ((& adb -s $Tv shell $Command 2>&1 | Out-String).Trim()) }
function Get-HomeName { return ((Tv 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME') -split "`n")[-1].Trim() }
function Set-HomeName([string]$New) { [void](Tv "cmd package set-home-activity --user 0 $New"); Start-Sleep -Seconds 1; return ((Get-HomeName) -eq $New) }

if ($Undo) {
    if (Test-Path $saved) {
        $old = (Get-Content $saved -TotalCount 1).Trim()
        if (-not (Set-HomeName $old)) { Write-Host "Could not switch back to $old, the TV will ask which home screen to use." }
    }
    & adb -s $Tv uninstall $pkg
    [void](Tv 'input keyevent KEYCODE_HOME')
    Write-Host 'Glubina TV is removed.'
    exit 0
}

if ($Theme) {
    if (-not (Test-Path (Join-Path $Theme 'config.json'))) { Write-Host "Note: there is no config.json in $Theme, the menu stays as it is." }
    [void](Tv "mkdir -p /sdcard/Android/data/$pkg/files")
    & adb -s $Tv push "$Theme/." "/sdcard/Android/data/$pkg/files/"
    if ($LASTEXITCODE -ne 0) { exit 1 }
    [void](Tv "am force-stop $pkg")
    [void](Tv 'input keyevent KEYCODE_HOME')
    Write-Host 'Copied. The TV shows the new look now.'
    exit 0
}

if (-not $Apk -or -not (Test-Path $Apk)) { Write-Host "There is no file $Apk"; exit 1 }
$now = Get-HomeName
if ($now -and $now -ne $name -and $now -notlike 'android/*') { Set-Content $saved $now -Encoding ASCII; Write-Host "Your home screen now: $now" }
& adb -s $Tv install -r $Apk
if ($LASTEXITCODE -ne 0) { Write-Host 'The TV did not accept the app. Nothing was changed.'; exit 1 }
[void](Tv "am start -W -n $name")
Start-Sleep -Seconds 4
if (-not (Tv "pidof $pkg")) {
    Write-Host 'The launcher did not start, the home screen was not changed. Last errors:'
    Write-Host (Tv 'logcat -d -b crash -t 40')
    exit 1
}
if (Set-HomeName $name) {
    [void](Tv 'input keyevent KEYCODE_HOME')
    Write-Host "Done. Glubina TV is the home screen now. To go back: install.ps1 $($Tv -replace ':\d+$') -Undo"
} else {
    Write-Host 'Installed, but this TV does not let adb change the home screen. Press Home and choose Glubina TV if the TV asks.'
}
