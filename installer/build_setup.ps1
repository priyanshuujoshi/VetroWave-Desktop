param(
    [string]$Version = "2.0.9",
    [string]$OutFile = "$PSScriptRoot\..\desktop\build\VetroWave-Desktop-v2.0.9-win-x64-setup.exe",
    [string]$MsiOutFile = "$PSScriptRoot\..\desktop\build\VetroWave-Desktop-v2.0.9-win-x64.msi",
    [switch]$SkipMsi
)

$csc = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe'
$wpf = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319\WPF'
$res = "$PSScriptRoot\..\desktop\src\main\resources"
$wix = "$PSScriptRoot\..\build\wix311"

New-Item -ItemType Directory -Force -Path (Split-Path -Parent $OutFile) | Out-Null

& $csc /nologo /target:winexe /optimize+ /platform:x64 /out:$OutFile `
  "/win32icon:$res\vetrowave.ico" `
  "/resource:$res\vetrowave.ico,vetrowave.ico" `
  "/resource:$res\logo_minimal.png,logo_minimal.png" `
  "/r:$wpf\PresentationFramework.dll" `
  "/r:$wpf\PresentationCore.dll" `
  "/r:$wpf\WindowsBase.dll" `
  /r:System.Xaml.dll `
  /r:System.Windows.Forms.dll `
  /r:System.IO.Compression.dll `
  /r:System.IO.Compression.FileSystem.dll `
  /r:Microsoft.CSharp.dll `
  "$PSScriptRoot\VetroWaveSetup.cs"

if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

if (-not $SkipMsi -and (Test-Path "$wix\candle.exe")) {
    New-Item -ItemType Directory -Force -Path (Split-Path -Parent $MsiOutFile) | Out-Null
    $wixObj = "$PSScriptRoot\VetroWave.wixobj"
    & "$wix\candle.exe" -nologo -arch x64 `
      "-dSetupExePath=$OutFile" `
      "-dIconPath=$res\vetrowave.ico" `
      "-dDialogBmp=$PSScriptRoot\wix_dialog.bmp" `
      "-dBannerBmp=$PSScriptRoot\wix_banner.bmp" `
      -out $wixObj "$PSScriptRoot\VetroWave.wxs"
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    & "$wix\light.exe" -nologo -sval -out $MsiOutFile $wixObj
    $lightExit = $LASTEXITCODE
    Remove-Item $wixObj -ErrorAction SilentlyContinue
    Remove-Item ([System.IO.Path]::ChangeExtension($MsiOutFile, '.wixpdb')) -ErrorAction SilentlyContinue
    if ($lightExit -ne 0) { exit $lightExit }
}

Get-Item $OutFile | Select-Object Name, Length
if (Test-Path $MsiOutFile) { Get-Item $MsiOutFile | Select-Object Name, Length }
