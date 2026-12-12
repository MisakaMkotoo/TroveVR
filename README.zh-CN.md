<h1 align="center">Trove VR</h1>

<p align="center"><b>运行在 PICO 空间里的网易云音乐第三方客户端</b><br />Trove 的 PICO Spatial 适配版：空间窗口、Augment 副窗播放器、本地曲库与在线流媒体。</p>

<p align="center">
<img src="https://img.shields.io/badge/license-GPLv3-orange" alt="License: GPL-3.0" />
<img src="https://img.shields.io/badge/platform-PICO%20Spatial%20SDK%206.3.4-3DDC84" alt="PICO Spatial SDK 6.3.4" />
<img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF" alt="Kotlin + Compose" />
<img src="https://img.shields.io/badge/version-1.4.0--beta-blue" alt="Version 1.4.0-beta" />
</p>

<p align="center"><a href="README.md">English</a> · <a href="README.zh-CN.md">简体中文</a></p>

> [!IMPORTANT]
> Trove VR 是个人维护的非官方项目，与网易云音乐、Apple、PICO 均无关联，也未获得其授权或认可。
> 在线功能依赖第三方接口，可能随时失效；请优先使用正版服务。
> 应用无广告、无统计上报；除网易云接口本身外不向任何服务器上传数据，登录凭据只保存在本机。

## 与手机版的区别

- 基于 **PICO Spatial SDK 6.3.4**（BOM `com.pico.spatial`）以空间窗口应用运行，默认窗口尺寸 1200×720dp，可缩放调整。
- **Augment 副窗播放器**：全屏播放器可收进右侧 Augment 窗口，边听边浏览主界面。
- 空间 UI：PICO Spatial Compose 组件、悬停抬升（3D hover lift）、检查（inspect）模式与窗口内弹层宿主。
- 包名 `com.mashiro.trove.vr`，与手机版 `com.mashiro.trove` 可共存。

## 功能

### 网易云音乐

- 登录：扫码、手机号 + 密码、短信验证码；请求走官方 eapi 指纹，可切换网页兼容模式。
- 首页：每日推荐、私人雷达、心动模式、推荐歌单；发现：歌单广场、新碟上架、歌手榜。
- 搜索热词与联想；歌单链接导入、创建编辑、收藏、排序与隐私设置。
- 云盘、听歌足迹、歌手详情、专辑收藏、相似歌曲、评论。
- 「喜欢」与本地收藏分离；在线播放试听片段照播并提示，取流失败分类重试。
- 下载：多档音质、自定义目录、通知进度；Wi-Fi 下歌单自动缓存。

### 本地曲库

- 扫描设备音频，按曲目、艺人、专辑、流派、作曲家、文件夹、歌单浏览与搜索。
- 最近添加、重复清理、隐藏 40 秒以下音频、智能歌单规则。
- 自定义歌单封面与艺人图片；M3U 导入导出、NCM 解码导入；批量多选。

### 播放引擎

- 自研 FFmpeg + AAudio JNI：FLAC、MP3、M4A/AAC、OGG、Opus、WAV、AIFF、APE、WavPack、DSF/DFF、WMA 等。
- 无缝衔接与最长 12 秒交叉渐变；WSOLA 0.5×–2.0× 变速；A-B 复读；睡眠定时。
- 10 段均衡器与配置档；BS.1770 LUFS 动态音量标准化；队列与随机/循环。

### 歌词

- 逐字（yrc）卡拉 OK、翻译、罗马音、对唱分边、间奏三点。
- 来源：网易云 → AMLL → LRCLIB → 酷狗，顺序与开关可配，按曲记忆。
- 缺少逐字时可用 ONNX 模型本地强制对齐（中 / 英 / 日），模型按需下载。
- 系统歌词、独立歌词通知、LRC 导出与偏移校准。

### 界面与数据

- Apple Music 风格视觉：玻璃与模糊、动态背景、五种播放主题、自适应取色与字体颜色。
- 12 种界面语言、深浅色、减少透明度。
- 数据分析：曲库增长、音质分布、流派分布、热力图、足迹时间线与年度报告（全部本地统计）。
- 电脑音乐库同步（局域网 / 组网 / 公网，配对码 + 证书指纹）、备份导出恢复。

## 下载

从 [Releases](https://github.com/MisakaMkotoo/TroveVR/releases) 下载 APK。当前版本：**1.4.0-beta**（`TroveVR-v1.4.0-beta_arm64-v8a.apk`）。

要求：**PICO 一体机 + 支持 Spatial SDK 6.3.4 的系统**（PICO OS 6），arm64-v8a。所有版本使用同一签名密钥，后续可直接覆盖安装；若提示签名冲突，说明旧包来自其他签名，需要先卸载。

安装：

```bash
adb install -r TroveVR-v1.4.0-beta_arm64-v8a.apk
```

安装后从应用库启动；应用默认以 1200×720dp 空间窗口打开，可缩放、移动。

## 技术栈

- Kotlin Multiplatform：`androidApp` + `sharedLogic`，Compose Multiplatform 1.11.1 / Material3。
- PICO Spatial SDK 6.3.4（`com.pico.spatial` BOM，Volcengine 制品仓库）。
- 原生播放内核：FFmpeg 8.1.2 + AAudio（JNI），OpenSSL 3.0.x。
- ONNX Runtime 1.32.0 用于歌词强制对齐。
- 工具链：Kotlin 2.4.10、AGP 9.3.1、Gradle 9.5.0、JDK 21、NDK 30.0.16248370、`compileSdk 37` / `targetSdk 36` / `minSdk 31`。

## 构建

环境要求：

- JDK 21
- Android SDK 37（`compileSdk = 37`，`targetSdk = 36`，`minSdk = 31`）
- Android NDK 30.0.16248370
- 可访问 Volcengine 制品仓库（PICO Spatial SDK 由 `settings.gradle.kts` 配置）
- 使用仓库自带的 Gradle wrapper

FFmpeg 与 ONNX Runtime 的预编译 `.so` 不随仓库分发（`androidApp/src/main/jniLibs/` 已在 `.gitignore` 中）。首次构建前先生成：

```bash
bash scripts/build-ffmpeg-android.sh all
bash scripts/build-onnxruntime-android.sh
```

然后：

```bash
# 调试包
./gradlew :androidApp:assembleProdDebug

# 发布包（需要签名环境变量）
export MOBILE_KEYSTORE_FILE=/path/to/keystore
export MOBILE_KEYSTORE_PASSWORD=...
export MOBILE_KEY_ALIAS=...
export MOBILE_KEY_PASSWORD=...
./gradlew :androidApp:assembleProdRelease
```

未配置签名环境变量时，release 包会退回 debug 签名，仅适合本地测试。

## 项目结构

```text
androidApp/     Android / PICO 应用（Spatial UI、播放服务、网易云、同步）
sharedLogic/    共享的播放队列与曲库模型
scripts/        FFmpeg / OpenSSL / ONNX Runtime 构建脚本与工具脚本
tools/          字体子集、罗马化数据
licenses/       第三方许可证全文
brand/          应用图标源文件
fastlane/       应用商店元数据
```

## 上游与致谢

Trove VR 是 [Trove](https://github.com/MisakaMkotoo/Trove) 的 PICO Spatial 适配版本；Trove 最早由 **Tune**（作者 [exodi_dio](https://github.com/Exodi-dio)，GPL-3.0）这个本地播放器起步，后重做为网易云音乐第三方客户端。

- 界面设计语言源自 [Airmedy](https://github.com/misa198/airmedy)（GPL-3.0）。
- 部分艺人页交互参考 [BitChord](https://github.com/kushagrasinghx/BitChord)（GPL-3.0）。
- 歌词强制对齐管线与 ONNX 模型参考 [MeloX-Android](https://github.com/lladlam/MeloX-Android)（GPL-3.0）。
- 网易云接口、歌词来源择优与请求指纹等实现参考 [MeiloX](https://github.com/MeiloX/MeiloX)（GPL-3.0），未直接复用其代码。
- 玻璃动效参考 Glasmio（NEORUAA）与 AndroidLiquidGlass（Kyant0）；封面流动背景基于 Kawarp（Better Lyrics）管线；NCM 解码参考 ncmdump。
- 第三方组件与来源的完整清单见 [NOTICE](NOTICE)。

## 许可证

本项目使用 **GNU General Public License v3.0（GPLv3）**，详见 [LICENSE](LICENSE)。
作为 GPLv3 衍生作品，分发修改版时需保留版权声明与许可证，并提供对应源码。
