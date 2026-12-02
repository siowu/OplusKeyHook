<div align="center">

# OplusKeyHook v1.5

**一款针对搭载ColorOS且配备快捷键的手机进行功能自定义的模块**

[![GitHub release](https://img.shields.io/github/v/release/Xposed-Modules-Repo/me.siowu.OplusKeyHook?style=flat-square)](https://github.com/Xposed-Modules-Repo/me.siowu.OplusKeyHook/releases)
[![GitHub stars](https://img.shields.io/github/stars/siowu/OplusKeyHook?style=flat-square&color=yellow)](https://github.com/Xposed-Modules-Repo/me.siowu.OplusKeyHook/stargazers)
<a href="https://github.com/siowu/OplusKeyHook">
        <img src="https://img.shields.io/badge/Github-OplusKeyHook-yellow.svg" alt="socialify"/>
</a>
</div>

---

本模块通过Hook原生系统按键监听逻辑，实现快捷键的事件拦截，无额外功率消耗

## ✨核心功能

- 支持给短按、双击、长按单独设置功能
- 支持一键设置成打开微信/支付宝付款码、扫一扫
- 支持执行小布快捷指令、一键闪记、小布记忆等常用功能 [获取小布快捷指令ID教程](https://github.com/siowu/OplusKeyHook/blob/main/docs/%E8%8E%B7%E5%8F%96%E5%B0%8F%E5%B8%83%E5%BF%AB%E6%8D%B7%E6%8C%87%E4%BB%A4ID%E6%95%99%E7%A8%8B.md)
- 支持打开自定义Activity [自定义Activity教程](https://github.com/siowu/OplusKeyHook/blob/main/docs/%E8%87%AA%E5%AE%9A%E4%B9%89Activity%E6%95%99%E7%A8%8B.md) 
- 支持调用自定义Url Scheme [自定义UrlScheme教程](https://github.com/siowu/OplusKeyHook/blob/main/docs/%E8%87%AA%E5%AE%9A%E4%B9%89UrlScheme%E6%95%99%E7%A8%8B.md) 
- 支持执行Shell命令 
- 支持自定义是否震动反馈、息屏状态下是否执行，并亮屏等待解锁

## 🚀使用教程

1. 设备需安装支持 libxposed API 102 的 LSPosed（如 LSPosed 2.1.0 及以上）并激活本模块
2. 将作用域勾选为「系统框架」
3. 重启手机，打开模块选择需要定义的功能，保存即可立即生效  
   *注：仅首次激活和更新模块需要重启，后续在模块中修改按键功能无需重启*

执行 Shell 命令时，还需要勾选「系统桌面」作用域并重启桌面。首次触发配置了 Shell 命令的快捷键时，在 Root 管理器中授权「系统桌面」。

### 导入旧版配置

激活新版后，点击「一键导入旧版配置」。应用会自动查找旧版 `key_action.xml`，必要时通过你已授予应用的 Root 权限读取，完成后将配置保存到 Remote Preferences。若新版已有设置，会先提示确认是否覆盖，覆盖范围包括对应快捷键设置及其中配置的 Shell 命令。

如果旧文件不可见、已移走，或未授予应用 Root 权限，可使用「从备份文件导入」。此方式需要你已有 `key_action.xml` 备份才能手动导入。旧文件通常位于 `/data/misc` 下，以 `prefs/me.siowu.OplusKeyHook/key_action.xml` 结尾，可用具备 Root 权限的文件管理器查找并备份。

## 🎯后续规划

当前为初步版本，后续可能加入以下功能：<br>
~~1. 区分单击、长按、双击的单独功能设置~~ (v1.1版本已实现)<br>
~~2. 支持执行自定义Shell命令~~ (v1.3版本已实现)<br>

## 📝更新日志

v1.5 迁移到 libxposed API 102 和 Remote Preferences，并支持导入旧版配置

v1.4 优化Shell命令执行方案，解决因后台限制导致的命令执行失败或延迟  
v1.3 新增支持执行自定义Shell命令  
v1.2 新增支持小布快捷指令、一键闪记、小布记忆  
v1.1 新增区分短按、双击、长按功能

## 📄 贡献

本地构建需要 JDK 17、Gradle 9.3.1 和 Android SDK Platform 37.0。调试包可用 `gradle :app:assembleDebug` 构建。

欢迎提交 [Issues](https://github.com/siowu/OplusKeyHook/issues) 与 [PRs](https://github.com/siowu/OplusKeyHook/pulls)！如果你希望适配更多应用或扩展功能，欢迎共建

使用中若有问题或建议，可通过以下方式反馈：
酷安: [@西瓜味的奥利奥](https://www.coolapk.com/u/1068187) 
Github: [@siowu](https://github.com/siowu/OplusKeyHook)

提交反馈时，请附：系统版本、设备信息、模块版本、复现步骤及日志要点，便于快速定位与修复。

## 🛡️ 免责声明

本模块仅供学习与技术研究使用，请勿用于任何违反法律法规的用途。作者不对使用本模块造成的任何后果承担责任。
