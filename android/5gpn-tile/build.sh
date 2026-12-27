#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:-$HOME/Library/Android/sdk}
export PATH="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}/bin:$sdk/build-tools/${BUILD_TOOLS:-36.0.0}:$PATH"
jar="$sdk/platforms/${PLATFORM:-android-37.0}/android.jar"
mkdir -p build dist
tmp=$(mktemp -d "$PWD/build/run.XXXXXXXX")
trap 'rm -rf "$tmp"' EXIT
mkdir "$tmp/classes"
aapt2 compile --dir res -o "$tmp/res.zip"
aapt2 link -I "$jar" --manifest AndroidManifest.xml -o "$tmp/app.apk" "$tmp/res.zip"
javac -g:none --release 11 -encoding UTF-8 -classpath "$jar" -d "$tmp/classes" src/*.java
d8 --release --lib "$jar" --min-api 29 --output "$tmp" "$tmp/classes"/io/github/trizomx/dnstile/*.class
(cd "$tmp"; zip -9q app.apk classes.dex)
zipalign -f 4 "$tmp/app.apk" "$tmp/aligned.apk"
key="$HOME/.android/5gpn-tile-debug.p12"
if [[ ! -f "$key" ]]; then
  mkdir -p "$HOME/.android"
  (umask 077; keytool -genkeypair -storetype PKCS12 -keystore "$key" -storepass android -alias debug -keyalg RSA -keysize 2048 -validity 3650 -dname 'CN=5GPN Tile Local Debug')
fi
apk=dist/5GPN-Tile-debug.apk
apksigner sign --ks "$key" --ks-pass pass:android --out "$apk" "$tmp/aligned.apk"
apksigner verify "$apk"
shasum -a 256 "$apk"
