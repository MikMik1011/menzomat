#!/usr/bin/env bash
# Signs the draft release that the Android Release workflow left, then publishes it.
# The keystore and its password stay on this machine.
#
# Usage: tools/sign-release.sh <version> <keystore>
#   tools/sign-release.sh 0.2.0-alpha /path/to/menzomat-release.jks
# Needs gh (logged in) and the Android SDK from local.properties or ANDROID_HOME.
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "Usage: $0 <version> <keystore>" >&2
  exit 2
fi

version="$1"
keystore="$2"
tag="v$version"
repo=MikMik1011/menzomat
workflow="$repo/.github/workflows/android-release.yml"
key_alias=menzomat
expected_cert=cbea01c84d14bbefc969bd39fb75b5ffaad59d8817fbebc5ec08ebeb9eae2c0d

root="$(cd "$(dirname "$0")/.." && pwd)"
# Same order as Gradle: local.properties first, then ANDROID_HOME.
sdk=""
if [[ -f "$root/local.properties" ]]; then
  sdk="$(sed -n 's/^sdk\.dir=//p' "$root/local.properties")"
fi
sdk="${sdk:-${ANDROID_HOME:-}}"
build_tools="$(printf '%s\n' "$sdk"/build-tools/*/ | sort -V | tail -n 1)"
build_tools="${build_tools%/}"
if [[ ! -x "$build_tools/apksigner" ]]; then
  echo "No apksigner found under ${sdk:-<no SDK>}/build-tools" >&2
  exit 1
fi
if [[ ! -f "$keystore" ]]; then
  echo "No keystore at $keystore" >&2
  exit 1
fi

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
unsigned_name="menzomat-$version-unsigned.apk"
unsigned="$work/$unsigned_name"
signed="$work/menzomat-$version.apk"

echo "Downloading $unsigned_name from the $tag draft"
gh release download "$tag" --repo "$repo" --pattern "$unsigned_name" --dir "$work"

echo "Checking that the release workflow built it on main"
gh attestation verify "$unsigned" --repo "$repo" --signer-workflow "$workflow" \
  --source-ref refs/heads/main --deny-self-hosted-runners >/dev/null

"$build_tools/zipalign" -c -P 16 4 "$unsigned"

# The signed APK must be the CI build with only the signature added, so F-Droid can copy it onto
# its own build: no v1 files inside the APK, and keep the alignment Gradle chose.
echo "Signing; apksigner asks for the keystore password"
"$build_tools/apksigner" sign --ks "$keystore" --ks-key-alias "$key_alias" \
  --v1-signing-enabled false --v4-signing-enabled false --alignment-preserved true \
  --out "$signed" "$unsigned"

certs="$("$build_tools/apksigner" verify --print-certs "$signed")"
if ! grep -q "certificate SHA-256 digest: $expected_cert" <<<"$certs"; then
  echo "$signed is not signed with the Menzomat key:" >&2
  echo "$certs" >&2
  exit 1
fi

# A published release is immutable, so the unsigned APK goes before publishing.
echo "Publishing $tag"
gh release upload "$tag" "$signed" --repo "$repo" --clobber
gh release delete-asset "$tag" "$unsigned_name" --repo "$repo" --yes
gh release edit "$tag" --repo "$repo" --draft=false
gh release view "$tag" --repo "$repo" --json url --jq .url
