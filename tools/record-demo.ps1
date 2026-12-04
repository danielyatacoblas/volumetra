<#
.SYNOPSIS
  Records the demo video and GIF from the release build on a connected emulator or phone.

.DESCRIPTION
  Installs the release APK, opens the demo route (synthetic parcel, seeded history),
  records the screen with `adb shell screenrecord` and converts it with ffmpeg to
  docs/demo.mp4 (H.264, < 10 MB) and docs/demo.gif (< 8 MB).
  On a shared emulator, take the lock file first so other users do not interfere.

.EXAMPLE
  pwsh tools/record-demo.ps1 -Apk app-release.apk -Seconds 45
#>
param(
    [Parameter(Mandatory = $true)][string]$Apk,
    [string]$Device = "emulator-5554",
    [int]$Seconds = 45,
    [string]$Lock = "$HOME/.emulator-lock"
)
$ErrorActionPreference = "Stop"
$pkg = "io.github.danielyatacoblas.volumetra"
$root = Split-Path $PSScriptRoot -Parent

while (Test-Path $Lock) { Write-Host "Emulator busy ($(Get-Content $Lock)); waiting..."; Start-Sleep 30 }
Set-Content $Lock "volumetra-record-demo"
try {
    adb -s $Device install -r $Apk | Out-Null
    adb -s $Device shell am force-stop $pkg
    adb -s $Device shell am start -n "$pkg/.MainActivity" --es route demo | Out-Null
    Start-Sleep 3
    adb -s $Device shell screenrecord --time-limit $Seconds --bit-rate 6000000 /sdcard/volumetra-demo.mp4
    adb -s $Device pull /sdcard/volumetra-demo.mp4 "$env:TEMP/volumetra-demo-raw.mp4" | Out-Null
    adb -s $Device shell rm /sdcard/volumetra-demo.mp4
} finally {
    Remove-Item $Lock -ErrorAction SilentlyContinue
}

ffmpeg -y -loglevel error -i "$env:TEMP/volumetra-demo-raw.mp4" -vf "scale=720:-2" -c:v libx264 -crf 28 -preset slow -movflags +faststart -an "$root/docs/demo.mp4"
ffmpeg -y -loglevel error -i "$env:TEMP/volumetra-demo-raw.mp4" -vf "fps=8,scale=320:-1:flags=lanczos,split[a][b];[a]palettegen[p];[b][p]paletteuse" "$root/docs/demo.gif"
Get-Item "$root/docs/demo.mp4", "$root/docs/demo.gif" | ForEach-Object { "{0}  {1:N1} MB" -f $_.Name, ($_.Length / 1MB) }
