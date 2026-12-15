<p align="center">
  <img src="android/app/src/main/res/drawable-nodpi/skykeep_logo.png" alt="DroiCloud logo" width="96" height="96">
</p>

<h1 align="center">DroiCloud</h1>

<p align="center"><strong>你 iPhone 上的备忘录、提醒事项、照片和 iCloud 云盘,在 Android 上。</strong><br>DroiCloud 把 iCloud 保存在你的手机本地,并与 iPhone、iPad、Mac 双向同步。它是原生 Android 应用,核心是 Rust 引擎,不是套了壳的 icloud.com。</p>

<p align="center">没有 DroiCloud 服务器 · 免费开源 · 仅支持 Android</p>

<p align="center">
  <a href="https://github.com/jecozh/DroiCloud/releases/latest"><strong>下载</strong></a> ·
  <a href="#安装">安装</a> ·
  <a href="#安全吗">安全吗?</a> ·
  <a href="#从源码构建">从源码构建</a>
</p>

<p align="center">
  <a href="https://github.com/jecozh/DroiCloud/releases/latest"><img src="https://img.shields.io/github/v/release/jecozh/DroiCloud?style=flat-square&labelColor=1c1c1e&color=2f9bff&label=release" alt="最新版本"></a>
  <img src="https://img.shields.io/badge/Android-10%2B%20·%20arm64-2f9bff?style=flat-square&labelColor=1c1c1e" alt="Android 10+ arm64">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-2f9bff?style=flat-square&labelColor=1c1c1e&color=2f9bff" alt="GPL-3.0"></a>
</p>

<p align="center"><sub>这是一个独立的 iCloud 客户端,与 Apple 无关,也未获得 Apple 认可。</sub></p>

<p align="center">
  <img src="docs/media/android/droicloud-home.jpg" width="190" alt="首页:账号和各项服务的同步状态">
  <img src="docs/media/android/droicloud-notes.jpg" width="190" alt="备忘录:置顶的在最前">
  <img src="docs/media/android/droicloud-photos.jpg" width="190" alt="照片:按月浏览资料库">
  <img src="docs/media/android/droicloud-drive.jpg" width="190" alt="iCloud 云盘:文件夹与文件">
</p>

<p align="center"><sub>截图使用虚构的演示数据,不是任何人的真实内容。</sub></p>

## 它能做什么

- **云盘**:浏览、预览、上传、下载 iCloud 云盘,并出现在系统的“文件”应用里。
- **照片**:按月浏览资料库、相簿、共享资料库、实况照片和视频;“已隐藏”相簿需要生物识别或锁屏验证后才能打开。
- **备忘录**:清单、表格,与 Apple 自己的 CRDT 合并,两台设备同时输入也不会丢内容。
- **提醒事项**:列表、分组、子任务、提醒通知。
- **联系人、日历**:你的 iCloud 联系人和日历直接出现在 Android 自带的“通讯录”和“日历”里,双向同步。
- **离线优先**:界面读取的是本地 SQLite 资料库,而不是网络,所以有没有网都能立刻打开。
- **你的修改立即可见**,通过发件箱按顺序发出,离线时暂存,重复发送也安全。
- 来自 iPhone 的改动通过 Apple 自己的推送通道到达,不轮询。

## 安装

1. 打开[最新发布页](https://github.com/jecozh/DroiCloud/releases/latest)。
2. 下载 `DroiCloud-<版本>-android.apk`(或固定链接 [DroiCloud-android.apk](https://github.com/jecozh/DroiCloud/releases/latest/download/DroiCloud-android.apk),两者内容完全相同)。
3. 在手机上安装,按提示允许“安装未知来源应用”。

要求:Android 10 或更高,64 位 ARM(arm64)。

校验:发布页的 `SHA256SUMS-android.txt` 列出了每个文件的 SHA-256。APK 由本仓库的 GitHub Actions 构建并签名,签名证书的 SHA-256 指纹是:

```
77:1F:81:19:30:3D:90:46:97:4E:70:0A:30:C0:17:A8:4C:23:57:E4:70:50:4A:B0:4B:49:66:A7:27:28:72:56
```

可以用 `apksigner verify --print-certs DroiCloud-android.apk` 核对。

应用内更新只检查本仓库的发布页(`jecozh/DroiCloud`)。

### 登录

<p align="center">
  <img src="docs/media/android/droicloud-welcome.png" width="220" alt="DroiCloud 欢迎页:您的 iCloud,在 Android 上">
</p>

用你的 Apple 账户登录,并在 iPhone、iPad 或 Mac 上批准,与 icloud.com 一样。各个应用会随着资料库到达逐步填充。

如果开启了“高级数据保护”,请先打开 **允许在网页上访问 iCloud 数据**(iPhone:设置 › 你的名字 › iCloud)。

## 安全吗?

简短回答:它只在你的手机上运行,代码开源,只与 Apple 通信(以及每天一次向 GitHub 检查更新)。没有 DroiCloud 服务器,没有账号,没有统计。

- **登录怎么做?** 和 icloud.com 一样:Apple 账户密码,加上在你的 iPhone 上批准的验证码。Apple 的 SRP 登录在 Rust 里重新实现,所以密码本身不会在网络上发送,而是向 Apple 证明你知道它。
- **会保存我的密码吗?** 会,保存在 Android Keystore 中,不在别处。Apple 每隔几天会让网页会话失效,这样 DroiCloud 才能不打扰你地重新登录。退出登录会删除它。
- **数据会发到别处吗?** 不会。引擎的 DNS 解析器不会解析任何不属于 Apple 的主机。
- **会导致账号被锁吗?** 它的设计就是避免这一点:密码被拒后每次重试等待更久,等待时间重启后仍然保留;一旦 Apple 说账号被锁或被限速,就立刻停止。
- **Apple 改了东西怎么办?** 同步可能暂停,直到发布更新。你的资料库在本机,应用仍可打开。
- **从哪里下载?** 只从本仓库的发布页下载。每个发布版由 GitHub Actions 构建,带 SHA-256 校验,并用上面的证书签名。

## 与上游的关系

DroiCloud 派生自 [YashwanthKamireddi/Skykeep](https://github.com/YashwanthKamireddi/Skykeep)(GPL-3.0),引擎和大部分应用代码来自该项目,版权归原作者。本仓库只发布 Android 版,并做了这些改动:

- 独立的应用 ID `io.github.jecozh.droicloud`、独立的签名密钥和名称 DroiCloud。因此它与上游的 Skykeep 是两个不同的应用,可以并存,但不能互相覆盖更新。
- 更新来源改为本仓库的发布页。
- 新的图标:启动器图标和应用内的各个入口图标。
- 照片界面的改进,以及“已隐藏”相簿解锁时的崩溃修复(已提交上游,[PR #673](https://github.com/YashwanthKamireddi/Skykeep/pull/673))。

代码内部仍沿用 `skykeep` 作为包名和部分资源名,这是为了与上游保持易于合并。桌面端与网页端的代码仍在仓库里,但本仓库不构建也不发布它们。

## 从源码构建

需要 JDK 17、Android SDK 与 NDK、Rust(含 `aarch64-linux-android` 目标)和 `cargo-ndk`。

```sh
cd android
./gradlew :app:assembleRelease     # Windows 用 gradlew.bat
```

产物是 `android/app/build/outputs/apk/release/app-release-unsigned.apk`,需要自行用 `zipalign` 与 `apksigner` 签名。仅用于自己试用时,也可以使用调试签名构建。

发布流程:推送形如 `v0.2.3` 的标签,[`android-release.yml`](.github/workflows/android-release.yml) 会构建、用仓库密钥 `ANDROID_KEYSTORE` 与 `ANDROID_KEYSTORE_PASSWORD` 签名,并创建发布。

## 参与

欢迎提交问题与改进。请在 [Issues](https://github.com/jecozh/DroiCloud/issues) 里反馈;提交之前请参考 [CONTRIBUTING.md](.github/CONTRIBUTING.md)。安全问题请见 [SECURITY.md](.github/SECURITY.md)。

## 许可证

DroiCloud 是自由开源软件,遵循 [GPL-3.0](LICENSE)。

Copyright (C) 2026 Yashwanth Kamireddi(Skykeep 原作者)及 DroiCloud 贡献者。DroiCloud 是独立应用,并非由 Apple Inc. 制作或认可。Apple、iCloud、iPhone、iPad 和 Mac 是 Apple Inc. 在美国及其他国家和地区注册的商标。
