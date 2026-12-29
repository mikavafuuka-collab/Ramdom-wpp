#!/usr/bin/env bash
set -euo pipefail
NDK=${ANDROID_NDK_LATEST_HOME:-$ANDROID_NDK_HOME}
BT=$(ls -d $ANDROID_HOME/build-tools/* | sort -V | tail -1)
JAR=$ANDROID_HOME/platforms/android-35/android.jar
LLVM=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin
rm -rf build && mkdir -p build/{gen,cls,dex,apk/lib/arm64-v8a,apk/lib/armeabi-v7a}
rustup target add aarch64-linux-android armv7-linux-androideabi
export RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=$LLVM/aarch64-linux-android29-clang
export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER=$LLVM/armv7a-linux-androideabi29-clang
cargo build --release --target aarch64-linux-android
cargo build --release --target armv7-linux-androideabi
cp target/aarch64-linux-android/release/librw.so build/apk/lib/arm64-v8a/
cp target/armv7-linux-androideabi/release/librw.so build/apk/lib/armeabi-v7a/
$BT/aapt2 compile --dir res -o build/res.zip
$BT/aapt2 link -o build/base.apk -I $JAR --manifest AndroidManifest.xml --java build/gen \
  --min-sdk-version 29 --target-sdk-version 35 --version-code ${GITHUB_RUN_NUMBER:-1} --version-name 1.0 build/res.zip
javac -source 11 -target 11 -classpath $JAR -d build/cls $(find java build/gen -name '*.java')
$BT/d8 --release --min-api 29 --lib $JAR --output build/dex $(find build/cls -name '*.class')
(cd build/dex && zip -q ../base.apk classes.dex)
(cd build/apk && zip -q -0 -r ../base.apk lib)
$BT/zipalign -f -P 16 4 build/base.apk build/aligned.apk
[ -f debug.keystore ] || keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias k -keyalg RSA -validity 10000 -dname CN=RW
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --out build/RandomWallpaper.apk build/aligned.apk
