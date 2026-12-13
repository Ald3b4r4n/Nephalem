#!/usr/bin/env bash
# Compila o motor DevilutionX (com o painel e os filtros do Nephalem) para Windows
# usando MSYS2 UCRT64 e copia o executável, as DLLs e os assets para a pasta
# que o jpackage empacota junto com o launcher.
#
# Uso (pelo build.ps1): C:\msys64\usr\bin\bash.exe -lc 'launcher/scripts/build-engine-windows.sh'
set -euo pipefail

root="$(cd "$(dirname "$0")/../.." && pwd)"
build="$root/build-win"
stage="$root/launcher/desktop/game-resources/windows/game"

cd "$root"
cmake -S . -B "$build" -G Ninja \
	-DCMAKE_BUILD_TYPE=Release \
	-DBUILD_TESTING=OFF \
	-DDISABLE_ZERO_TIER=ON \
	-DCMAKE_CXX_STANDARD_LIBRARIES=-lintl \
	-DCMAKE_C_FLAGS='-Wno-error=incompatible-pointer-types -Wno-incompatible-pointer-types'
cmake --build "$build" -j "$(nproc)"

rm -rf "$stage"
mkdir -p "$stage"
cp "$build/devilutionx.exe" "$stage/"
cp -r "$build/assets" "$stage/"
strip "$stage/devilutionx.exe" || true

# DLLs do UCRT64 que o executável usa (ldd resolve as dependências transitivas).
ldd "$build/devilutionx.exe" | awk '/\/ucrt64\/bin\//{print $3}' | sort -u | while read -r dll; do
	cp "$dll" "$stage/"
done
cp "$root/LICENSE.md" "$stage/"
echo "Motor pronto em $stage"
ls "$stage"
