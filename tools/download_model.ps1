# Downloads the EfficientDet-Lite0 detector used by Volumetra into app/src/main/assets/models/.
#
# Model:   MediaPipe EfficientDet-Lite0, int8, 320x320 input, COCO (90 label slots), 4,602,795 bytes.
# Source:  https://huggingface.co/litert-community/MediaPipe-ObjectDetector-EfficientDet-Lite0
#          (linked from https://developers.google.com/edge/mediapipe/solutions/vision/object_detector)
# License: Apache-2.0 (model card metadata, checked 2026-12-03).
# Not Ultralytics, not AGPL.
#
# Run from the Gradle root:  pwsh tools/download_model.ps1
# Only run it after accepting the license above.

$ErrorActionPreference = "Stop"
$url = "https://huggingface.co/litert-community/MediaPipe-ObjectDetector-EfficientDet-Lite0/resolve/main/efficientdet_lite0_int8.tflite"
$expectedBytes = 4602795
$dest = Join-Path $PSScriptRoot "..\app\src\main\assets\models\efficientdet_lite0.tflite"

Write-Host "Model:   EfficientDet-Lite0 int8 (MediaPipe / LiteRT community)"
Write-Host "License: Apache-2.0  -> https://huggingface.co/litert-community/MediaPipe-ObjectDetector-EfficientDet-Lite0"
Write-Host "From:    $url"

New-Item -ItemType Directory -Force -Path (Split-Path $dest) | Out-Null
$tmp = "$dest.part"
Invoke-WebRequest -Uri $url -OutFile $tmp -UseBasicParsing
$size = (Get-Item $tmp).Length
if ($size -ne $expectedBytes) {
    Remove-Item $tmp
    throw "Unexpected size $size (expected $expectedBytes). Aborting."
}
Move-Item -Force $tmp $dest
$hash = (Get-FileHash $dest -Algorithm SHA256).Hash
Write-Host "Saved $dest ($size bytes)"
Write-Host "SHA-256 $hash  <- record it in README.md (Model licenses table)"
