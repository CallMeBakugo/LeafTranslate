#!/usr/bin/env bash
# Offline build. Only the JDK, Android SDK and Python standard library are needed.
set -euo pipefail
cd "$(dirname "$0")"
export LC_ALL=C.UTF-8 TZ=UTC
sdk="${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK root}"
bt="$sdk/build-tools/37.0.0"
jar="$sdk/platforms/android-37.0/android.jar"
if [[ ! -f $jar ]]; then jar="$sdk/platforms/android-37/android.jar"; fi
test -f "$jar" && test -x "$bt/aapt2" || { echo "Install SDK platform 37 and build-tools 37.0.0" >&2; exit 1; }
out="$(mktemp -d "$PWD/build.XXXXXXXX")"
mkdir -p "$out"/{gen,classes,test,dex}
javac -proc:none --release 11 -d "$out/test" src/Policy.java src/SpeechRules.java tests/*.java
java -cp "$out/test" io.github.callmebakugo.leaftranslate.PolicyTest
java -cp "$out/test" io.github.callmebakugo.leaftranslate.SpeechTest
"$bt/aapt2" compile --dir res -o "$out/res.zip"
"$bt/aapt2" link -o "$out/package.apk" -I "$jar" --manifest AndroidManifest.xml --java "$out/gen" "$out/res.zip"
javac -proc:none -g:none -encoding UTF-8 -Xlint:all --release 11 -classpath "$jar" -d "$out/classes" src/*.java "$out"/gen/io/github/callmebakugo/leaftranslate/R.java
"$bt/d8" --release --min-api 30 --lib "$jar" --output "$out/dex" "$out"/classes/io/github/callmebakugo/leaftranslate/*.class
python3 - "$out" <<'PY'
import pathlib, sys, zipfile
out = pathlib.Path(sys.argv[1])
assert [p.name for p in (out/'dex').iterdir()] == ['classes.dex']
with zipfile.ZipFile(out/'package.apk','a') as z:
    z.writestr(zipfile.ZipInfo('classes.dex'), (out/'dex/classes.dex').read_bytes())
PY
"$bt/zipalign" 4 "$out/package.apk" "$out/unsigned.apk"
sha256sum "$out/unsigned.apk"
