param(
    [string]$Version = "2.0.2",
    [string]$OutFile = "$PSScriptRoot\..\desktop\build\VetroWave-Desktop-v2.0.2-win-x64-setup.exe"
)

$csc = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319\csc.exe'
$wpf = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319\WPF'
$res = "$PSScriptRoot\..\desktop\src\main\resources"

New-Item -ItemType Directory -Force -Path (Split-Path -Parent $OutFile) | Out-Null

& $csc /nologo /target:winexe /optimize+ /platform:x64 /out:$OutFile `
  "/win32icon:$res\vetrowave.ico" `
  "/resource:$res\vetrowave.ico,vetrowave.ico" `
  "/resource:$res\logo_og.png,logo_og.png" `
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
Get-Item $OutFile | Select-Object Name, Length
