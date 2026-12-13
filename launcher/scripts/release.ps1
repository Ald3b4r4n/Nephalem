<#
.SYNOPSIS
	Publica o conteúdo de release\ como release do GitHub (Ald3b4r4n/Nephalem).
	Rode antes o build.ps1. O auto updater do launcher lê a release "latest".

.EXAMPLE
	.\launcher\scripts\release.ps1
	.\launcher\scripts\release.ps1 -Version 1.1.0 -Notes 'Correções'
#>
param(
	[string]$Version,
	[string]$Notes,
	[string]$Repo = 'Ald3b4r4n/Nephalem'
)
$ErrorActionPreference = 'Stop'
$launcher = Split-Path -Parent $PSScriptRoot
$dist = Join-Path (Split-Path -Parent $launcher) 'release'

if (-not $Version) {
	$Version = (Select-String -Path (Join-Path $launcher 'gradle.properties') -Pattern '^nephalem\.version=(.+)$').Matches[0].Groups[1].Value.Trim()
}
$files = Get-ChildItem $dist -File | Where-Object { $_.Name -like "Nephalem-$Version-*" -or $_.Name -eq 'SHA256SUMS.txt' }
if (-not $files) { throw "Nenhum pacote da versão $Version em $dist. Rode o build.ps1 primeiro." }
if ($files | Where-Object { $_.Name -match '\.mpq$' }) { throw 'release\ contém MPQ: os dados do jogo nunca são publicados.' }
if (-not $Notes) { $Notes = "Nephalem $Version. Requer o DIABDAT.MPQ da sua cópia original de Diablo (não incluso)." }

& gh release create "v$Version" @($files.FullName) --repo $Repo --title "Nephalem $Version" --notes $Notes --latest
if ($LASTEXITCODE -ne 0) { throw 'Falha ao criar a release.' }
