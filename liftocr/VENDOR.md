# liftocr: what is vendored, and from where

| What | Version | Source | sha256 |
|---|---|---|---|
| `cz.adaptech.tesseract4android:tesseract4android` (AAR, resolved by Gradle) | 4.9.0 (released 2025-06-11) | JitPack | `bce5d6413a1a5ae3d7240033fbbc851ba3217d0a08d9769400e17a077f42cb2a` |
| `src/main/assets/tessdata/eng.traineddata` | tessdata_fast 4.1.0 | `tesseract-ocr/tessdata_fast`, the same bytes as dugcanlift-kit `ocr/eng.traineddata` | `7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2` |

**Tesseract4Android is not on Maven Central.** The plans said "from Maven
Central"; the project publishes only through JitPack
(`jitpack.io/#cz.adaptech/tesseract4android`). `settings.gradle.kts` reads
JitPack for the `cz.adaptech.tesseract4android` group only, so nothing else can
resolve through it, and the version is pinned exactly. The apps already resolve
this kit from JitPack, so they gain no new repository. Not the `-openmp`
flavor: one thread is enough for a few pictures and keeps the library smaller.

The AAR carries native libraries for four ABIs. What one ABI adds (4.9.0, the
`.so` files uncompressed): arm64-v8a 7.5 MB, armeabi-v7a 5.5 MB, x86_64 7.9 MB,
x86 7.8 MB. Apps ship `arm64-v8a` and `armeabi-v7a` in release builds. The
language data adds 4.1 MB (about 2.0 MB compressed in the APK), and is copied
once to `noBackupFilesDir/liftocr/tessdata/` on first use.

`SharedOcrFilesTest` pins the language data's size and hash. Updating
Tesseract4Android means a new row here, the hash of the new AAR, and the
emulator job green.
