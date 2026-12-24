# Leaf Translate

Leaf Translate opens [Proton Translate](https://translate.proton.me/) in a dedicated Android WebView. Its sign-in session and site storage stay separate from your browser. This is an independent, unofficial app with no affiliation with Proton.

## Install

Requires **Android 11 or later** and a current system WebView.

- **Obtainium** — Add `https://github.com/CallMeBakugo/LeafTranslate` as the app source.
- **Manual install** — Download the signed APK from [the latest release](https://github.com/CallMeBakugo/LeafTranslate/releases/latest).

The Android package is `io.github.callmebakugo.leaftranslate`. See [the privacy review](PRIVACY.md) for the APK checksum, signing certificate fingerprint, test results and limitations.

## Using Leaf Translate

Choose the target language, then type, paste or use your keyboard’s dictation feature. Guest translation works without signing in. Before entering credentials, check that the app’s top bar shows **account.proton.me**.

Tap the **speaker** to hear a completed text translation. Enable **⋮ → Auto-read translations** to hear each result while the screen stays open.

Leaf asks for consent before readback starts and whenever you enable auto-read. Consent ends when you leave the screen. Android may fall back to another speech engine if your preferred engine is unavailable. The selected engine receives the translated text. Leaf only uses voices marked as installed and offline for the target language.

## Privacy and limits

- Internet access is the only Android permission. The APK contains no third-party SDKs and has no microphone or broad storage access.
- Translation uses Proton’s live service. Website code can change independently of the APK. The app filters known reporting paths, but cannot guarantee zero telemetry.
- The system file picker can share one selected image or document. Screenshots, external links and file downloads are disabled.
- **⋮ → Erase app data** clears the local session. Sign out of Proton first if you also want to revoke the session on the server.

## Offline build

Use a Linux shell, OpenJDK 27, Python 3 and an Android SDK containing platform 37 and Build Tools 37.0.0. Set ANDROID_HOME to that SDK directory. No Gradle or network access is needed. This command runs the host-side policy and readback tests and prints the SHA-256 and path to a new unsigned APK.

```sh
./build.sh
```

To verify the original release and compare against a rebuild, use the actual file paths on your machine.

```sh
python3 verify.py /path/to/Leaf-Translate-1.0.0.apk /path/to/build.XXXXXXXX/unsigned.apk
```

The verifier parses the binary permissions and DEX tables, checks the release signature and compares all ZIP payload entries. The text files under review/ record defined classes, method references and hashes of the public script sample. No third-party website code is packaged. Different compiler versions can change the build output.

## Personal builds

To install your own variant, use a separate signing key. The release verification script pins the original signing certificate. Android requires the original signer for an in-place update. Uninstalling an existing build clears its local data.

```sh
keytool -genkeypair -keystore /secure/path/leaf.p12 -alias leaf -keyalg RSA -keysize 4096 -validity 12000 -dname "CN=Leaf Translate"
"$ANDROID_HOME/build-tools/37.0.0/apksigner" sign --ks /secure/path/leaf.p12 --ks-key-alias leaf --v4-signing-enabled false --out leaf-personal.apk /path/to/build.XXXXXXXX/unsigned.apk
"$ANDROID_HOME/build-tools/37.0.0/apksigner" verify --verbose --print-certs leaf-personal.apk
```

Keep signing keys and passwords private. This source distribution contains neither.
