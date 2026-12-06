#!/usr/bin/env bash
# Signs the draft release that the Android Release workflow left: the APK with the release key,
# then publishes it. The release key and its password stay on this machine.
#
# The workflow signs the Google Play bundle with the upload key and uploads it itself. Only for a
# release made with -f track=none, pass the upload keystore too: the script then signs the bundle
# with it as well and keeps it in build/release/ for uploading in Play Console by hand.
#
# Usage: tools/sign-release.sh <version> <keystore> [upload-keystore]
#   tools/sign-release.sh 0.2.0-alpha /path/to/menzomat-release.jks
#   tools/sign-release.sh 0.2.0-alpha /path/to/menzomat-release.jks keys/menzomat-upload.jks
# Needs gh (logged in), git and the Android SDK from local.properties or ANDROID_HOME; the upload
# keystore also needs a JDK (jarsigner, keytool).
set -euo pipefail

if [[ $# -lt 2 || $# -gt 3 ]]; then
  echo "Usage: $0 <version> <keystore> [upload-keystore]" >&2
  exit 2
fi

root="$(cd "$(dirname "$0")/.." && pwd)"
version="$1"
keystore="$2"
upload_keystore="${3:-}"
tag="v$version"
repo=MikMik1011/menzomat
workflow="$repo/.github/workflows/android-release.yml"
key_alias=menzomat
expected_cert=cbea01c84d14bbefc969bd39fb75b5ffaad59d8817fbebc5ec08ebeb9eae2c0d
upload_alias=upload
expected_upload_cert=0ba3b9e7eeecbee90c2ab88a84f247ccf93b37ec2b684d02ac4fc6daf75b1d5f
notes_root=fastlane/metadata/android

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
keystores=("$keystore")
if [[ -n "$upload_keystore" ]]; then
  keystores+=("$upload_keystore")
  for tool in jarsigner keytool; do
    command -v "$tool" >/dev/null || { echo "No $tool on the PATH; it comes with the JDK" >&2; exit 1; }
  done
fi
for file in "${keystores[@]}"; do
  [[ -f "$file" ]] || { echo "No keystore at $file" >&2; exit 1; }
done

# The Play Console release notes, from the tagged commit, so local changes do not leak in.
git -C "$root" fetch --quiet origin "refs/tags/$tag:refs/tags/$tag"
version_code="$(git -C "$root" show "$tag:androidApp/build.gradle.kts" | sed -n 's/^ *versionCode = \([0-9]\+\)$/\1/p')"
play_notes=""
while read -r locale; do
  text="$(git -C "$root" show "$tag:$notes_root/$locale/changelogs/$version_code.txt")"
  play_notes+="<$locale>"$'\n'"$text"$'\n'"</$locale>"$'\n'
done < <(git -C "$root" ls-tree --name-only "$tag:$notes_root")
if [[ -z "$version_code" || -z "$play_notes" ]]; then
  echo "Found no versionCode or release notes at $tag" >&2
  exit 1
fi

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
unsigned_apk_name="menzomat-$version-unsigned.apk"
unsigned_aab_name="menzomat-$version-unsigned.aab"
unsigned_apk="$work/$unsigned_apk_name"
unsigned_aab="$work/$unsigned_aab_name"
signed_apk="$work/menzomat-$version.apk"
signed_aab="$work/menzomat-$version.aab"

unsigned_names=("$unsigned_apk_name")
unsigned_files=("$unsigned_apk")
if [[ -n "$upload_keystore" ]]; then
  unsigned_names+=("$unsigned_aab_name")
  unsigned_files+=("$unsigned_aab")
fi

echo "Downloading ${unsigned_names[*]} from the $tag draft"
patterns=()
for name in "${unsigned_names[@]}"; do
  patterns+=(--pattern "$name")
done
gh release download "$tag" --repo "$repo" --dir "$work" "${patterns[@]}"

echo "Checking that the release workflow built them on main"
for file in "${unsigned_files[@]}"; do
  gh attestation verify "$file" --repo "$repo" --signer-workflow "$workflow" \
    --source-ref refs/heads/main --deny-self-hosted-runners >/dev/null
done

"$build_tools/zipalign" -c -P 16 4 "$unsigned_apk"

# The signed APK must be the CI build with only the signature added, so F-Droid can copy it onto
# its own build: no v1 files inside the APK, and keep the alignment Gradle chose.
echo "Signing the APK with the release key; apksigner asks for its password"
"$build_tools/apksigner" sign --ks "$keystore" --ks-key-alias "$key_alias" \
  --v1-signing-enabled false --v4-signing-enabled false --alignment-preserved true \
  --out "$signed_apk" "$unsigned_apk"

certs="$("$build_tools/apksigner" verify --print-certs "$signed_apk")"
if ! grep -q "certificate SHA-256 digest: $expected_cert" <<<"$certs"; then
  echo "$signed_apk is not signed with the Menzomat release key:" >&2
  echo "$certs" >&2
  exit 1
fi

bundle=""
if [[ -n "$upload_keystore" ]]; then
  # Google Play takes bundles signed with the upload key and re-signs what it installs with the
  # release key, so the release key never goes into the bundle.
  echo "Signing the bundle with the upload key; jarsigner asks for its password"
  jarsigner -keystore "$upload_keystore" -signedjar "$signed_aab" "$unsigned_aab" "$upload_alias" >/dev/null

  verified="$(jarsigner -verify "$signed_aab")"
  if ! grep -q "jar verified" <<<"$verified"; then
    echo "$signed_aab does not verify:" >&2
    echo "$verified" >&2
    exit 1
  fi
  printed="$(keytool -printcert -jarfile "$signed_aab")"
  upload_cert="$(sed -n '/SHA256: /{s/^[[:space:]]*SHA256: //p;q;}' <<<"$printed" | tr -d ':' | tr 'A-F' 'a-f')"
  if [[ "$upload_cert" != "$expected_upload_cert" ]]; then
    echo "$signed_aab is not signed with the Menzomat upload key (got ${upload_cert:-none})" >&2
    exit 1
  fi

  mkdir -p "$root/build/release"
  bundle="$root/build/release/menzomat-$version.aab"
  cp "$signed_aab" "$bundle"
fi

# A published release is immutable, so the unsigned files go before publishing.
echo "Publishing $tag"
gh release upload "$tag" "$signed_apk" --repo "$repo" --clobber
gh release delete-asset "$tag" "$unsigned_apk_name" --repo "$repo" --yes
gh release delete-asset "$tag" "$unsigned_aab_name" --repo "$repo" --yes
gh release edit "$tag" --repo "$repo" --draft=false

echo
echo "Published: $(gh release view "$tag" --repo "$repo" --json url --jq .url)"
if [[ -n "$bundle" ]]; then
  echo "Bundle for Google Play: $bundle"
  echo "Release notes for Play Console:"
  printf '%s' "$play_notes"
fi
