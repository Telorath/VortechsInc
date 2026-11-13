param(
    [ValidatePattern('^[a-zA-Z0-9._-]+$')][string]$Label = 'preview',
    [switch]$Verify,
    [switch]$Integration
)
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    $status = git status --porcelain
    if ($LASTEXITCODE -ne 0) { throw 'Cannot read Git status' }
    if ($status) { throw 'Commit source changes before creating a traceable preview build.' }
    $commit = git rev-parse HEAD
    $shortCommit = git rev-parse --short HEAD
    $tasks = @('build', '--console=plain')
    if ($Verify -or $Integration) { $tasks += 'runGameTestServer' }
    if ($Integration) { $tasks += '-Pintegration' }
    & .\gradlew.bat @tasks
    if ($LASTEXITCODE -ne 0) { throw 'Build or verification failed; no preview archived.' }

    $versionLine = Get-Content gradle.properties | Where-Object { $_ -match '^mod_version=' }
    $version = ($versionLine -split '=', 2)[1]
    $stamp = [DateTime]::UtcNow.ToString('yyyyMMdd-HHmmss-fff')
    $name = "vortechsinc-$version-$Label-$shortCommit-$stamp"
    $destination = Join-Path 'artifacts' $name
    if (Test-Path -LiteralPath $destination) { throw 'Preview destination already exists.' }
    New-Item -ItemType Directory -Path $destination -Force | Out-Null
    $jar = Join-Path $destination "$name.jar"
    Copy-Item -LiteralPath "build/libs/vortechsinc-$version.jar" -Destination $jar
    $checksum = (Get-FileHash -LiteralPath $jar -Algorithm SHA256).Hash.ToLowerInvariant()
    "$checksum  $name.jar" | Set-Content -LiteralPath "$jar.sha256" -Encoding ascii
    $metadata = [ordered]@{
        label = $Label; version = $version; commit = $commit; builtAtUtc = [DateTime]::UtcNow.ToString('o')
        minecraft = '1.21.1'; neoforge = '21.1.265'; sha256 = $checksum
        gameTestsRun = [bool]($Verify -or $Integration); integrationTestsRun = [bool]$Integration
        humanPlaytest = 'Pending; see VERIFICATION.md'
    }
    $metadata | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $destination 'build.json') -Encoding utf8
    Copy-Item -LiteralPath README.md -Destination $destination
    Copy-Item -LiteralPath docs/VERIFICATION.md -Destination $destination
    git archive --format=zip --output="$destination/source.zip" HEAD
    if ($LASTEXITCODE -ne 0) { throw 'Source snapshot failed.' }
    Write-Output "Archived preview: $((Resolve-Path $destination).Path)"
} finally {
    Pop-Location
}
