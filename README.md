# ASiKS TTS engine

Offline German text-to-speech engine for the Raspberry Pi 5 car build (AOSP 17).
AOSP ships no TTS engine, so without this app `TextToSpeech` finds nothing to talk to and the
CamperNavigator voice guidance stays silent.

- Package `com.asiks.tts`, a standard `TextToSpeechService` (Android picks it as the default
  engine when it is the only system engine installed).
- Synthesis: [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) v1.12.40 with Piper VITS voices.
- Voices (German):
  - `kerstin`: female, `de_DE-kerstin-low`
  - `thorsten`: male, `de_DE-thorsten-medium` (default)
- Voice selection: `Settings.Global` key `asiks_tts_voice` (`kerstin` or `thorsten`). The sound
  settings app writes it. Apps can also pick a voice through `TextToSpeech.setVoice()` (voice names
  `de-DE-kerstin`, `de-DE-thorsten`), but the engine always speaks with the voice from the setting,
  so the user's choice wins.

## In the AOSP build

Manifest path `packages/apps/AsiksTts`. The build uses the prebuilt APK from a GitHub release:

```bash
packages/apps/AsiksTts/fetch_apk.sh   # downloads AsiksTts.apk for the TAG in APK_RELEASE
```

`Android.bp` imports it as product app `AsiksTts`, signed with the platform key. Add `AsiksTts` to
`PRODUCT_PACKAGES`.

## Building the APK

Requirements: Android SDK (set `sdk.dir` in `local.properties`), JDK 17+, `curl`, `tar`, `bzip2`,
`sha256sum` (Git Bash or Linux).

```bash
./fetch_assets.sh                  # native libs + voices + espeak-ng data (checksummed)
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release-unsigned.apk
```

The release APK is unsigned; the AOSP build signs it. For a new release, upload the APK as
`AsiksTts.apk` to a release `apk-<date>[-n]` and update `TAG` and `SHA256` in `APK_RELEASE`.

For a test install without an image build, sign the APK (e.g. with the platform key and
`apksigner`) and `adb install` it, then
`adb shell settings --user 10 put secure tts_default_synth com.asiks.tts`.

## Licenses

See [NOTICE](NOTICE). Our code and sherpa-onnx are Apache 2.0, the voice datasets CC0 (models MIT). The espeak-ng
phoneme data inside the APK is GPL-3.0-or-later.
