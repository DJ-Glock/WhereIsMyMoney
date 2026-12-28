#requires -Version 5.1
<#
.SYNOPSIS
Signs an unsigned WhereIsMyMoney APK without rebuilding it.
.EXAMPLE
.\sign-release.ps1 .\app-release-unsigned.apk
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory, Position = 0)]
    [string]$Apk,
    [string]$ConfigPath = "$PSScriptRoot\signing.local.psd1",
    [string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $ConfigPath -PathType Leaf)) {
    throw "Copy signing.example.psd1 to '$ConfigPath' and set KeyStore and KeyAlias."
}
$config = Import-PowerShellDataFile -LiteralPath $ConfigPath
if (-not $config.KeyStore -or [string]::IsNullOrWhiteSpace($config.KeyAlias)) {
    throw "Set KeyStore and KeyAlias in '$ConfigPath'."
}
$keyStore = Get-Item -LiteralPath $config.KeyStore
$inputApk = Get-Item -LiteralPath $Apk
if ($inputApk.Extension -ne '.apk' -or $inputApk.PSIsContainer) {
    throw 'Expected an APK file. Extract the APK from the downloaded archive first.'
}

# Use a matching pair of tools from the newest installed stable SDK Build Tools.
$sdk = @($env:ANDROID_HOME, $env:ANDROID_SDK_ROOT, "$env:LOCALAPPDATA\Android\Sdk") |
    Where-Object { $_ -and (Test-Path -LiteralPath "$_\build-tools" -PathType Container) } |
    Select-Object -First 1
if (-not $sdk) {
    throw 'Android SDK not found. Set ANDROID_HOME to the SDK directory.'
}
$tools = Get-ChildItem -LiteralPath "$sdk\build-tools" -Directory |
    Where-Object {
        $_.Name -match '^\d+\.\d+\.\d+$' -and
        (Test-Path -LiteralPath "$($_.FullName)\aapt2.exe") -and
        (Test-Path -LiteralPath "$($_.FullName)\apksigner.bat")
    } |
    Sort-Object { [version]$_.Name } -Descending |
    Select-Object -First 1
if (-not $tools) {
    throw 'Install Android SDK Build Tools with aapt2 and apksigner in Android Studio.'
}
$signer = Join-Path $tools.FullName 'apksigner.bat'
$badging = & "$($tools.FullName)\aapt2.exe" dump badging $inputApk.FullName
if ($LASTEXITCODE -ne 0) { throw 'Cannot read APK metadata.' }
$package = $badging -cmatch '^package: ' | Select-Object -First 1
if ($package -cnotmatch "^package: name='ru\.glockapps\.whereismymoney' " -or
    $badging -match '^application-debuggable') {
    throw 'Expected a non-debuggable ru.glockapps.whereismymoney APK.'
}
if ($package -cnotmatch " versionName='([0-9][0-9A-Za-z._+-]*)'") {
    throw 'Missing or invalid APK versionName.'
}
$version = $Matches[1]
if (-not $OutputDirectory) { $OutputDirectory = $inputApk.DirectoryName }
$directory = (Resolve-Path -LiteralPath $OutputDirectory).ProviderPath
$output = Join-Path $directory "WhereIsMyMoney-$version.apk"
if (Test-Path -LiteralPath $output) { throw "File already exists: $output" }

# Only publish the final filename after verification. Never overwrite another release.
$tempApk = Join-Path $directory "$([guid]::NewGuid()).apk"
try {
    Write-Host "Signing $($inputApk.FullName) as WhereIsMyMoney $version"
    & $signer sign --ks $keyStore.FullName --ks-key-alias $config.KeyAlias --v4-signing-enabled false --out $tempApk $inputApk.FullName
    if ($LASTEXITCODE -ne 0) { throw 'APK signing failed.' }

    & $signer verify --verbose --print-certs $tempApk
    if ($LASTEXITCODE -ne 0) { throw 'APK signature verification failed.' }
    $digest = (Get-FileHash -LiteralPath $tempApk -Algorithm SHA256).Hash
    [System.IO.File]::Move($tempApk, $output)
    Write-Host "Signed APK: $output"
    Write-Host "APK SHA-256: $digest"
} finally {
    if (Test-Path -LiteralPath $tempApk) { Remove-Item -LiteralPath $tempApk }
}
