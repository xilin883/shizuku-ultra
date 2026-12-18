# Shizuku Ultra

基于 [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku) 的非官方增强分支（Unofficial Fork），重构为 Miuix + KernelSU 风格界面，并引入 UID 2000 模块管理、多权限运行模式展示与独立应用标识。

> **免责与商标声明**：本项目为独立维护的非官方衍生版本，与 Shizuku 原作者（RikkaApps）无任何隶属或官方合作关系。项目已使用独立包名（`xilin.shizuku.ultra.manager`）、独立应用名称（`Shizuku Ultra`）及全新绘制的应用图标。

## 主要特性

- **Miuix + KernelSU 风格 UI**
  - 采用四标签悬浮底栏架构：**主页 / 超级用户 / 模块 / 设置**
  - 支持浅色 / 深色 / 跟随系统主题、Monet 动态取色、顶底栏模糊开关、全局界面缩放、底栏角标等个性化设置
- **UID 2000 模块系统**
  - 支持从本地 `.zip` 或网络 URL 导入并管理 **Shizuku 模块** 与 **KSU 兼容**模块
  - 支持 `action.sh` 脚本执行及 KSU 兼容 WebUI（内置 `ksu` JS Bridge）
- **多运行模式与状态监控**
  - 支持 **Root (UID 0)**、**System (UID 1000)**、**ADB (UID 2000)** 及受限 ADB 模式识别与授权管理
  - 主页提供 **SELinux 状态**、**Seccomp 状态** 卡片以及服务启停控制
- **客户端兼容性**
  - 保留对标准 `Shizuku-API` 客户端应用的支持

## 本地构建

本仓库已直接包含 `api` 模块及预编译的 `jniLibs`，无需额外拉取 submodule 或配置 NDK 即可编译：

```bash
git clone https://github.com/xilin883/shizuku-ultra.git
cd shizuku-ultra
./gradlew :manager:assembleRelease
```

如需构建调试版：

```bash
./gradlew :manager:assembleDebug
```

- 要求 JDK 21（`JAVA_HOME`）与 Android SDK（`local.properties` 中配置 `sdk.dir`）

## 致谢

- [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku) & [RikkaApps/Shizuku-API](https://github.com/RikkaApps/Shizuku-API) — 核心服务与 API 架构
- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix) — Miuix Compose UI 组件库
- [chenaizhang/KernelSU-Style-UI-Kit](https://github.com/chenaizhang/KernelSU-Style-UI-Kit) — KernelSU 风格悬浮底栏与视觉效果参考
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) — 液态玻璃 / 模糊效果实现

## 开源协议

本项目沿用 **Apache License 2.0** 协议开源，详见 [LICENSE](LICENSE)。
