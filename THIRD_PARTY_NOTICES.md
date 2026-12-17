## Android libraries and icons

The following components use the Apache License 2.0.

- Google Material Design Icons and Material Components for Android
- AndroidX, including Preference, WebKit and DocumentFile
- Kotlin, Kotlin coroutines and JetBrains annotations
- Guava ListenableFuture, Error Prone annotations and JSpecify
- Gradle wrapper in the source archive

The Android NDK C++ runtime includes LLVM components under Apache 2.0 with
LLVM exceptions. The full Apache license and LLVM notices are included in
app/src/main/assets/licenses.

## Additional ggml code

MIT License (terms below)

Copyright (c) 2023 Jeffrey Quesnelle and Bowen Peng
Copyright 2024 Mozilla Foundation

## Android TV Search Keyboard

The Rokid keyboard adapts the digit and punctuation data from
[TvKeyboardLayouts.kt](https://github.com/halilozel1903/android-tv-search-keyboard/blob/main/src/main/kotlin/com/halil/ozel/TvKeyboardLayouts.kt).

MIT License

Copyright (c) 2026 Halil Özel

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

## Whisper speech recognition

Lens Navigator uses [whisper.cpp v1.8.3](https://github.com/ggml-org/whisper.cpp/tree/v1.8.3)
for on-device English dictation. The runtime and the models are MIT licensed. The licenses ship in the app assets. The app downloads each model at first use and verifies its SHA-256.

- [Whisper Base English Q8](https://huggingface.co/ggerganov/whisper.cpp/blob/0b364b566045a405be7225ee1e415a073e04da77/ggml-base.en-q8_0.bin) `a4d4a0768075e13cfd7e19df3ae2dbc4a68d37d36a7dad45e8410c9a34f8c87e`
- [Whisper Small English Q5](https://huggingface.co/ggerganov/whisper.cpp/blob/5359861c739e955e79d9a303bcbc70fb988958b1/ggml-small.en-q5_1.bin) `bfdff4894dcb76bbf647d56263ea2a96645423f1669176f4844a1bf8e478ad30`
- [Whisper Large v3 Turbo Q5](https://huggingface.co/ggerganov/whisper.cpp/blob/98aa99a0a9db05ae2342309f5096248665f7cba3/ggml-large-v3-turbo-q5_0.bin) `394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2`
