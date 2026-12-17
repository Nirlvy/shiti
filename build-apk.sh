#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:?Set ANDROID_HOME}"
bt="${BUILD_TOOLS:-$sdk/build-tools/35.0.0}"
a="$sdk/platforms/android-35/android.jar"
src=app/src/main
mkdir -p out
build="$(mktemp -d)"
trap 'rm -rf "$build"' EXIT
mkdir -p "$build"/{classes,dex,gen}
sed 's/<manifest /<manifest package="cn.shiti.glass" android:versionCode="6" android:versionName="1.1.4" /' "$src/AndroidManifest.xml" > "$build/AndroidManifest.xml"
"$bt/aapt2" compile --dir "$src/res" -o "$build/res.zip"
"$bt/aapt2" link --min-sdk-version 26 --target-sdk-version 35 --java "$build/gen" --manifest "$build/AndroidManifest.xml" -I "$a" -A "$src/assets" -o "$build/base.apk" "$build/res.zip"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$a:$bt/core-lambda-stubs.jar" -d "$build/classes" $(find "$src/java" "$build/gen" -name '*.java')
"$bt/d8" --min-api 26 --lib "$a" --release --output "$build/dex" $(find "$build/classes" -name '*.class')
(cd "$build/dex" && zip -q ../base.apk classes*.dex)
"$bt/zipalign" -f 4 "$build/base.apk" "$build/release.apk"
key="${SHITI_KEY:-$HOME/.android/shiti-local.p12}"
mkdir -p "$(dirname "$key")"
if ! test -f "$key"; then
    keytool -genkeypair -keystore "$key" -alias shiti -storetype PKCS12 -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Shiti Android" -storepass:env SHITI_PASS
    chmod 600 "$key"
fi
"$bt/apksigner" sign --ks "$key" --ks-pass env:SHITI_PASS --out out/Shiti-1.1.4.apk "$build/release.apk"
"$bt/apksigner" verify -v out/Shiti-1.1.4.apk
