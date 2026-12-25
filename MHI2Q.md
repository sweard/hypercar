# Audi MHI2Q 适配与测试

本 fork 从 [HyperCar v0.1.0.718](https://github.com/fw867/hypercar/tree/v0.1.0.718) 开始，面向运行 [luka-dev MHI2Q-2026-12-19](https://github.com/luka-dev/mib2q-carplay-rgi/releases/tag/MHI2Q-2026-12-19) 的 MHI2Q 车机。目标车型为奥迪 S4 B9。版本 0.1.0.721，应用名 HyperCar MHI2Q，包名 `io.github.hypercar.zole`。README 中的官方 APK 链接指向上游发布页。

**0.1.0.721 待实车复测左侧小地图。** 0.1.0.720 的实车日志显示，Sport 布局把安全区移到左侧后，高德仍按全屏取景。新版仅在 MHI2Q 自绘模式识别到 luka-dev 的三档 Sport 安全区时，按左侧窗口重新取景。视频画布、全屏和 Classic 取景、帧率及滚轮逻辑保持不变。

停车时用 VIEW 从全屏切到左侧小地图再切回，分别检查高德卡片和全屏导航的车标、底栏及地图边缘。Compact 档的画布仍为 1920×720。左侧安全区为 `[144, 116, 464, 392]` 时，GPU 日志应显示 `area=752x600`，切回全屏应恢复 `area=1920x720`。

## 构建

按[上游构建文档](docs/BUILD.md)准备 Android SDK 35、NDK r27c、Rust stable 和 Android ARM64 目标。在仓库根目录运行以下命令可构建本地调试包。

```bash
rustup target add aarch64-linux-android
cargo install cargo-ndk --locked
(cd rust-core && cargo ndk -t arm64-v8a -o ../app/src/main/jniLibs build --release --locked)
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。正式构建请自行配置签名，保管好本地密钥。后续覆盖安装需使用兼容的签名。

macOS 上也可使用本仓库的 [NDK 构建脚本](build-mhi2q-macos.sh) 代替上面的 cargo-ndk 构建步骤。该脚本使用 `ANDROID_HOME`、SDK 内的 CMake 3.22.1 和 Ninja。若 NDK 未安装在 `$ANDROID_HOME/ndk/android-ndk-r27c`，请设置 `ANDROID_NDK_HOME`。

```bash
cargo fetch --locked --manifest-path rust-core/Cargo.toml --target aarch64-linux-android
bash build-mhi2q-macos.sh
```

## 停车时测试

1. 本包可与官方版并存。先关闭其他版本的上车自动连接，单独为本包授权 Shizuku 并按首页提示授予连接权限。音乐卡片需要通知使用权。
2. 在「设置 → 我的车机」确认档案为 Audi MHI2Q，在「画面与声音」选择自绘车机 UI 和高德地图。新装默认 15 FPS。复测时断开投屏，选择 30 FPS，保留左滚轮和中控旋钮的默认分工。
3. 在车机上开启 Wireless CarPlay、Maps on Cluster 和 Route Guidance。Cluster Scale 先选 Standard。仪表需要有完整地图布局，详见 [luka-dev 硬件要求](https://github.com/luka-dev/mib2q-carplay-rgi/blob/MHI2Q-2026-12-19/README.md#L274-L278)。
4. 确认中控画面与音频，检查 MMI 旋钮的旋转、按压、返回和四向操作。开启高德导航，切到仪表地图，检查 VIEW 切换和方向盘左滚轮的正反向缩放。最后验证熄火后重连。
5. 保持地图有变化至少 30 秒。可在停车时用模拟导航或平移地图测试。检查车标与仪表底栏的间距，分别测高德卡片和全屏。若出现发热或卡顿，切回 15 FPS。
6. 如果左滚轮无响应，断开投屏后在「设置 → 我的车机 → 全屏高德 · 中控旋钮」选择「缩放地图」。重连后进入全屏高德，试转中控旋钮。它与方向盘左滚轮使用相同的高德手势。首页、浮层和通话控件保留原有焦点操作。切回「切换焦点」可恢复原有行为。
7. 在「诊断」点「导出」，保存本次日志。无需清除配对。

## 适配范围与诊断

| 功能 | 行为与日志 |
| --- | --- |
| 无线连接 | 保留通用协议流程，优先使用车机通告的地址与端口。普通回退按 5000、7000 尝试，旧版单次网关拨号首选 5000。查看 `AirPlay 目标`。 |
| 仪表识别 | 针对旧版主屏描述缺少 `type` 的情况，仅接受两块屏、主屏 UUID 合法且不同于指定的 luka-dev 仪表、仪表为 type 111、标识一致的组合。保留原有认证和副屏授权。查看 `MHI2Q: accepted stock210` 和 `CLUSTER: /info`。 |
| 帧率 | 15/30 FPS 控制自绘仪表的取图节奏和编码上限，受车机上报值约束。Car+ 保持原策略。查看 `cadence=live`、`SETUP type111` 和 `type111 progress` 的 `avg_write_fps`。后者是手机发往仪表的视频写出均值，不能代替仪表显示帧率。 |
| 车标位置 | MHI2Q 自绘地图在原裁剪范围内向下取景，让车标上移约画面高度的 11%，空间不足时以地图实际边界为限。高德和中控的比例尺不变。 |
| 左滚轮 | 已授权的仪表收到 `changeMapZoomLevel` 后，通过高德虚拟屏的双指手势执行缩放。0 放大，1 缩小。中控与仪表共用地图视角。快速滚动时合并积压命令。切页或地图失效时取消。查看 `MHI2Q: zoom rx` 的 `queued` 或 `rejected`。随后 `source=roller` 表示左滚轮，`source=mmi` 表示可选中控旋钮。`sent=true` 只确认手势派发。 |
| 中控旋钮 | 沿用原有 HID 焦点映射。第三方应用能否选中每个控件仍取决于其键盘焦点支持。查看 `HID-KEY`。 |

提交反馈前请隐藏热点凭据、设备标识、位置和个人信息。
