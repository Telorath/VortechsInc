$ErrorActionPreference = 'Stop'
$destination = Join-Path $PSScriptRoot '..\.local-mods'
New-Item -ItemType Directory -Force -Path $destination | Out-Null
foreach ($project in @('mekanism', 'mekanism-generators')) {
    $releases = Invoke-RestMethod "https://api.modrinth.com/v2/project/$project/version?game_versions=%5B%221.21.1%22%5D&loaders=%5B%22neoforge%22%5D"
    $release = @($releases | Where-Object version_number -eq '10.7.19.85')
    if ($release.Count -ne 1) { throw "Expected one pinned release for $project" }
    $file = @($release[0].files | Where-Object primary)[0]
    $target = Join-Path $destination $file.filename
    Invoke-WebRequest $file.url -OutFile $target
    if ((Get-FileHash -LiteralPath $target -Algorithm SHA512).Hash.ToLowerInvariant() -ne $file.hashes.sha512) {
        throw "SHA512 mismatch for $target"
    }
    Write-Output "Verified $($file.filename)"
}
