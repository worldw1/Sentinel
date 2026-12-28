#!/usr/bin/env bash
set -euo pipefail
version=$(head -1 UPDATELOG.md | cut -d' ' -f2)
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]
base="Sentinel-$version"
out="$PWD/build/release"
mkdir -p "$out"
cp "build/libs/$base.jar" "$out/"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/$base"
cp -R src gradle gradlew gradlew.bat build.gradle settings.gradle LICENSE COVERAGE.md README.md index.html UPDATELOG.md package-release.sh "$tmp/$base/"
for guide in worldw1-Sentinel-{Staff,Setup}-"$version".pdf; do
  cp "$guide" "$tmp/$base/"
done
(cd "$tmp" && zip -qr "$out/$base-source.zip" "$base")
awk 'NR==1 {next} /^## / {exit} {print}' UPDATELOG.md > "$out/NOTES.md"
grep -q '[^[:space:]]' "$out/NOTES.md"
printf '%s\n' "$version" > "$out/VERSION"
cd "$out"
if command -v sha256sum >/dev/null; then
  sha256sum "$base.jar" "$base-source.zip" > SHA256SUMS
else
  shasum -a 256 "$base.jar" "$base-source.zip" > SHA256SUMS
fi
