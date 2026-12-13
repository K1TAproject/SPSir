# SPSir 0.4.9 验证记录

日期：2026-11-26。versionCode 14。

新增 transport.airport_bus、transport.shared_ebike、income.refund，沿用现有预设分类 upsert 与恢复备份后的补齐逻辑，无数据库结构迁移。退款属于普通收入，不改变原支出。暗色主题调整颜色角色，浅色配色保持原有设置。

设计参考：https://m3.material.io/styles/color/the-color-system 。近黑背景与中性深灰表面分层，绿色主色用于操作和选中状态，汇总卡片保留更鲜明的深绿色。

## 验证结果

- 31 项 JVM 单元测试通过；预设分类断言包含新增的三个分类。
- API 35 模拟器相关回归 11 项通过（48.249 秒）：IncomeAndEventTest 4 项、AppearanceAndKeyboardTest 3 项、BackupTest 4 项。覆盖分类选择和保存、旧分类升级、旧流水保留、备份往返、主题切换和输入法回归。本次未重新运行所有设备用例。
- Debug / Release Lint 均为 0 errors、9 项现存 warnings。
- 已查看暗色流水页和统计页截图，见 screenshots/v0.4.9/。主要文字配色对比度检查通过：按钮 8.88:1、总览卡片 9.52:1、正文 16.33:1、次要文字 8.43:1。
- 正式构建与 apksigner 校验通过。应用 ID com.spsir.ledger，versionName 0.4.9，versionCode 14。
- 正式证书 SHA-256：e8d79c6cfdf0a5669b670a8939347c90e40aaf65fe62be639c02a16eeabd10d1，沿用原有签名。
- APK SHA-256：273f9a0228c0b9f6583b1e8d551aa9cdbdc7130c72f49eea9e40202422f98743；与同次生成的 update.json 一致。
- git diff --check 通过。本次未提交、推送或发布。

仍需真机确认覆盖安装及屏幕实际色彩观感。退款作为收入记录，不自动减少原支出或关联原消费。
