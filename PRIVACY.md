# Leaf Translate 1.0.0

**Unofficial Android client for [Proton Translate](https://translate.proton.me/)**

Release review • 22 December 2026 • Android 11 or later

## Getting started

Install `Leaf-Translate-1.0.0.apk` in the Android profile where you want to use it. Open **Leaf Translate**, choose the destination language and type, paste or dictate with your keyboard. Translation needs a network connection. You can use the guest service or tap **Sign in**. Check that the native top bar says **account.proton.me** before entering credentials. The app keeps the sign-in flow in its own WebView.

Tap the **speaker** to read the completed text. Tap the square to stop. For a conversation, turn on **⋮ → Auto-read translations**. It reads the current result and subsequent completed results. A green speaker indicates auto-read. The setting resets when the screen is left, the app pauses or a page navigation begins. Repeated identical results may be skipped. Use the speaker to replay one.

Use your keyboard’s dictation key for speech input. The microphone on Proton’s website cannot record in this app. Leaf has no microphone permission. It does not bundle a keyboard, speech engine, AI model or API key.

**Offline voice setup.** In Android, open **Settings → Accessibility → Text-to-speech output**. [GrapheneOS Speech Services](https://grapheneos.org/usage#accessibility) provides US English. For Vietnamese, choose a trusted engine with an installed Vietnamese voice. [eSpeak NG](https://f-droid.org/packages/com.reecedunn.espeak/) worked in the emulator. A speech engine receives text and operates under its own permissions. For extra assurance on GrapheneOS, deny a separate offline speech engine network access. Select only engines you trust.

**Local reset.** To revoke a signed-in session, sign out in Proton first. Then use **⋮ → Erase app data… → Erase**. This asks Android to erase this app’s local storage and closes the app. It does not delete your Proton account, change browser data, wipe the clipboard or remove files you originally selected.

## What was checked

The review covered the five Java source files, the fixed readback script, every manifest and resource file, the build and test tooling, the signed APK contents and its DEX references. It also sampled Proton’s public web application and authentication page. This was a source and artifact review by the builder. No independent certification is implied.

| Area | Result |
| --- | --- |
| Package | `io.github.callmebakugo.leaftranslate` • version code 1 • target API 37 • minimum API 30 |
| Installed permission | **android.permission.INTERNET only**, verified in the binary manifest and installed package |
| Components | One launcher activity. No app services, providers, receivers, deep links, share targets, analytics or background jobs |
| Dependencies | Android framework APIs, Java platform classes and Android’s built-in JSON parser. No third-party SDK, Play Services, Firebase, ad SDK, crash reporter, native library or bundled browser |
| APK | 58,239 bytes, 13 archive entries, one DEX, 38 defined classes including compiler helpers and resource IDs. All definitions are in the app namespace |
| Signature | One RSA-4096 signer, APK Signature Scheme v3 verified. The certificate uses the app name. Private signing material is outside the deliverables |
| Build | Offline with OpenJDK 27.0.1.1, Java 11 source target, Android SDK platform 37 revision 2 and Build Tools 37.0.0. No Gradle plugins, dependency downloads or annotation processors |
| Rebuild | Every packaged entry in the signed APK was compared byte for byte with a clean build from the supplied source. The signature itself is separate |

### App code and controls

- **MainActivity.java** handles the native host indicator, menu, reset, lifecycle and file picker. Android screenshots and recent-task previews are disabled. Input fields request no personalized learning. Android autofill and content capture are disabled for the WebView. The keyboard, screen readers and other enabled accessibility services remain part of the device trust boundary.
- **Browser.java** uses one system WebView inside the app sandbox. It enables JavaScript and first-party cookies and DOM storage for Proton. It disables third-party cookies, file and content URL access, mixed content, geolocation, automatic pop-ups, WebView debugging and forwarding page console messages to app logs. Web permission requests are denied. Certificate errors are canceled. No JavaScript-to-native interface is exposed. System Safe Browsing remains enabled where supported.
- **Policy.java** checks exact HTTPS authorities. Only `translate.proton.me`, `account.proton.me` and `verify.proton.me` may be top-level sites. Additional resource hosts under `proton.me` are `account-api`, `translate-api`, `lumo-api`, `zrh-storage`, `osl-storage` and `fra-storage`. The wrapper filters matching telemetry, metrics, analytics, statistics, Sentry and CSP report paths. It excludes the separate reporting host. Proton’s account setting for telemetry is left accessible.
- **Readback.java**, **SpeechRules.java** and **res/raw/translation.js** provide optional playback. The fixed script checks the top-level Translate origin, page visibility, result element and completion state. It reads the result, target label and display language. It never queries credential fields, the source text, clipboard, cookies or browser storage. It runs on request or while auto-read is active. Auto-read compares consecutive samples in memory to avoid speaking partial results. It releases this state on pause or navigation. Voices marked network-required or missing are skipped. An engine’s metadata is a trust claim by that engine. Leaf cannot police another app’s network traffic.
- **Manifest and resources** disable cleartext, debugging, Android backups and ordinary device transfer, and permit system trust anchors. Two package visibility queries cover speech providers and Android’s document picker. These queries grant no storage or microphone permission. The remaining artwork consists of original vector resources.
- **File input** uses the system document picker with a temporary user-selected URI. It validates the document URI, read grant and provider-reported type. Supported types are JPEG, PNG, WebP, PDF, DOCX and PPTX, one at a time. A provider could mislabel a file. Choose only a file you intend to give Proton. No permanent grant is requested. Downloads and external links are disabled, so translated documents cannot be exported through the app.

### What still depends on Proton and Android

The app has its own persistent WebView storage, separate from the browser profile. On GrapheneOS the rendering engine is Vanadium WebView. The site sees your network address, device/browser information and anything you submit. If you sign in, Proton also knows the account. First-party cookies, site preferences and session data can remain on the device. The wrapper requests cache bypass and keeps no native translation history. Neither measure guarantees that the web engine or site never writes data to disk. Keep your OS and WebView updated.

Proton serves live code over HTTPS and can change it independently of the APK. During a fresh mobile Brave Origin session with generic test text, the observed request hosts were Translate, Account, Account API and Proton’s reporting host. The last received an attempted CSP report in that browser test. The review recorded 36 distinct script files across the public Translate and sign-in flows and checked all four landing-page script integrity attributes against their downloaded bytes. Metrics, Sentry and Proton telemetry code were present. The source archive includes hashes and public script URLs, without cookies, tokens or copied Proton code.

This was a targeted inspection of minified scripts and observed public flows. It cannot cover all possible downloads, signed-in features, future versions, server-side processing, keyboard behavior or the WebView and speech engine installed on your phone. Android’s [WebView request callbacks](https://developer.android.com/reference/android/webkit/WebViewClient.html) have gaps including later redirect hops and blob URLs. The filter is also not a WebSocket firewall. It cannot guarantee zero telemetry. Review [Proton’s Translate privacy policy](https://proton.me/translate/privacy-policy) and [service description](https://proton.me/blog/proton-translate) before using sensitive material.

## Test results

- Passed 66 policy cases plus offline voice selection, rejection of missing and network voices, language matching and long-text splitting tests.
- Installed the final signed APK on an Android 16 x86-64 emulator using the AOSP WebView 133. Guest translation worked. The same French sentence produced English and Vietnamese results. Android reported successful offline synthesis and delivered audio frames in both languages with eSpeak NG 1.52.0 installed separately. Manual Vietnamese replay also passed. The emulator had no host audio output, so pronunciation and speaker quality were not assessed.
- Verified blacked-out screenshot content, the Proton Account sign-in screen inside the app, and automatic readback turning off when navigating to sign-in. No credentials were entered. Full sign-in, security keys, two-factor authentication, persistence after an authenticated login and signed-in document translation remain unverified.
- During development, the data reset returned to fresh onboarding. A separate local fixture exercised the picker with a 17,202-byte blank image, rejected an outside link and returned a local 403 for a telemetry path. No image was sent to Proton. The fixture and test engine are absent from the release.
- Physical phones, keyboard dictation and GrapheneOS builds were outside the test scope. Future changes to Proton’s page can affect readback, sign-in or filtering. Strict navigation rules may block some support or verification flows.

## Verify this release

| Item | SHA-256 |
| --- | --- |
| Signed APK | `b9c1ceb48f051d39c484394a9166147db019a4f312a36bba23dd0bd07b662fbd` |
| Signing certificate | `48a218842f9611e7238fd200d39dfa05549cea8b0f847daf3ed7db204e1ffb45` |
| Rebuilt unsigned APK | `13356804a1cc47a179dbe649174802f8e0c433272208b2fb6a00223acf70a099` |

The source ZIP includes build instructions, tests, the DEX inventory, remote script fingerprints and an offline verification script. Signed APKs are available from [GitHub Releases](https://github.com/CallMeBakugo/LeafTranslate/releases). The app has no built-in updater.
