# AGENTS.md


## 通用工作规则

- 任务完成后做冒烟测试：实际运行或打开验证结果，不只看代码。
- 回复用中文；说明改了什么、怎么验证的、还有什么没做。
- 不确定的地方先说清假设，不要默默猜。
- 动手前先读现有代码，沿用项目已有的写法、命名和结构。
- 改动保持最小范围，不顺手重构无关代码。
- 执行中遇到项目特有的约定、用户明确提出的要求、或反复踩坑的经验，主动写入当前项目的 `AGENTS.md`「项目特殊规则」一节，不要只留在对话里。

## Git 与版本号

- 每次完成代码改动后，主动在本地 `git commit`，留存一个历史版本；提交后询问用户是否要推送到 GitHub 仓库（`git push` 前必须得到确认）。
- 版本号格式 `vX.Y.Z`，基于项目当前版本递增：
  - 修 bug：末位 +1，例如 `v0.1.0` → `v0.1.1`
  - 加功能：中间位 +1，例如 `v0.1.1` → `v0.2.0`
  - 大版本更新：判断需要升大版本号时，先询问用户再改。
- 版本号写在项目已有的版本文件里（如 `package.json`、`pyproject.toml` 等），并同步更新 `CHANGELOG`（如果有）。

## 项目专属信息（复制后按项目填写）

### 项目简介
- 是什么：码格（CodeGrid），开源、通用、纯本地离线运行的 Android 库存管理 App（条码核验 + 实拍封面）。
- 给谁用：个人 / 小微仓库的单机出入库与库存核对。

### 技术栈
- 语言 / 框架：Kotlin 2.0.21 + Jetpack Compose（BOM 2025.02.00）+ Material 3
- 包管理器：Gradle 8.13（Kotlin DSL），AGP 8.9.1，KSP 2.0.21-1.0.28
- 运行环境：Android minSdk 26 / targetSdk 35，JDK 17
- 数据库：Room 2.7.1；设置：DataStore Preferences 1.1.4；扫码：CameraX 1.4.2 + ML Kit Barcode 17.3.0；图片：Coil 2.7.0

### 常用命令
- 安装依赖：Gradle 自动处理（本机 `~/.local/opt/android-sdk`、`~/.local/opt/jdk17`）
- 本地运行：`cd 主分支 && ./gradlew installDebug`
- 测试：`cd 主分支 && ./gradlew testDebugUnitTest`
- 构建：`cd 主分支 && ./gradlew assembleDebug`（产物 `app/build/outputs/apk/debug/app-debug.apk`）
- 代码检查 / 格式化：`./gradlew lintDebug`

### 目录结构
- `主分支/`：Android Studio 工程根（`app/src/main/java/com/codegrid/app/` 下按 data/settings/update/util/ui 分包）
- `主分支/app/build.gradle.kts`：版本号 `versionName` / `versionCode` 写在这里

### 代码约定
- 命名：包名 `com.codegrid.app`；Compose 页面 `XxxScreen`，组件 `XxxCard`/`XxxDialog`
- 错误处理：仓库层返回 `OpResult`（Ok/NotFound/Error），页面用 Toast 提示
- 日志：不引入日志库，关键失败用 Toast 或静默兜底（扫码/权限）

### 禁止事项
- 不要修改：不要提交 `build/`、`.gradle/`、`local.properties`、`keystore.properties`、`*.jks`
- 不要提交 / 不要外泄：签名密钥、API Key

### 提交规范
- commit message 格式：`type: 中文简述`（如 `feat: 实现出库连续扫码`）

### 完成标准（DoD）
- 需要跑通：`./gradlew assembleDebug` 与 `./gradlew testDebugUnitTest`
- 需要验证：功能变更后实际装机/模拟器点一遍对应页面

### 项目特殊规则（AI 自行维护）

> 以下规则由 AI 在执行过程中自动追加，用户无需手动填写。遇到项目特有的约定、用户明确要求、反复踩坑的经验时，直接写入本节。

- （暂无）
- 仓库根目录为 `码格/`（存放 AGENTS.md、.gitignore 与 git 元数据）；所有 main 分支代码一律放在 `主分支/` 文件夹内，根目录不直接放业务代码。
- `.DS_Store` 已加入 `.gitignore`，不提交。
- 应用内「检查更新」指向 GitHub 仓库 `Gerbeewang/codegrid`（`AppUpdater.REPO`）；发新版必须建 Release 并上传 `.apk` 附件，tag 用 `vX.Y.Z`。
- 本机没有 Android Studio / 模拟器时，用 `JAVA_HOME=~/.local/opt/jdk17/Contents/Home ANDROID_HOME=~/.local/opt/android-sdk ./gradlew assembleDebug` 验证编译，JDK/SDK 装在 `~/.local/opt/`。
- 请作者喝咖啡二维码资源在 `app/src/main/res/drawable-nodpi/qr_wechat_pay.jpg` 与 `qr_alipay.jpg`。
- 库存归零语义：库存为 0 的商品**不删除、不下架**，保留在货架并通过「已售罄」筛选查看（v0.1.0 的设计，用户明确要求保持）；数据库 version 2 的 `deleted` 列仅为兼容已装 v0.1.1 的设备保留，恒为 0，不再参与查询过滤。
- 底部导航为 3 Tab：货架 / 出入库 / 设置；入库为三步向导（扫码 → 自动拍照 → 数量确认），出库进入即连续扫码。
- 本地打 release 包用 `JAVA_HOME=~/.local/opt/jdk17/Contents/Home ANDROID_HOME=~/.local/opt/android-sdk GRADLE_USER_HOME=~/.gradle ./gradlew assembleRelease`，产物复制到 `主分支/dist/CodeGrid-<versionName>.apk` 并生成 `.sha256.txt`（`dist/` 已 gitignore）。
- 开源协议为 MIT + NO CLAUDE License（MITNC-1.0，SPDX `LicenseRef-MITNC-1.0`），全文在 `主分支/LICENSE`；根目录 `README.md` 为仓库入口页。
- 拍照识别商品名：入库拍照后由 `ProductNameRecognizer`（ML Kit `text-recognition-chinese:16.0.1`，离线 bundled）做 OCR，再由 `ProductNameGuesser` 打分挑出最像商品名的一行，自动填入数量页名称框；用户手动改过不会被覆盖。
- Release 包按 ABI 拆分（arm64-v8a / armeabi-v7a + universal），`dist/CodeGrid-<ver>.apk` 取 arm64-v8a 版（约 22MB），满足真机安装。
- 外观模式：`ThemeMode`（SYSTEM/LIGHT/DARK/GLASS）+ 玻璃透明度（0–80，默认 30）存 DataStore；玻璃模式用渐变背景 + 半透明白色表面，卡片需 `glassBorder(shape)` 且玻璃模式下 elevation 设为 0（否则透明背景上出现双层矩形）。
- 文字自适应：按钮/标签/标题等固定文案统一用 `AutoSizeText`（基于 `rememberTextMeasurer` 二分缩字号，Compose 1.7 无 TextAutoSize），同组按钮传相同 `sizeReferenceText` 共享字号；副标题等可接受一行的长文案设 `maxLines = 1` 避免难看的换行。
- 应用图标源文件 SVG 在桌面，各密度 mipmap PNG 与此处一致；自适应图标背景色 `#070D22`。
- 备份迁移：`BackupUtil` 负责 ZIP（`backup.json` + `covers/`）导出与导入；封面在 ZIP 中只存文件名，导入时写到新设备 `filesDir/covers/` 并重建路径；`StockRepository.replaceAll` 在单事务内整体替换数据。
