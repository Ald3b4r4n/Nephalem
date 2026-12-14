<#
.SYNOPSIS
	Compila o Nephalem completo: motor Windows (MSYS2), APK Android (Gradle + NDK, sem
	emulador nem Android Studio) e instaladores Windows (jpackage). Copia os pacotes para
	release\ na raiz do repositório e apaga todos os resíduos de build: ao final fica só a
	build atual em release\.

.EXAMPLE
	.\launcher\scripts\build.ps1                 # versão do launcher\gradle.properties
	.\launcher\scripts\build.ps1 -Version 1.1.0
#>
param(
	[string]$Version,
	[string]$Msys = 'C:\msys64',
	[string]$JavaHome = 'D:\Android_SDK\jdk17\jdk-17.0.19+10',
	[string]$AndroidSdk = 'D:\Android_SDK'
)
$ErrorActionPreference = 'Stop'
$launcher = Split-Path -Parent $PSScriptRoot
$repo = Split-Path -Parent $launcher
$dist = Join-Path $repo 'release'
Set-Location $launcher

if (-not $Version) {
	$Version = (Select-String -Path gradle.properties -Pattern '^nephalem\.version=(.+)$').Matches[0].Groups[1].Value.Trim()
}
if (-not (Test-Path keystore.properties) -and -not $env:NEPHALEM_KEYSTORE_PATH) {
	throw 'keystore.properties não encontrado: o APK de release precisa ser assinado.'
}
if (Test-Path $JavaHome) { $env:JAVA_HOME = $JavaHome }
if (Test-Path $AndroidSdk) { $env:ANDROID_HOME = $AndroidSdk }
Write-Host "==> Nephalem $Version" -ForegroundColor Cyan

# Somente a build atual fica em release\.
if (Test-Path $dist) { Remove-Item $dist -Recurse -Force }
New-Item -ItemType Directory $dist | Out-Null

function Remove-Residue {
	& .\gradlew.bat --stop | Out-Null
	$residue = @(
		(Join-Path $repo 'build-win'),
		'.gradle', '.kotlin', 'build', 'core\build', 'desktop\build', 'android\build', 'android\.cxx',
		'desktop\game-resources\windows'
	)
	foreach ($r in $residue) { if (Test-Path $r) { Remove-Item $r -Recurse -Force } }
	Get-ChildItem $repo -Recurse -Include 'hs_err_pid*.log', 'replay_pid*.log', 'android-build.log' -File -ErrorAction SilentlyContinue |
		Remove-Item -Force
}

try {
	Write-Host '==> Motor Windows (MSYS2 UCRT64)' -ForegroundColor Cyan
	$env:MSYSTEM = 'UCRT64'
	$env:CHERE_INVOKING = '1'
	Push-Location $repo
	& "$Msys\usr\bin\bash.exe" -lc 'launcher/scripts/build-engine-windows.sh'
	if ($LASTEXITCODE -ne 0) { throw 'Falha na build do motor.' }
	Pop-Location

	Write-Host '==> Launcher (Gradle): Android + Windows' -ForegroundColor Cyan
	# --no-daemon: um 'gradlew --stop' de outro projeto não derruba esta build.
	$gradleArgs = @("-Pnephalem.version=$Version", '--console=plain', '--no-daemon')
	& .\gradlew.bat @gradleArgs :core:test :android:assembleRelease :desktop:packageExe :desktop:packageMsi :desktop:createDistributable
	if ($LASTEXITCODE -ne 0) { throw 'Falha na build do Gradle.' }

	$apk = Get-ChildItem android\build\outputs\apk\release -Filter *.apk | Select-Object -First 1
	Copy-Item $apk.FullName (Join-Path $dist "Nephalem-$Version-android.apk")
	Copy-Item "desktop\build\compose\binaries\main\exe\Nephalem-$Version.exe" (Join-Path $dist "Nephalem-$Version-windows-setup.exe")
	Copy-Item "desktop\build\compose\binaries\main\msi\Nephalem-$Version.msi" (Join-Path $dist "Nephalem-$Version-windows.msi")
	Compress-Archive -Path desktop\build\compose\binaries\main\app\Nephalem -DestinationPath (Join-Path $dist "Nephalem-$Version-windows-portable.zip") -CompressionLevel Optimal

	Get-ChildItem $dist | ForEach-Object {
		$hash = (Get-FileHash $_.FullName -Algorithm SHA256).Hash.ToLower()
		"$hash  $($_.Name)"
	} | Set-Content (Join-Path $dist 'SHA256SUMS.txt') -Encoding ascii
}
finally {
	# Limpeza: remove todo resíduo de build, com sucesso ou falha.
	Set-Location $launcher
	Remove-Residue
}

Write-Host "`n==> Pacotes em release\:" -ForegroundColor Green
Get-ChildItem $dist | Format-Table Name, @{ n = 'MB'; e = { [math]::Round($_.Length / 1MB, 1) } } -AutoSize
