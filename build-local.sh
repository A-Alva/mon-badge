#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
: "${ANDROID_HOME:?Indique le chemin du SDK Android}"
: "${JAVA_HOME:?Indique le chemin du JDK 17 ou 21}"
: "${BADGE_KEYSTORE:?Indique le chemin du fichier de signature PKCS12}"
export PATH="$JAVA_HOME/bin:$PATH"
tools="$ANDROID_HOME/build-tools/${BADGE_BUILD_TOOLS:-36.1.0}"
android="$ANDROID_HOME/platforms/android-36/android.jar"
mkdir -p build
stage=$(mktemp -d build/package.XXXXXXXX)
trap 'rm -rf "$stage"' EXIT
mkdir -p "$stage/classes" "$stage/gen" "$stage/dex"
"$tools/aapt2" compile --dir res -o "$stage/resources.zip"
"$tools/aapt2" link -I "$android" -o "$stage/base.apk" --manifest AndroidManifest.xml --java "$stage/gen" "$stage/resources.zip"
find src "$stage/gen" -name '*.java' -print > "$stage/sources.txt"
javac --release 17 -encoding UTF-8 -classpath "$android" -d "$stage/classes" @"$stage/sources.txt"
jar --create --file "$stage/classes.jar" -C "$stage/classes" .
java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 36 --lib "$android" --output "$stage/dex" "$stage/classes.jar"
zip -q -j "$stage/base.apk" "$stage/dex/classes.dex"
"$tools/zipalign" -f -p 4 "$stage/base.apk" "$stage/aligned.apk"
signer="$tools/lib/apksigner.jar"
password_args=()
if [[ -n "${BADGE_PASSWORD_FILE:-}" ]]; then
    password_args=(--ks-pass "file:$BADGE_PASSWORD_FILE")
fi
java -jar "$signer" sign --ks "$BADGE_KEYSTORE" --ks-key-alias mon-badge \
    ${password_args[@]+"${password_args[@]}"} --out "$stage/Mon-badge.apk" "$stage/aligned.apk"
java -jar "$signer" verify --print-certs "$stage/Mon-badge.apk"
mv "$stage/Mon-badge.apk" build/Mon-badge.apk
