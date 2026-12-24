#!/bin/bash
set -eu
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-$ANDROID_HOME/ndk/android-ndk-r27c}"
export ANDROID_NDK_ROOT="$ANDROID_NDK_HOME"
export PATH="$ANDROID_HOME/cmake/3.22.1/bin:$PATH"
export CMAKE_GENERATOR=Ninja
export CMAKE_TOOLCHAIN_FILE_aarch64_linux_android="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake"
export ANDROID_ABI=arm64-v8a ANDROID_PLATFORM=android-31
bin="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/darwin-x86_64/bin"
export CC_aarch64_linux_android="$bin/aarch64-linux-android31-clang" CXX_aarch64_linux_android="$bin/aarch64-linux-android31-clang++"
export AR_aarch64_linux_android="$bin/llvm-ar" CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="$CC_aarch64_linux_android"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384"
export OPUS_NO_PKG=1 OPUS_LIB_DIR="$PWD/rust-core/target/opus-android"
opus=$(find "${CARGO_HOME:-$HOME/.cargo}/registry/src" -path '*/audiopus_sys-0.2.2/opus' -type d -print -quit)
if ! test -f "$OPUS_LIB_DIR/lib/libopus.a"; then
  cmake -G Ninja -S "$opus" -B "$OPUS_LIB_DIR/obj" -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-31 -DCMAKE_INSTALL_PREFIX="$OPUS_LIB_DIR" -DCMAKE_BUILD_TYPE=Release -DCMAKE_POSITION_INDEPENDENT_CODE=ON -DBUILD_SHARED_LIBS=OFF
  cmake --build "$OPUS_LIB_DIR/obj" -j 8 --target install
fi
cargo build --offline --locked -j 7 --target aarch64-linux-android --release --manifest-path rust-core/Cargo.toml
mkdir -p app/src/main/jniLibs/arm64-v8a
cp rust-core/target/aarch64-linux-android/release/libhypercar_core.so app/src/main/jniLibs/arm64-v8a/
