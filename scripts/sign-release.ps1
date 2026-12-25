param(
    [Parameter(Mandatory = $true)]
    [string]$Keystore,
    [string]$Alias = "tingke-release",
    [string]$PasswordFile = "",
    [string]$InputApk = "app/build/outputs/apk/release/app-release-unsigned.apk",
    [string]$OutputApk = "dist/HEARt-release.apk"
)

$ErrorActionPreference = "Stop"

# This helper never accepts or prints a password on the command line. Either set
# TINGKE_KEYSTORE_PASSWORD in the current process, or pass a password-file path
# outside the repository.
$envName = "TINGKE_KEYSTORE_PASSWORD"
if (-not $env:TINGKE_KEYSTORE_PASSWORD) {
    if (-not $PasswordFile) {
        throw "Set $envName or pass -PasswordFile. Do not put the password in source control."
    }
    if (-not (Test-Path -LiteralPath $PasswordFile -PathType Leaf)) {
        throw "Password file not found: $PasswordFile"
    }
    $env:TINGKE_KEYSTORE_PASSWORD = (Get-Content -Raw -LiteralPath $PasswordFile).Trim()
}
if (-not (Test-Path -LiteralPath $Keystore -PathType Leaf)) {
    throw "Keystore not found: $Keystore"
}
if (-not (Test-Path -LiteralPath $InputApk -PathType Leaf)) {
    throw "Unsigned release APK not found: $InputApk. Run .\gradlew.bat assembleRelease first."
}
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } elseif ($env:ANDROID_SDK_ROOT) { $env:ANDROID_SDK_ROOT } else { "" }
if (-not $sdk) {
    throw "ANDROID_HOME or ANDROID_SDK_ROOT must point to an Android SDK."
}
$buildTools = Get-ChildItem -LiteralPath (Join-Path $sdk "build-tools") -Directory |
    Where-Object {
        (Test-Path -LiteralPath (Join-Path $_.FullName "zipalign.exe")) -and
        (Test-Path -LiteralPath (Join-Path $_.FullName "apksigner.bat"))
    } |
    Sort-Object { [version]$_.Name } -Descending |
    Select-Object -First 1
if (-not $buildTools) {
    throw "No Android build-tools with zipalign and apksigner were found under $sdk\build-tools."
}

$outFull = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($OutputApk)
$outDir = Split-Path -Parent $outFull
if (-not (Test-Path -LiteralPath $outDir)) {
    New-Item -ItemType Directory -Path $outDir -Force | Out-Null
}
if (Test-Path -LiteralPath $outFull) {
    throw "Refusing to overwrite existing release: $outFull"
}
$aligned = "$outFull.zipalign.tmp"
try {
    & (Join-Path $buildTools.FullName "zipalign.exe") -p -f 4 $InputApk $aligned
    if ($LASTEXITCODE -ne 0) { throw "zipalign failed with exit code $LASTEXITCODE" }
    & (Join-Path $buildTools.FullName "apksigner.bat") sign `
        --ks $Keystore --ks-type PKCS12 --ks-key-alias $Alias `
        --ks-pass "env:$envName" --key-pass "env:$envName" `
        --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true `
        --out $outFull $aligned
    if ($LASTEXITCODE -ne 0) {
        if (Test-Path -LiteralPath $outFull) { Remove-Item -LiteralPath $outFull -Force }
        throw "apksigner sign failed with exit code $LASTEXITCODE"
    }
    & (Join-Path $buildTools.FullName "apksigner.bat") verify --verbose --print-certs $outFull
    if ($LASTEXITCODE -ne 0) { throw "apksigner verification failed" }
    & (Join-Path $buildTools.FullName "zipalign.exe") -c -v 4 $outFull | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "zipalign verification failed" }
    $hash = (Get-FileHash -LiteralPath $outFull -Algorithm SHA256).Hash
    Write-Host "Signed release: $outFull"
    Write-Host "SHA-256: $hash"
} finally {
    if (Test-Path -LiteralPath $aligned) { Remove-Item -LiteralPath $aligned -Force }
    Remove-Item Env:TINGKE_KEYSTORE_PASSWORD -ErrorAction SilentlyContinue
}
