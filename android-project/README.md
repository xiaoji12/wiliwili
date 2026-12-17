# wiliwili for Android

Android 版 wiliwili。基于 borealis 自带的 Android 后端（SDL2 + OpenGL ES 3 +
libromfs），**wiliwili 主体源码不需要为 Android 做任何改动**。

产物是一个包含 `armeabi-v7a` / `arm64-v8a` / `x86_64` 三个 ABI 的通用 APK。

## 手柄支持

全部由 borealis 的 SDL 后端提供
（`library/borealis/library/lib/platforms/sdl/sdl_input.cpp`），无需额外代码：

| 输入 | 实现 |
| --- | --- |
| DPAD / A / B / X / Y / LB / RB / Start / Select | `SDL_BUTTONS_MAPPING` 逐项映射到 `BUTTON_*` |
| 左右摇杆 | `SDL_CONTROLLER_AXIS_LEFTX/LEFTY/RIGHTX/RIGHTY`，死区 `16383.5f` |
| LT / RT 扳机 | `SDL_CONTROLLER_AXIS_TRIGGERLEFT/RIGHT`，死区 `3276.7f` |
| 震动 | `SDL_GameControllerRumble` |
| 有线手柄 | 清单声明 `android.hardware.usb.host` |
| 蓝牙手柄 | 清单声明 `android.hardware.bluetooth` |

清单里同时声明了 `android.hardware.gamepad`（`required="false"`），
所以带手柄的设备会被正确识别，手机也不会被过滤掉。

## 遥控器支持

Android TV 遥控器有两种上报方式，**两条路径都已打通**：

1. **遥控器声明了 `SOURCE_DPAD`**（绝大多数 Android TV 遥控器）
   → SDL 把它当摇杆处理，走 `SDLControllerManager.getButtonMask()`：

   | Android 键 | SDL 手柄键 | borealis |
   | --- | --- | --- |
   | `KEYCODE_DPAD_UP/DOWN/LEFT/RIGHT` | `DPAD_*` | `BUTTON_UP/DOWN/LEFT/RIGHT` + `BUTTON_NAV_*` |
   | `KEYCODE_DPAD_CENTER` | `A` | `BUTTON_A` |
   | `KEYCODE_BACK` | `B` | `BUTTON_B` |
   | `KEYCODE_MENU` | `START` | `BUTTON_X` |

2. **遥控器只有 `SOURCE_KEYBOARD`**
   → 走键盘路径，borealis 里有一段带注释的
   `// Android tv remote control` 代码把 `SDL_SCANCODE_UP/DOWN/LEFT/RIGHT`
   并入 `BUTTON_NAV_*`，`MENU → BUTTON_X`，`AC_BACK → BUTTON_B`。
   这条路径下 `KEYCODE_DPAD_CENTER` 会被 SDL 翻译成 `SDL_SCANCODE_SELECT`，
   而 borealis 不消费这个 scancode，所以 `WiliwiliActivity` 在
   `dispatchKeyEvent` 里把它改写成 `KEYCODE_ENTER`
   （→ `SDL_SCANCODE_RETURN` → `BUTTON_A`）。

**媒体键**在两条路径里都没有被覆盖：SDL 把 `KEYCODE_MEDIA_*` 映射成
`SDL_SCANCODE_AUDIO*`，borealis 不消费。`WiliwiliActivity` 把它们改写成
wiliwili 的默认快捷键（见 `config_helper.cpp`）：

| 遥控器按键 | 改写为 | wiliwili 默认快捷键 |
| --- | --- | --- |
| 播放 / 暂停 | `KEYCODE_SPACE` | `shortcut_video_pause` = `space` |
| 快进 | `KEYCODE_RIGHT_BRACKET` | `shortcut_forward` = `]` |
| 快退 | `KEYCODE_LEFT_BRACKET` | `shortcut_rewind` = `[` |

> 改写只发生在 `dispatchKeyEvent`，且 DPAD_CENTER 那一条会先用
> `SDLControllerManager.isDeviceSDLJoystick()` 判断，避免影响手柄本身
> 走摇杆路径的按键。

## 在 Android TV 上使用

APK 声明了 `LEANBACK_LAUNCHER`，并带一张 320×180 的 `tv_banner`
（`res/drawable-xhdpi/tv_banner.png`），因此会出现在 Android TV 的首页。
`android.software.leanback` 是 `required="false"`，手机同样可以安装。

## 构建

CI 走 `.github/workflows/android.yml`（GitHub Actions，`ubuntu-24.04`）。
本地构建需要 Android SDK + **NDK r26.1.10909125** + CMake 3.22.1：

```bash
# 1. host 侧工具：把 resources/ 打包进 .so
cd library/borealis && bash build_libromfs_generator.sh
cp libromfs-generator ../../libromfs-generator && cd ../..

# 2. 预编译 libmpv + mpv 头文件
bash .ci/prepare_mpv.sh

# 3. 签名用的 keystore（口令是公开的，仅用于让 APK 可安装）
keytool -genkeypair -v \
  -keystore android-project/app/wiliwili.jks -storetype JKS \
  -storepass wiliwili -keypass wiliwili \
  -alias wiliwili -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=wiliwili-android, OU=wiliwili, O=wiliwili, L=NA, S=NA, C=CN"

# 4. 构建
cd android-project && ./gradlew assembleRelease
```

### 为什么必须是 NDK r26

SDL 2.28 调用 `ALooper_pollAll()`，该符号在 NDK r27 中被移除。
`build.gradle` 里 `ndkVersion "26.1.10909125"` 就是这个原因。

### 16 KB 页对齐

`jni/CMakeLists.txt` 里加了 `-Wl,-z,max-page-size=16384`，
以适配 Android 15+ 的 16 KB 内存页内核。

### 为什么 libc++_shared.so 必须用 AAR 里那份（不能省）

`.ci/prepare_mpv.sh` 会把 libmpv AAR 里的 `libc++_shared.so` 一并取出，
再由 `.ci/align_libcxx.sh` 覆盖掉 NDK r26 sysroot 里的同名文件
（AGP 是从那里取 STL 打进 APK 的）。**两个独立原因，缺一不可：**

**1. 符号完整性（更严重）**

预编译的 `libmpv.so` 是从更新的 NDK 编出来的，它的未定义符号里有：

```
std::__ndk1::__from_chars_floating_point<double>(...)
std::__ndk1::__from_chars_floating_point<float>(...)
```

这是 libc++ 18 才导出的浮点 `from_chars` 实现。**NDK r26 的 libc++ 不导出它**，
所以 APK 里若用 NDK 那份，`libmpv.so` 在加载/首次调用时无法解析这两个符号。

用符号表实测（`_research/check_libcxx_swap.py`）：

| 库 | 对 NDK r26 libc++ 缺失 | 对 AAR libc++ 缺失 |
|---|---|---|
| `libmpv.so` | **2** | **0** |
| `libwiliwili.so`（本项目编译） | 0 | 0 |
| `libSDL2.so`（本项目编译） | 0 | 0 |

`armeabi-v7a` / `arm64-v8a` / `x86_64` 三个 ABI 结论一致。
（`__cxa_atexit` / `__cxa_finalize` 由 bionic libc 提供，两份 libc++ 都不导出，不算缺口。）

**2. 16 KB 页对齐**

| 库 | AAR 版对齐 | NDK r26 版对齐 |
|---|---|---|
| `libc++_shared.so`（arm64-v8a） | `0x4000` | `0x1000` |
| `libc++_shared.so`（x86_64） | `0x4000` | `0x1000` |

CI 里 `Verify APK` 会强制检查：APK 里的 `libc++_shared.so` 必须与 AAR 那份
**字节一致**，且所有 64 位 `.so` 的 LOAD 段 `p_align` 必须都是 `0x4000`，
另外还会用 `nm` 确认 `__from_chars_floating_point` 确实被导出。

### 为什么用 mbedtls 而不是 OpenSSL

NDK 不自带 OpenSSL。`jni/CMakeLists.txt` 用 `FetchContent` 把
mbedtls 3.5.2 编成静态库，并预置 `MBEDTLS_INCLUDE_DIRS` /
`MBEDTLS_LIBRARY` / `MBEDX509_LIBRARY` / `MBEDCRYPTO_LIBRARY`
四个变量（cpr 和 curl 的 `FindMbedTLS.cmake` 用的就是这四个名字），
`build.gradle` 再用 `-DCPR_FORCE_MBEDTLS_BACKEND=ON` 跳过 cpr 的
SSL 后端自动探测，避免不同 runner 上探测结果不一致。

## 第三方组件

见仓库根目录 `CREDITS.md`。

## v1.6.4-cn：空降助手服务端自选与测速

从 v1.6.4-cn 起，空降助手（SponsorBlock）支持在设置页切换服务端并测速：

- 设置 → 应用设置 → 空降助手 → **服务端地址**：可在
  `https://bsbsb.top`（默认）与 `http://103.236.70.57:9876` 之间切换；
- **测速并查看延迟**：并行测量两个服务端的响应延迟，并标出最快节点。

选择保存在 `player_sponsor_server`，切换后立即生效，无需重启。

## v1.6.5-cn：Android 14–17 / HyperOS 4.0 启动修复与 Linux 稳定性修复

- **Android 启动修复**：
  - `main.cpp` 在 Android 下引入 `<SDL2/SDL_main.h>`，确保 `libwiliwili.so` 正确导出 `SDL_main` 入口符号；
  - `ProgramConfig::getConfigDir()` / `getHomePath()` 在 Android 下改用 `SDL_AndroidGetInternalStoragePath()`，修复因 `getenv("HOME")` 为空导致的启动即崩溃；
  - 修复 `HIDDeviceManager` 在 Android 12–17（`targetSdkVersion 34`）下因 `registerReceiver` 缺少 `RECEIVER_EXPORTED`、缺少 `BLUETOOTH_CONNECT` 权限检查及隐式可变 `PendingIntent` 触发的 `SecurityException` / `IllegalArgumentException`；
  - 修复 `SDLSurface` 在 Android 16/17 与 HyperOS 4.0 忽略横屏锁定时因跳过 `mIsSurfaceReady` 导致的黑屏无法启动；
  - 启动时从 `AndroidCAStore` 导出系统根证书供 `libcurl + mbedtls` 使用，修复 Android 14+ 证书迁移至 Conscrypt APEX 后的 HTTPS 校验；
  - 加固 `PlatformUtils` / `BorealisHandler` 的空指针与异常保护，避免 JNI 未捕获异常中止进程。
- **Linux 稳定性修复**：
  - 全部 37 处非主线程 `ASYNC_RELEASE` / `ASYNC_RETAIN` 回调切回主线程，消除多并发网络请求下的竞争与双重释放；
  - 修复播放页「稍后再看」异步回调未绑定生命周期保护导致的关闭页面后悬空指针崩溃；
  - 修复 `ImageHelper` 使用 `downloaded_bytes` 解码越界、工作线程调用 `ptrUnlock()` / `describe()` 及退出时序问题；
  - 修复 `MPVCore` 清理/重启竞态、GLFW Wayland/X11 双端句柄传参及 `wbi.cpp` / `WebMask` / `LiveDanmaku` / `SponsorBlock` 多线程安全问题。

## v1.6.6-cn：Android 体验修复、空降助手完善与全量异步安全加固

- **Android 修复**：
  - 固定 Release 签名密钥库（`android-project/app/wiliwili.jks`，支持通过 `ANDROID_KEYSTORE_BASE64` Secret 覆盖），后续版本支持直接覆盖安装升级；
  - 在 `MPVCore` 初始化前动态调用 `av_jni_set_java_vm` 注入 `JavaVM*`，并将 Android 默认硬解方案设为 `mediacodec-copy`（默认开启硬解并启用 `hwdec-codecs=all`），降低发热与耗电；
  - 在 `WiliwiliActivity` 中配置刘海/挖孔屏全屏延伸（`LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` / `SHORT_EDGES`），消除横屏视频黑边。
- **空降助手（SponsorBlock）修复**：
  - 修复多分 P 视频共享 BV 号导致的跨分 P 误跳，请求与过滤按 `cid` 隔离；
  - 将跳过冷却计时从视频时间改为单调时钟 `steady_clock`，回拖进度条后仍可正常自动跳过；
  - 修复进度条彩条在 `duration` 尚未就绪时被吞掉的问题，支持设置开关即时生效与切换/关闭视频时自动清理；
  - 正确保留并渲染 `poi`（精彩时刻）高亮节点，且不触发自动跳过。
- **Linux & Android 通用稳定性修复**：
  - 为剩余 13 个未受保护的 Presenter（推荐/热门/排行榜/每周必看/入站必刷/直播/番剧/影视/动态/收藏/历史/稍后再看/个人页）补齐 `ASYNC_RETAIN` / `ASYNC_RELEASE` 主线程派发，并移除 Fragment 中多余的裸 `[this]` `brls::sync`，同时修复 `MineCollectionRequest` 页码不匹配时漏掉 `UNSET_REQUEST` 的问题；
  - 为 `DLNAActivity` 增加原子存活标记，防止退出投屏页面后异步回调访问已销毁的 `VideoView`；
  - 修复应用内更新检查指向本仓库 `xiaoji12/wiliwili`，移除短版本号直接退出应用的异常逻辑，并改用严格语义化版本比较与原子防重入。
- **CI 流程优化**：
  - 关闭上游多平台 `build.yaml` 的 `push`/`pull_request` 自动触发，仅保留手动触发；
  - `release-cn.yml`（Linux Flatpak）与 `android.yml`（Android APK）改为推送 `v*-cn` 标签时自动触发并按标签名发布产物。
