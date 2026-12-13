# SPSir 0.5.0 构建记录

2026-12-13 · versionCode 15 · com.spsir.ledger · Android 8.0 及以上

[更新说明](RELEASE-NOTES-0.5.0.md) · [界面验收](UI-REDESIGN.md) · [功能清单](UI-ACCEPTANCE.md)

## 正式包

- 使用项目现有正式签名和 `scripts/Build-Release.ps1` 构建。产物位于 `app/build/outputs/apk/release/`，包括 `SPSir-0.5.0.apk`（7,550,599 字节）和同次生成的 `update.json`。
- apksigner 验证通过。证书 SHA-256 与原 0.4.9 正式包一致，均为 `e8d79c6cfdf0a5669b670a8939347c90e40aaf65fe62be639c02a16eeabd10d1`。
- APK SHA-256 为 `ca49ceae39b86faeaf17056010491150186ca8753733fe69f0dfe7f42ef48a28`。已核对更新清单中的摘要、文件名、应用 ID、版本号、版本代码及最低 SDK。
- aapt 读取 APK 确认版本 0.5.0、版本代码 15、minSdk 26、targetSdk 35，未启用调试。数据库和 JSON 备份格式仍为 4。

## 验证结果

- 本轮运行项目检查脚本，31 项 JVM 测试全部通过。Debug Lint 为 0 错误、20 警告，离线 Release Lint 为 0 错误、9 警告。警告涉及 SDK、构建工具与依赖版本、启动器图标及资源目录。
- 使用独立 API 35 模拟器安装原 0.4.9 正式包，写入一笔 15.80 元的早餐支出，备注为 SPSir050。使用 adb install -r 覆盖为 0.5.0 后冷启动成功，首次安装时间不变。流水仍为一笔，金额、分类、日期和备注均与升级前一致，能进入编辑页。
- [重构阶段的 61 项设备测试](UI-REDESIGN.md) 在升版前已通过，升版后未重复整套设备测试。真机覆盖及线上更新仍待验证。本次仅本地打包，未推送或发布。

| 0.4.9 正式版 | 0.5.0 覆盖安装后 | 旧记录编辑页 |
| --- | --- | --- |
| ![旧版](screenshots/v0.5.0/before050.png) | ![新版](screenshots/v0.5.0/after050.png) | ![编辑](screenshots/v0.5.0/edit050.png) |
