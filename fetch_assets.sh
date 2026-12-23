#!/bin/bash
# Downloads what the Gradle build needs and git does not hold: the sherpa-onnx native libraries
# and the two Piper voices (Kerstin, Thorsten). Run once before ./gradlew assembleRelease.
set -euo pipefail
cd "$(dirname "$0")"

SHERPA=v1.12.40
LIBS_SHA=da420813333033fab3a5061bf1cb5bc3153d87f1de5e63795345b8e44f469233
MODELS=https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models
# voice id, Piper model, sha256 of the archive
VOICES="
kerstin de_DE-kerstin-low 4bfe121d5f690a3b87acecd7ae1e70b48f4589ce6ae9f45a1809e6eb19fad97b
thorsten de_DE-thorsten-medium 50487d9c95fdf2191f31d2588569381063ba1591dcd4c7d4bdd30f12b2191714
"

MAIN=app/src/main
CACHE=.download
mkdir -p "$CACHE"

fetch() { # url sha file
    if [ -f "$3" ] && echo "$2  $3" | sha256sum -c --status; then return; fi
    curl -fsSL --retry 3 -o "$3.part" "$1"
    if ! echo "$2  $3.part" | sha256sum -c --status; then
        echo "Checksum mismatch for $1" >&2; rm -f "$3.part"; exit 1
    fi
    mv -f "$3.part" "$3"
}

fetch "https://github.com/k2-fsa/sherpa-onnx/releases/download/$SHERPA/sherpa-onnx-$SHERPA-android.tar.bz2" \
    "$LIBS_SHA" "$CACHE/android.tar.bz2"
rm -rf "$MAIN/jniLibs" && mkdir -p "$MAIN/jniLibs/arm64-v8a"
tar xjf "$CACHE/android.tar.bz2" -C "$CACHE" ./jniLibs/arm64-v8a
cp "$CACHE"/jniLibs/arm64-v8a/libsherpa-onnx-jni.so "$CACHE"/jniLibs/arm64-v8a/libonnxruntime.so \
    "$MAIN/jniLibs/arm64-v8a/"

rm -rf "$MAIN/assets" && mkdir -p "$MAIN/assets/voices"
echo "$VOICES" | while read -r id model sha; do
    [ -n "$id" ] || continue
    fetch "$MODELS/vits-piper-$model.tar.bz2" "$sha" "$CACHE/$model.tar.bz2"
    tar xjf "$CACHE/$model.tar.bz2" -C "$CACHE"
    src="$CACHE/vits-piper-$model"
    mkdir -p "$MAIN/assets/voices/$id"
    cp "$src/$model.onnx" "$MAIN/assets/voices/$id/model.onnx"
    cp "$src/tokens.txt" "$src/MODEL_CARD" "$MAIN/assets/voices/$id/"
    # Both voices use the same espeak-ng data; keep one copy.
    [ -d "$MAIN/assets/espeak-ng-data" ] || cp -r "$src/espeak-ng-data" "$MAIN/assets/"
done
echo "Assets ready: $(du -sh "$MAIN/assets" | cut -f1) of assets, native libraries for arm64-v8a"
