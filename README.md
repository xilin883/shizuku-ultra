# Shizuku Ultra

<img src="docs/logo.png" width="320" alt="Shizuku Ultra">

## 背景

在 Android 17 设备上使用原版 Shizuku 时，无法正常查看申请权限的应用列表，原版管理端 UI 也较为老旧。Shizuku Ultra 修复了这些问题，并在此基础上加入了模块支持。

## 下载

<https://github.com/xilin883/shizuku-ultra/releases>

## 新特性

普通 Android 应用默认运行在 `UID 10000+` 的沙盒中，对它们来说，Shell（`UID 2000`）权限本身就已经是一种“超级用户”。Shizuku Ultra 以 KernelSU 为蓝本，引入了基于 Shizuku 权限运行的模块机制，支持在当前服务权限下执行模块脚本与 WebUI。

管理端界面基于 Jetpack Compose 与 Miuix 重写，模块 WebUI 的实现参考了 KsuWebUI，同时保持对标准 [Shizuku-API](https://github.com/RikkaApps/Shizuku-API) 的兼容。

## 鸣谢

- [RikkaApps/Shizuku](https://github.com/RikkaApps/Shizuku) & [Shizuku-API](https://github.com/RikkaApps/Shizuku-API)
- [KsuWebUI](https://github.com/5ec1cff/KsuWebUIStandalone)
- [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix)
- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)
- [topjohnwu/libsu](https://github.com/topjohnwu/libsu)
- [LSPosed/AndroidHiddenApiBypass](https://github.com/LSPosed/AndroidHiddenApiBypass)

## 许可证

主仓库采用 [Apache-2.0](./LICENSE) 协议，`api/` 目录采用 [MIT](./api/LICENSE) 协议。
