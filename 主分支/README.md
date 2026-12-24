# 码格 CodeGrid

开源、通用、纯本地离线运行的 Android 库存管理 App。

「条形码作为精准核验依据 + 实拍图片作为视觉封面」——一个轻量级单机出入库工具，
适合个人 / 小微仓库的收银核对与库存管理。

## 特性

- **纯本地离线**：无后端服务器、无登录、无广告，所有数据仅保存在本机。
- **货架总览**：2/3 列卡片网格，实拍封面 + 库存角标，低库存自动标红；
  搜索（名称 / 备注 / 条码）、筛选（全部 / 现货 / 低库存 / 已售罄）；
  卡片底部大号 `-` / `+` 直接增减 1，点击库存数字直接输入目标数量。
- **出入库**：底部中间 Tab 一页两个大按钮，入库 / 出库一键进入。
  - **入库向导**：三步独立流程——① 扫码：进入即调起摄像头扫码，扫到后确认点「下一步：拍封面」；② 拍封面：按「拍照」按下快门（可相册选图；老商品可沿用原封面）；③ 数量：自动离线 OCR 识别封面上的商品名称（识别不准可直接改 / 重新识别），选择或输入数量 → 确认入库；无条码可手动输入条码建档。
  - **出库**：进入即自动调起摄像头连续扫码，扫一件扣一件并弹出底部浮条；
    库存为 0 时弹窗提示（强行扣减 / 前往补货 / 取消），同条码 1.8 秒防抖，声音 + 震动反馈可关闭。
- **已售罄栏目**：库存减到 0 的商品不会删除，保留在货架并通过「已售罄」筛选集中查看。
- **流水记录**：按时间倒序显示全部操作，支持逐条撤销并自动回滚库存。
- **设置**：外观模式（跟随系统 / 浅色 / 深色 / 透明玻璃 + 透明度 0–80% 可调）、
  低库存阈值（默认 3）、声音 / 震动开关、货架列数（2/3）、
  完整备份 ZIP（商品 + 流水 + 封面照片，一键导出 / 导入迁移）、商品 CSV / 流水 CSV / JSON 导出。
- **检查更新**：应用内从 GitHub Releases 检查新版本，自动下载 APK 并调起覆盖安装。
- **请作者喝一杯咖啡**：微信支付 / 支付宝收款码。

## 技术栈

- Kotlin + Jetpack Compose + Material 3
- Room (SQLite)：`items` 商品表、`stock_logs` 流水表
- CameraX + ML Kit Barcode Scanning（EAN-13 / UPC / JAN / CODE-128 / 二维码等）
- DataStore Preferences 保存设置
- 封面图保存到 App 私有目录 `filesDir/covers/`，自动缩放到宽度 720px、JPEG 质量 80%
- minSdk 26（Android 8.0），targetSdk 35（Android 15）

## 项目结构

```
主分支/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/codegrid/app/
│       │   ├── CodeGridApp.kt            # Application，单例依赖
│       │   ├── MainActivity.kt
│       │   ├── data/                     # Room Entity / Dao / Database / Repository
│       │   ├── settings/                 # DataStore 设置
│       │   ├── update/                   # GitHub Release 检查更新 + 下载安装
│       │   ├── util/                     # 封面压缩、导出、反馈音效/震动
│       │   └── ui/
│       │       ├── AppNavigation.kt      # 底部 3 Tab + 路由
│       │       ├── shelf/                # 货架
│       │       ├── inout/                # 出入库合并入口（入库 / 出库两个按钮）
│       │       ├── inbound/              # 入库向导：扫码 → 拍封面 → 数量
│       │       ├── outbound/             # 出库连续扫码
│       │       ├── item/                 # 商品详情 / 编辑
│       │       ├── logs/                 # 流水记录
│       │       ├── settings/             # 设置
│       │       ├── support/              # 请作者喝咖啡
│       │       ├── scanner/              # CameraX 扫码 + 权限引导
│       │       └── components/           # 通用组件
│       └── res/                          # 图标、收款码图片、资源
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew
```

## 编译运行

### 环境要求

- Android Studio（推荐 Ladybug 或更高）
- JDK 17
- Android SDK 35（compileSdk 35）

### 命令行编译

```bash
cd 主分支

# 生成 Debug APK（产物在 app/build/outputs/apk/debug/app-debug.apk）
./gradlew assembleDebug

# 生成已签名的 Release APK（需要根目录 keystore.properties，产物在 app/build/outputs/apk/release/app-release.apk）
./gradlew assembleRelease

# 运行单元测试
./gradlew testDebugUnitTest
```

### Android Studio

1. 打开 `主分支/` 目录作为工程根。
2. 等待 Gradle Sync 完成。
3. 连接 Android 8.0 及以上设备或启动模拟器，点击 Run。

## 发布新版（应用内更新前提）

应用内「检查更新」读取仓库 `Gerbeewang/codegrid` 的最新 Release。
发布新版本时：

1. 修改 `app/build.gradle.kts` 的 `versionCode` +1、`versionName` 递增；
2. 打 tag 并创建 GitHub Release（tag 名形如 `v0.2.0`）；
3. 在 Release 附件中上传 APK（文件名以 `.apk` 结尾）。

> 注意：`AppUpdater.REPO` 目前为 `Gerbeewang/codegrid`，如仓库名有变化请同步修改。

## 数据与隐私

- 所有商品、流水、封面图片仅保存在本机 App 私有目录。
- 不申请存储权限；相册选图使用系统 Photo Picker；导出使用系统文档选择器。
- 唯一的联网行为是用户主动点击「检查更新」时请求 GitHub API。

## 开源协议

[MIT + NO CLAUDE License (MITNC-1.0)](https://github.com/the-shop/mitnc/blob/main/LICENSE)（SPDX：`LicenseRef-MITNC-1.0`，详见仓库根目录 [`LICENSE`](../LICENSE)）
