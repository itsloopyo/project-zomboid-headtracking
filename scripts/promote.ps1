#!/usr/bin/env pwsh
#Requires -Version 5.1
# Releases a version that testers have tried.
# Usage: pixi run promote [X.Y.Z]
#
# `pixi run major`, `minor` and `patch` publish a pre-release. This starts the Promote workflow
# (.github/workflows/promote.yml) on its tag and follows it to the end. The same build becomes the
# latest release, the Headstart catalog and Lopari give it to every player, and Discord is told.
# With no version it takes the newest pre-release that is newer than the latest release.

[CmdletBinding()]
param(
    [Parameter(Position=0)]
    [string]$Version
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$repo = 'itsloopyo/project-zomboid-headtracking'
$runsPage = "https://github.com/$repo/actions/workflows/promote.yml"

if (-not (Get-Command gh -ErrorAction SilentlyContinue)) { throw 'gh (GitHub CLI) not found on PATH.' }
if ($Version -and $Version -notmatch '^v?\d+\.\d+\.\d+$') { throw "'$Version' is not X.Y.Z. Usage: pixi run promote [X.Y.Z]" }

$releases = gh api --paginate "repos/$repo/releases" --jq '.[] | select(.draft | not) | {tag: .tag_name, prerelease}' | ForEach-Object { $_ | ConvertFrom-Json }
if ($LASTEXITCODE -ne 0) { throw "Listing the releases of $repo failed." }
$releases = @($releases | Where-Object { $_.tag -match '^v\d+\.\d+\.\d+$' } | Sort-Object { [version]$_.tag.Substring(1) })
$latest = $releases | Where-Object { -not $_.prerelease } | Select-Object -Last 1

if ($Version) {
    $tag = 'v' + $Version.TrimStart('v')
    $release = $releases | Where-Object { $_.tag -eq $tag }
    if (-not $release) { throw "$repo has no release $tag. Its Release workflow publishes one once the tag is pushed: https://github.com/$repo/actions/workflows/release.yml" }
} else {
    $release = $releases | Where-Object { $_.prerelease -and (-not $latest -or [version]$_.tag.Substring(1) -gt [version]$latest.tag.Substring(1)) } | Select-Object -Last 1
    if (-not $release) { throw "No pre-release is newer than the latest release$(if ($latest) { ", $($latest.tag)" }). Make one with pixi run patch, minor or major. To finish a promotion that failed part way, name its version." }
    $tag = $release.tag

    # A version tagged after it is still building, or its build failed. The one before it is
    # then most likely the one testers turned down.
    $newest = gh api "repos/$repo/git/matching-refs/tags/v" --paginate --jq '.[].ref' | ForEach-Object { $_ -replace '^refs/tags/', '' } |
        Where-Object { $_ -match '^v\d+\.\d+\.\d+$' } | Sort-Object { [version]$_.Substring(1) } | Select-Object -Last 1
    if ($LASTEXITCODE -ne 0) { throw "Listing the tags of $repo failed." }
    if ([version]$newest.Substring(1) -gt [version]$tag.Substring(1)) {
        throw "$newest is tagged and has no release yet, so $tag was not promoted. See https://github.com/$repo/actions/workflows/release.yml. To release $tag anyway, run pixi run promote $($tag.Substring(1))."
    }
}
if ($latest -and [version]$latest.tag.Substring(1) -gt [version]$tag.Substring(1)) { throw "$tag is older than $($latest.tag), which players already have." }

# The runs of a workflow for this version, newest first. Both workflows name theirs "<Name> <tag>".
function Get-Runs([string]$Name) {
    $runs = gh run list --repo $repo --workflow "$($Name.ToLowerInvariant()).yml" --limit 50 --json databaseId,displayTitle,status,conclusion | ConvertFrom-Json
    if ($LASTEXITCODE -ne 0) { throw "Could not list the $Name workflow's runs." }
    return @($runs | Where-Object { $_.displayTitle -eq "$Name $tag" })
}

# Its last step waits for the catalog to list the version for testers, which promoting it ends.
$building = Get-Runs 'Release' | Where-Object { $_.status -ne 'completed' } | Select-Object -First 1
if ($building) { throw "The Release workflow is still at work on ${tag}: https://github.com/$repo/actions/runs/$($building.databaseId). Promote it once that has finished." }

# A run that succeeded has announced the version, and another would announce it again.
$runs = @(Get-Runs 'Promote')
$done = @($runs | Where-Object { $_.conclusion -eq 'success' })
if (-not $release.prerelease -and $done.Count -gt 0) {
    Write-Host "$tag is already released: https://github.com/$repo/releases/tag/$tag" -ForegroundColor Green
    return
}
if (-not $release.prerelease -and $runs.Count -eq 0) { throw "$tag is a full release already and no Promote run made it one. If it was changed by hand on GitHub, this has the catalog list it and announces it: gh workflow run promote.yml --repo $repo --ref $tag" }

$run = $runs | Where-Object { $_.status -ne 'completed' } | Select-Object -First 1
if ($run) {
    Write-Host "$tag is being promoted already. Following that run." -ForegroundColor Cyan
} else {
    Write-Host "Promoting $tag$(if ($latest) { " over $($latest.tag)" })..." -ForegroundColor Cyan
    $before = @($runs | ForEach-Object { $_.databaseId })
    gh workflow run promote.yml --repo $repo --ref $tag
    if ($LASTEXITCODE -ne 0) { throw 'Could not start the Promote workflow.' }
    for ($i = 0; $i -lt 30 -and -not $run; $i++) {
        Start-Sleep -Seconds 2
        $run = Get-Runs 'Promote' | Where-Object { $before -notcontains $_.databaseId } | Select-Object -First 1
    }
    if (-not $run) { throw "The Promote run for $tag did not appear within a minute: see $runsPage" }
}

gh run watch $run.databaseId --repo $repo --exit-status
if ($LASTEXITCODE -ne 0) { throw "Following the Promote run for $tag ended with an error. Its page says whether the run or the connection failed: https://github.com/$repo/actions/runs/$($run.databaseId). Once what it names is fixed, run pixi run promote $($tag.Substring(1)) again. The run uses the workflow as it was at $tag, so a fault in the workflow itself needs a new version." }
Write-Host "$tag is released: https://github.com/$repo/releases/tag/$tag" -ForegroundColor Green
