# 5GPN DNS 磁贴 0.1.3 Mono

独立的 Android 10+ 手动开关。本地测试签名包位于 dist/5GPN-Tile-debug.apk。无需 Root，不联网，不监听切网。只在手动操作时修改系统全局专用 DNS。没有自动故障回退。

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

## 构建与验证

在 macOS 用 JDK 21、Android SDK 平台 android-37.0 和 build-tools 36.0.0 执行 ./build.sh。首次构建会创建本机专用调试密钥 ~/.android/5gpn-tile-debug.p12。请勿用该调试密钥发布正式版本。

旧版 0.1.0 在隔离的 Android 17 模拟器上以 dns.quad9.net 代替尚未部署的 5GPN 域名。确认保存不切换，点亮和熄灭分别写入指定域名与 dot.pub，进程回收后可以切换，长按磁贴打开配置，熄灭档改为自动后写入 opportunistic，撤权后点击打开授权说明。未测试真实专网连通性、腾讯服务可达性或澎湃 OS 1 真机。

## 桌面图标

从应用或长按磁贴进入设置，在「桌面图标」中点选黑底白字或白底黑字。选择立即生效，无需 DNS 写入授权，也无需保存 DNS 设置。默认黑底。启动器可能延迟刷新或重排快捷方式。系统设置列表和控制中心磁贴仍使用系统的显示样式。

0.1.3 在 Android 17 模拟器验证了从 0.1.2 覆盖安装、黑白切换、应用列表显示、进程重启后的选择保留及长按磁贴打开设置。未在小米真机验证。
