# 随手账本 · 日用账页

2026 年 12 月 13 日，Android 调试版验收记录。沿用工作区的 0.4.9（14）。本轮没有更新正式版、签名发布、推送或修改真实用户账本。旧版发布文档与截图仍为历史记录。

[57 项功能与验收清单](UI-ACCEPTANCE.md) · [图标源文件与 Android 资源说明](../design/app-icon/README.md) · [原始运行截图](screenshots/ledger-redesign)

## 先看这三处

1. **流水**。打开当月账页，金额按日期分组。点月份可切上月、下月、指定年月或回本月。右上角查找支持跨月搜索。统计范围只决定哪些记录计入合计，命中的流水仍可见。
2. **记一笔**。使用 Android 系统输入法。金额、币种、常用分类、日期、事件、备注都在一个表单里。外币同时填写原币与人民币。已有普通流水沿用原来的事件限制。
3. **公共开支**。在事件内点“记开支”，或在新支出里选择公共事件。付款人和参与者分开选择。逐行勾选后可核对每人份额，底部显示计入个人流水的金额。结算页把建议与实际转账分开，点击建议只预填，保存才记入账本。

本机只有 Android 工程。宽屏提供事件列表和详情两栏，编辑时左栏保留来源、右栏显示表单。普通高度固定底部动作，横屏或键盘挤压可用高度时，整页可滚动到保存按钮。屏幕宽度不足时回到单栏。图标采用 02「一纸小票」，普通模式为朱红底 `#B33722`，暖白票据 `#FFF6E5`。

## 实际运行截图

下列三张图来自 API 35 模拟器的应用抽屉和直接启动的 MainActivity。应用抽屉右侧可见 SPSir 的朱红底图标。空账本冷启动一次，ADB 记录 TotalTime 为 2098 毫秒。

| 启动器普通图标 | 空账本启动页 | 工具页 |
| --- | --- | --- |
| ![启动器](screenshots/ledger-redesign/app-drawer.png) | ![启动页](screenshots/ledger-redesign/main-activity.png) | ![工具页](screenshots/ledger-redesign/tools-screen.png) |

流水、普通录入、公共事件、分摊、结算、搜索和统计使用 PaperUiTest 的本地示例数据，直接渲染正式 Compose 组件，未写入用户数据库。默认尺寸 1080 × 2340，440 dpi，系统字级 1.0，手势导航。原图保存在截图目录。

| 浅色流水 | 深色流水 | 普通录入 |
| --- | --- | --- |
| ![浅色月流水](screenshots/ledger-redesign/ledger.png) | ![暗色月流水](screenshots/ledger-redesign/dark.png) | ![普通录入](screenshots/ledger-redesign/coffee.png) |
| **公共事件** | **逐人分摊** | **结算** |
| ![公共事件](screenshots/ledger-redesign/event.png) | ![逐人分摊](screenshots/ledger-redesign/split.png) | ![结算明细](screenshots/ledger-redesign/settlement.png) |
| **搜索与排除** | **当月统计** | **成员改名** |
| ![排除结果](screenshots/ledger-redesign/excluded.png) | ![月统计](screenshots/ledger-redesign/statistics.png) | ![成员改名](screenshots/ledger-redesign/06-members-large-font.png) |

示例中，晚餐 180 元、打车 90 元、住宿 720 元，三人均摊。本人已付 720 元，应承担 330 元。收到林夏 50 元后，仍应收 340 元。搜索“西湖”可找到本人承担的晚餐 60 元和打车 30 元。排除该事件后两笔仍在，计入统计 0 元。

成员改名由 PublicUiTest 提供，测试宿主设置了 1.5 倍字级，弹窗的实际字号仍受系统配置影响。浅色键盘截图来自 AppearanceAndKeyboardTest。暗色截图来自直接运行的 MainActivity，在空账本输入 25 后点击金额框，未保存。键盘颜色由系统输入法控制。

| 浅色表单与系统键盘 | 暗色表单与系统键盘 | 320 dp 分摊滚动后 |
| --- | --- | --- |
| ![浅色键盘](screenshots/ledger-redesign/01-light-keyboard.png) | ![暗色键盘](screenshots/ledger-redesign/05-dark-keyboard.png) | ![窄屏分摊](screenshots/ledger-redesign/narrow-split.png) |

| 宽屏事件对照 | 宽屏编辑 | 低高度表单 |
| --- | --- | --- |
| ![宽屏详情](screenshots/ledger-redesign/wide-event.png) | ![宽屏编辑](screenshots/ledger-redesign/wide-split.png) | ![低高度表单](screenshots/ledger-redesign/horizontal-split.png) |

## 在电脑上检查

在项目目录双击 `run-debug.cmd`，或在 PowerShell 运行下列命令。脚本使用本地 SDK、Gradle 和 SPSir_API35 模拟器，端口 5580。修改代码后重新运行会增量构建和覆盖安装调试包，不需要生成正式安装包。没有修改代码且本地已有调试包时，可用 `-NoBuild` 跳过构建。

```powershell
.\scripts\Run-Android.ps1
.\scripts\Check.ps1
```

也可用 Android Studio 打开项目，Gradle JDK 选 17 或更新版本，SDK 选 `.tools/sdk`，在模拟器上使用 Run。只看布局可在 MainActivity.kt 打开 EmptyLedgerPreview 或 PopulatedLedgerPreview。预览不连接数据库。

模拟器启动后，按下列步骤跑设备测试。测试会占用模拟器前台，请先结束手动输入。不要将调试签名的包覆盖到正式账本设备上。若签名不同，请勿为安装调试版而卸载正式版。

```powershell
. .\scripts\Environment.ps1
& $Gradle :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
& $Adb -s $Device install -r app/build/outputs/apk/debug/app-debug.apk
& $Adb -s $Device install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
& $Adb -s $Device shell am instrument -w com.spsir.ledger.test/androidx.test.runner.AndroidJUnitRunner
```

## 验证范围

- 在 Windows 上使用 SPSir_API35 只读模拟器，Android 15 x86_64，SwiftShader，4 个虚拟核心，内存 3072 MiB。JVM 测试 31 项全部通过，设备测试 61 项全部通过（176.641 秒，0 跳过）。调试构建及 Android Lint 完成。Lint 有 0 个错误、9 条警告，涉及目标与编译 SDK 各 1 条、v26 目录 1 条、普通 PNG 用于圆形图标 5 条、v26 缺少单色层 1 条。单色层单独放在 v33 资源中。
- 月度流水、普通录入、分摊与结算通过示例 UI 测试。输入“18”并选择咖啡，只收到一次保存请求。撤去 50 元后应收回到 390 元，恢复样本后回到 340 元。数据库写入、失败回滚、迁移及备份往返由独立数据库测试覆盖。
- 尺寸检查使用模拟器调整分辨率，密度保持 440 dpi。320、360、412 dp、约 698 × 360 dp 横屏和约 931 × 582 dp 宽屏均检查公共开支到结算的路径。没有逐尺寸跑全部用例，也没有模拟真实分屏拖动。
- 数据模型与业务规则沿用当前实现。Room 版本 4，完整 JSON 写入 v4，读取 v1 至 v4。本次界面改动不需要迁移。公开分享的文字账单不能作为恢复文件。完整备份是明文，应妥善保存。
- 图标资源抽查覆盖 1024、192、144、96、72、48 像素。每张四角均为不透明朱红，中心为暖白。Android 主题图标可跟随系统改色。

### 数据层实测

ReliabilityDataTest 在上述模拟器中的单次记录，单位为毫秒。统计一列包括汇总、分类占比、备注搜索。备份一列包括编码和读取。结果受模拟器负载影响。

| 条数 | 读取 | 统计与筛选 | 备份往返 |
| --- | ---: | ---: | ---: |
| 10,000 | 59 | 24 | 457 |
| 50,000 | 457 | 55 | 2,085 |

仍需核对 API 26、厂商真机启动器与输入法、三键导航、读屏、实体键盘、分屏旋转、系统文件选择器、极值与大账本的启动耗时、滚动帧率、内存和重组。没有执行正式签名覆盖、外部发送、发布或真实账本恢复。
