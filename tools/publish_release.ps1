<#
.SYNOPSIS
    Publish a CC Buddy GitHub release to stewart-lhc/clash-timers with both
    CCBuddy-<Version>.apk and the canonical CCBuddy-latest.apk.
#>
param(
    [Parameter(Mandatory = $true)]
    [string]$Version,

    [string]$Title = "",

    [string]$NotesFile = "",

    [string]$Notes = "",

    [switch]$Build,

    [switch]$DeploySite
)

$ErrorActionPreference = "Stop"
$Repo = "stewart-lhc/clash-timers"
$Root = Split-Path -Parent $PSScriptRoot
$Tag = if ($Version.StartsWith("v")) { $Version } else { "v$Version" }
$CleanVersion = $Version.TrimStart("v")

if ($Build) {
    Write-Host "Running .\gradlew.bat archiveRelease..." -ForegroundColor Cyan
    Push-Location $Root
    try {
        .\gradlew.bat archiveRelease
        if ($LASTEXITCODE -ne 0) { throw "archiveRelease failed with exit code $LASTEXITCODE" }
    } finally {
        Pop-Location
    }
}

$VersionedApk = Join-Path $Root "CCBuddy-$CleanVersion.apk"
$LatestApk = Join-Path $Root "CCBuddy-latest.apk"

if (-not (Test-Path $VersionedApk)) {
    throw "Missing versioned APK: $VersionedApk. Run .\gradlew.bat archiveRelease first or pass -Build."
}

Copy-Item $VersionedApk $LatestApk -Force

$VersionedHash = (Get-FileHash $VersionedApk -Algorithm SHA256).Hash
$LatestHash = (Get-FileHash $LatestApk -Algorithm SHA256).Hash
if ($VersionedHash -ne $LatestHash) {
    throw "SHA-256 mismatch between $VersionedApk and $LatestApk"
}

$ByteSize = (Get-Item $VersionedApk).Length
Write-Host "APK: CCBuddy-$CleanVersion.apk & CCBuddy-latest.apk" -ForegroundColor Green
Write-Host "Bytes: $ByteSize"
Write-Host "SHA-256: $VersionedHash"

$ReleaseTitle = if ([string]::IsNullOrWhiteSpace($Title)) { $Tag } else { $Title }

# Check if release already exists
$exists = $false
try {
    gh release view $Tag -R $Repo --json tagName | Out-Null
    if ($LASTEXITCODE -eq 0) { $exists = $true }
} catch {
    $exists = $false
}

if ($exists) {
    Write-Host "Release $Tag exists on $Repo; uploading both APKs with --clobber..." -ForegroundColor Yellow
    gh release upload $Tag $VersionedApk $LatestApk -R $Repo --clobber
    if ($LASTEXITCODE -ne 0) { throw "gh release upload failed" }
} else {
    $argsList = @("release", "create", $Tag, $VersionedApk, $LatestApk, "-R", $Repo, "--title", $ReleaseTitle, "--latest")
    if ($NotesFile) {
        $argsList += @("--notes-file", $NotesFile)
    } elseif ($Notes) {
        $argsList += @("--notes", $Notes)
    } else {
        $argsList += @("--notes", "CC Buddy $Tag`n`nSHA-256: ``$VersionedHash``")
    }
    Write-Host "Creating release $Tag on $Repo..." -ForegroundColor Cyan
    & gh @argsList
    if ($LASTEXITCODE -ne 0) { throw "gh release create failed" }
}

Write-Host "Canonical download URL: https://github.com/$Repo/releases/latest/download/CCBuddy-latest.apk" -ForegroundColor Green

if ($DeploySite) {
    Write-Host "Deploying landing page (site/)..." -ForegroundColor Cyan
    Push-Location (Join-Path $Root "site")
    try {
        npm run deploy
        if ($LASTEXITCODE -ne 0) { throw "site deploy failed" }
    } finally {
        Pop-Location
    }
} else {
    Write-Host "Reminder: Update site/public/data/changelog.json and run 'cd site; npm run deploy' to publish changelog updates." -ForegroundColor Yellow
}
