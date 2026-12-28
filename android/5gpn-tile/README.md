# 5GPN DNS 磁贴 0.1.6 Mono

独立的 Android 10+ 手动开关。本地测试签名包位于 dist/5GPN-Tile-debug.apk。无需 Root，不联网，不监听切网。只在手动操作时修改系统全局专用 DNS。没有自动故障回退。

**0.1.6 测试版** · [下载 APK](https://github.com/trizomx/5GPN-Next/releases/download/tile-v0.1.6/5GPN-Tile-0.1.6.apk) · [磁贴源码 ZIP](https://github.com/trizomx/5GPN-Next/releases/download/tile-v0.1.6/5GPN-Tile-0.1.6-source.zip) · [SHA-256 校验文件](https://github.com/trizomx/5GPN-Next/releases/download/tile-v0.1.6/SHA256SUMS)

原始安装包使用本地调试签名。校验值和签名信息见下方。自行构建的 APK 使用你的本地密钥，签名不同时无法直接覆盖安装。

<img src="screenshots/settings.png" width="260" alt="未授权时的设置页"> <img src="screenshots/icon.png" width="260" alt="切换桌面图标确认框">

## 首次使用

1. 安装 APK。打开「5GPN DNS」，在点亮档填入实际 5GPN DoT 主机名，不要带协议、端口或路径。熄灭档默认是腾讯 dot.pub。两个档位均可选择指定主机名、自动或关闭专用 DNS。两档须不同。
2. 保存配置。保存本身不切换 DNS。
3. 在电脑上通过 ADB 向已连接的手机授权。WRITE_SECURE_SETTINGS 允许修改多项系统设置，超出 DNS 范围。授权后可以关闭 USB 调试。

```sh
adb shell pm grant io.github.trizomx.dnstile android.permission.WRITE_SECURE_SETTINGS
```

4. 在应用中点击「添加到控制中心」，也可下拉控制中心编辑并添加 5GPN。轻点切换，长按配置。若手机未响应长按，直接打开应用图标。
5. 第一次切换后在系统「专用 DNS」中核对主机名。当前设置匹配点亮档时，再点就切到熄灭档。其他状态下点击会应用点亮档。颜色仅表示系统设置匹配，不表示 DNS 服务可达。

## 恢复与卸载

如果断网，请在系统设置中搜索「专用 DNS」并选「自动」。移除磁贴、撤销授权或卸载应用都不会自动恢复系统 DNS。先恢复，再按需撤权。

```sh
adb shell pm revoke io.github.trizomx.dnstile android.permission.WRITE_SECURE_SETTINGS
```

## 下载校验

下载 APK、磁贴源码 ZIP 和 SHA256SUMS 到同一目录，在该目录运行 `shasum -a 256 -c SHA256SUMS`。七个版本的签名证书 SHA-256 指纹相同。

```text
3c2dd419055b858d964bb63e6ad55604ebae0c181f25e470788b1feaf599fefd
```

## 构建与验证

进入 `android/5gpn-tile`，在 macOS 用 JDK 21、Android SDK 平台 android-37.0 和 build-tools 36.0.0 执行 ./build.sh。首次构建会创建本机专用调试密钥 ~/.android/5gpn-tile-debug.p12。请勿用该调试密钥发布正式版本。

旧版 0.1.0 在隔离的 Android 17 模拟器上以 dns.quad9.net 代替尚未部署的 5GPN 域名。确认保存不切换，点亮和熄灭分别写入指定域名与 dot.pub，进程回收后可以切换，长按磁贴打开配置，熄灭档改为自动后写入 opportunistic，撤权后点击打开授权说明。未测试真实专网连通性、腾讯服务可达性或澎湃 OS 1 真机。

## 0.1.6 使用说明

设置页打开或恢复时会将当前桌面图标同步到最近任务。部分系统可能仍显示应用默认图标。尚未在澎湃 OS 真机验证。

首次未授权打开设置，右上角的待授权气泡会自动展开，位于标题右侧。点「查看步骤和命令」打开圆角弹窗，点「待授权」折叠或展开气泡。复制命令会写入手机剪贴板，需要在电脑终端执行。授权后回到设置，说明自动隐藏。

切换桌面图标前先保存需要保留的 DNS 配置。选择黑底或白底，确认「切换并退出」。设置页面退出后更新桌面入口，手动重新打开应用即可，无需重启手机。系统桌面可能延迟刷新，应用信息页和系统通知可能仍显示默认图标。

模拟器验证了双向切换后仅有一个启用的桌面入口、深浅色授权气泡和授权后隐藏。尚未验证小米桌面的缓存行为。未添加开机权限、联网或后台服务。

## 版本记录

标签采用 `tile-v` 前缀。各版均以预发布形式提供，避免干扰服务器升级。每个发布页附原始 APK、磁贴源码 ZIP 和 SHA256SUMS。GitHub 自动生成的 Source code 包含整个仓库。历史源码包保留原样，版本号以 AndroidManifest.xml 为准。

| 下载 | 主要变化 |
| --- | --- |
| [0.1.6](https://github.com/trizomx/5GPN-Next/releases/tag/tile-v0.1.6) | 最近任务图标跟随桌面黑白图标设置。 |
| [0.1.5](https://github.com/trizomx/5GPN-Next/releases/tag/tile-v0.1.5) | 将授权气泡移到标题右侧，支持查看步骤和复制命令，更新圆角确认框。 |
| [0.1.4](https://github.com/trizomx/5GPN-Next/releases/tag/tile-v0.1.4) | 适配透明状态栏，调整图标切换时机，增加可展开的授权说明。 |
| [0.1.3](https://github.com/trizomx/5GPN-Next/releases/tag/tile-v0.1.3) | 允许手动选择黑底白字或白底黑字的桌面图标。 |
| [0.1.2](https://github.com/trizomx/5GPN-Next/releases/tag/tile-v0.1.2) | 改用自适应桌面图标，调整状态栏和屏幕挖孔的安全间距。 |
| [0.1.1](https://github.com/trizomx/5GPN-Next/releases/tag/tile-v0.1.1) | 采用 Mono 黑白界面，增加深色主题和分段式模式选择。 |
| [0.1.0](https://github.com/trizomx/5GPN-Next/releases/tag/tile-v0.1.0) | 首次提供控制中心磁贴，支持两档专用 DNS、长按配置和 ADB 授权。 |
