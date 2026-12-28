# 轻量待办 v5 — Android 移动端工程

基于冻结基线 **《轻量待办 v5.1.0》**（`轻量待办-v5.html`，SHA-256 `e7f5ed4ca08285d80f86c50036243a8a3d15f656ce050d7ac656fdabcd68caf4`）构建的零冗余依赖原生 WebView + Gradle 工程（同时保留 `package.json` 与 `capacitor.config.json` 以便后续扩展原生插件）。

## 基础参数
- **应用名**：`轻量待办`
- **包名**：`com.lighttodo.app`
- **版本**：`5.1.0`（`versionCode 510`）
- **SDK**：`minSdk 24` / `targetSdk 34` / `compileSdk 34`
- **离线内置资源**：`www/index.html` 与 `android/app/src/main/assets/www/index.html` 字节级一致，零外部 CDN 依赖，秒开离线可用。
- **网络同步**：已开启 `INTERNET`、`ACCESS_NETWORK_STATE`、`usesCleartextTraffic="true"` 与 `network_security_config.xml`，便于手机端直接连接局域网或 Tailscale 的 `sync-server.js` HTTP 服务。
- **原生体验适配**：软键盘 `adjustResize`、深浅色状态栏自动协调、返回键先回退 WebView 历史栈再 2 秒双击退出、`<input type="file">` 文件选择器导入 `lighttodo.json`、`blob:`/`data:` 下载接管并调起系统分享保存 `.json` / `.md` / `.csv`。

## 推荐：GitHub Actions 一键云端编译 APK
1. 在本目录初始化并推送到你的 GitHub 仓库（**务必带上 `-f .github` 防止漏传隐藏工作流目录**）：
   ```bash
   git init
   git add .
   git add -f .github
   git commit -m "init: lighttodo v5 android"
   git branch -M main
   git remote add origin <你的仓库地址>
   git push -u origin main
   ```
2. **手动触发**：打开仓库 **Actions → Build Release APK → Run workflow**，编译完成后在 Artifacts 下载 `lighttodo-v5-android-apk`（含可直接安装的 `lighttodo-v5-debug.apk` 与 `SHA256SUMS.txt`）。
3. **打标签自动发版**：
   ```bash
   git tag v5.1.0
   git push origin v5.1.0
   ```
   如需签名 Release APK，在仓库 **Settings → Secrets and variables → Actions** 配置：
   `ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD`。未配置时会自动跳过签名步骤，稳定输出可安装的 Debug APK。

## 本工程已固化的 3 个 GitHub Actions 避坑点
1. **禁用 `android-actions/setup-android@v3`**：直接复用 `ubuntu-latest` 预装 `/usr/local/lib/android/sdk`，并按需安装 `android-34` / `build-tools;34.0.0`（`yes | sdkmanager --licenses > /dev/null 2>&1 || true` 防止 `SIGPIPE`）。
2. **统一使用新版稳定 Actions**：`actions/setup-java@v5`（Java 17 Temurin）+ `gradle/actions/setup-gradle@v4`（Gradle `8.7` 自动缓存）。
3. **预置 Kotlin 标准库冲突修复**：`android/app/build.gradle` 顶层强制 `kotlin-stdlib-jdk7/jdk8:1.8.22`，`dependencies` 首行引入 `kotlin-bom:1.8.22`。

## 本地构建
如本机已安装 JDK 17、Gradle 8.7 与 Android SDK 34，可直接运行：
```bash
chmod +x build_apk.sh
./build_apk.sh
```
