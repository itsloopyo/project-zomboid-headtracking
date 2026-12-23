#!/usr/bin/env pwsh
#Requires -Version 5.1
# Runs promote.ps1 with a stand-in for gh that answers from lists and records what it starts.
# Reaches no network. Usage: pixi run test-promote

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$script:Failures = 0
$script:Checks = 0
$global:PromoteTestGithub = $null

function gh {
    $global:LASTEXITCODE = 0
    $said = $args -join ' '
    if ($said -match '^api .*matching-refs') { return $global:PromoteTestGithub.Tags | ForEach-Object { "refs/tags/$_" } }
    if ($said -match '^api .*/releases') { return $global:PromoteTestGithub.Releases | ForEach-Object { $_ | ConvertTo-Json -Compress } }
    if ($said -match '^run list .*--workflow (\w+)\.yml') { return ConvertTo-Json -Compress -InputObject @($global:PromoteTestGithub.Runs | Where-Object { $_.displayTitle -like "$($Matches[1]) *" }) }
    if ($said -match '^workflow run promote\.yml .*--ref (\S+)$') {
        $global:PromoteTestGithub.Started += $Matches[1]
        $global:PromoteTestGithub.Runs = @(New-Run 99 "Promote $($Matches[1])" 'queued') + $global:PromoteTestGithub.Runs
        return
    }
    if ($said -match '^run watch (\d+)') { $global:PromoteTestGithub.Watched += $Matches[1]; return }
    throw "gh was asked for something this test does not know: $said"
}
function Start-Sleep { }

function New-Run([int]$Id, [string]$Title, [string]$Status, [string]$Conclusion = '') {
    return [pscustomobject]@{ databaseId = $Id; displayTitle = $Title; status = $Status; conclusion = $Conclusion }
}

# $Released and $Tried are versions; $Tags defaults to those of both.
function Check {
    param([string]$Name, [string[]]$Released, [string[]]$Tried = @(), [string[]]$Tags, [object[]]$Runs = @(), [string]$Ask, [string]$Starts, [string]$Watches, [string]$Refuses)

    $releases = @($Released | ForEach-Object { @{ tag = "v$_"; prerelease = $false } }) + @($Tried | ForEach-Object { @{ tag = "v$_"; prerelease = $true } }) + @(@{ tag = 'dev'; prerelease = $true })
    if (-not $Tags) { $Tags = @($Released) + @($Tried) }
    $global:PromoteTestGithub = @{ Releases = $releases; Tags = @($Tags | ForEach-Object { "v$_" }); Runs = $Runs; Started = @(); Watched = @() }
    $why = ''
    try { & (Join-Path $PSScriptRoot 'promote.ps1') -Version $Ask 6>$null | Out-Null } catch { $why = $_.Exception.Message }

    $right = if ($Refuses) { $why -match $Refuses } else { -not $why }
    $right = $right -and ($global:PromoteTestGithub.Started -join ',') -eq $Starts -and ($global:PromoteTestGithub.Watched -join ',') -eq $Watches
    $script:Checks++
    if ($right) { Write-Host "PASS  $Name" -ForegroundColor Green; return }
    Write-Host "FAIL  $Name - started [$($global:PromoteTestGithub.Started)], followed [$($global:PromoteTestGithub.Watched)], said: $why" -ForegroundColor Red
    $script:Failures++
}

Check 'takes the newest pre-release, by number' -Released '0.9.0' -Tried '0.9.1', '0.10.0' -Starts 'v0.10.0' -Watches '99'
Check 'takes the version it is given' -Released '0.9.0' -Tried '0.9.1', '0.10.0' -Ask '0.9.1' -Starts 'v0.9.1' -Watches '99'
Check 'does not fall back to an earlier pre-release while a newer version builds' -Released '0.7.0' -Tried '0.7.1' -Tags '0.7.0', '0.7.1', '0.7.2' -Refuses 'v0\.7\.2 is tagged and has no release yet'
Check 'releases the earlier one when it is named' -Released '0.7.0' -Tried '0.7.1' -Tags '0.7.0', '0.7.1', '0.7.2' -Ask '0.7.1' -Starts 'v0.7.1' -Watches '99'
Check 'refuses when nothing is newer than the latest release' -Released '0.7.2' -Tried '0.7.1' -Refuses 'No pre-release is newer than the latest release, v0\.7\.2'
Check 'refuses a version older than the one players have' -Released '0.7.2' -Tried '0.7.1' -Ask '0.7.1' -Refuses 'older than v0\.7\.2'
Check 'refuses a version with no release' -Released '0.7.0' -Ask '0.7.5' -Refuses 'has no release v0\.7\.5'
Check 'refuses what is no version' -Released '0.7.0' -Ask 'latest' -Refuses 'is not X\.Y\.Z'
Check 'waits for the Release run to finish' -Released '0.7.0' -Tried '0.7.1' -Runs (New-Run 5 'Release v0.7.1' 'in_progress') -Refuses 'still at work on v0\.7\.1'
Check 'follows a promotion already running' -Released '0.7.0' -Tried '0.7.1' -Runs (New-Run 6 'Promote v0.7.1' 'in_progress') -Watches '6'
Check 'does not announce a promoted version again' -Released '0.7.0', '0.7.1' -Ask '0.7.1' -Runs (New-Run 6 'Promote v0.7.1' 'completed' 'success')
Check 'finishes a promotion that failed part way' -Released '0.7.0', '0.7.1' -Ask '0.7.1' -Runs (New-Run 6 'Promote v0.7.1' 'completed' 'failure') -Starts 'v0.7.1' -Watches '99'
Check 'leaves a full release it did not make alone' -Released '0.7.0' -Ask '0.7.0' -Refuses 'no Promote run made it one'

if ($script:Failures -gt 0) {
    Write-Host "$script:Failures of $script:Checks checks failed" -ForegroundColor Red
    exit 1
}
Write-Host "All $script:Checks checks passed" -ForegroundColor Green
