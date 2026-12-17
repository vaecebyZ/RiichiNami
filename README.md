<div align="center">
  <img src="icons/logo.svg" alt="RiichiNami Logo" width="128" height="128" />
  <h1>RiichiNami（嶋）</h1>
  <p>面向线下立直麻将对局的原生 Android 辅助工具</p>
  <p>
    <strong>简体中文</strong> |
    <a href="README.ja.md">日本語</a> |
    <a href="README.en.md">English</a>
  </p>
</div>

> **⚠️ 免责与使用声明**
>
> **本项目仅供个人学习与技术研究使用，严禁任何形式的商业用途，亦严禁用于任何赌博或违法违规活动。**
>
> 项目中包含的部分背景音乐（BGM）与语音/音效素材版权归 **雀魂（Cat Food Studio / 猫粮工作室）** 所有，相关素材仅作学习交流与非盈利演示用途；如涉及版权问题，请联系仓库维护者及时删除。

**RiichiNami** 是一款面向线下立直麻将（日麻）对局的原生 Android 辅助工具，集成了**对局计分罗盘、CameraX 拍照 AI 识牌、役种算点结算、役种图鉴与沉浸式音效**等功能。

---

## ✨ 核心功能

- **立直麻将对局罗盘**
  - 支持 **四人麻将** 与 **三人麻将** 模式切换
  - 实时记录场风、局数、本场数、立直棒、各家点数与净胜负
  - 支持立直宣言、三麻拔北、流局结算、击飞判定与终局结算
  - 支持最多 30 步的 **撤销（Undo）** 操作，防止线下误触
  - 内置抽风定庄、掷骰子、规则与马点（Uma）自定义设置
- **AI 拍照识牌（离线推理）**
  - 基于 **CameraX** 实时取景拍照
  - 使用 **ONNX Runtime** 在端侧本地运行 **YOLO26n** 模型（`yolo26n-bvn.onnx`），无需联网即可识别万、筒、索、字牌并辅助标注红宝牌
  - > **⚠️ 重要提示**：当前 YOLO 识牌模型基于 **大洋化学 AMOS Smart 28mm** 麻将牌训练。如果使用其他品牌、字体或尺寸的麻将牌，可能会出现识别精度下降的问题；由于作者目前仅拥有这一套实体麻将，如需适配其他麻将牌请自行采集数据并优化训练。
- **和牌算点与结算引擎**
  - 内置纯 Kotlin 编写的日麻核心计算模块：向听数计算、副露拆解、役种判定、符数/番数统计及荣和/自摸点数分配
- **役种图鉴**
  - 内置日麻常见役种图鉴，方便线下对局随时查阅番数与成立条件
- **沉浸式音画反馈**
  - 内置对局 BGM 与立直状态动态 BGM 切换，搭配立直宣言、荣和、骰子、洗牌、拍桌/翻牌等音效

---

## 📂 目录结构（`main` 分支）

```text
richinami/
├── android-app/                 # Android 原生工程（Kotlin + Jetpack Compose）
│   └── app/src/main/
│       ├── assets/
│       │   └── yolo26n-bvn.onnx # 客户端内置 YOLO26n ONNX 推理模型
│       ├── java/sbs/sanka/riichinami/
│       │   ├── audio/           # 音频与 BGM/SFX 管理器（RiichiAudioManager）
│       │   ├── core/            # 牌型、副露、向听数、役种、符番算点核心逻辑
│       │   ├── data/            # 役种图鉴数据
│       │   ├── game/            # 对局状态机与控制器（支持 Undo）
│       │   ├── ui/              # Compose 界面（罗盘、拍照、结算、图鉴、弹窗）
│       │   └── vision/          # ONNX Runtime + YOLO26 检测与后处理
│       └── res/
│           ├── drawable/        # 37 张矢量麻将牌面（tile_*.xml）
│           └── raw/             # BGM 与音效资源
├── icons/
│   ├── logo.svg                 # 应用图标 SVG
│   └── tiles/                   # 37 张原始 SVG 矢量麻将牌图标（含红五）
└── weights/                     # 微调后备权重（yolo26n-riichi-ft4.onnx / .pt）
```

---

## 🛠️ 技术栈与环境要求

- **开发语言**：Kotlin 2.2.20（Java 17）
- **UI 框架**：Jetpack Compose + Material 3
- **相机框架**：AndroidX CameraX 1.4.1
- **端侧推理**：Microsoft ONNX Runtime Android 1.20.0
- **系统要求**：Android 8.0（API 26）及以上，Compile / Target SDK 35

### 构建与运行

1. 使用 **Android Studio**（建议 Ladybug 或更新版本，支持 AGP 9.1.0）打开 `android-app/` 目录。
2. 等待 Gradle 同步依赖完成。
3. 连接真机（推荐，用于测试 CameraX 拍照识牌）或启动模拟器，点击 **Run**；或通过命令行构建 Debug APK：

```bash
cd android-app
./gradlew assembleDebug
```

---

## 🙏 开源项目、技术栈与灵感来源

本项目的实现与设计参考并受益于以下开源项目、工具链与作品，在此一并致谢：

### 1. 开源框架与依赖库
- **[Jetpack Compose](https://developer.android.com/compose)** & **[Material 3](https://m3.material.io/)**：用于构建全套声明式原生 Android 界面与动效。
- **[AndroidX CameraX](https://developer.android.com/training/camerax)**：用于实现拍照识牌页面的相机预览与图像采集。
- **[ONNX Runtime](https://github.com/microsoft/onnxruntime)**（MIT License）：微软开源推理引擎，用于 Android 端侧离线加载与运行 YOLO 模型。
- **[Ultralytics YOLO](https://github.com/ultralytics/ultralytics)**：用于目标检测模型训练与 ONNX 导出（客户端使用 YOLO26n 模型架构）。

### 2. 设计灵感与参考来源
- **雀魂（Mahjong Soul / 猫粮工作室 Cat Food Studio）**：
  - 本项目的对局罗盘交互灵感、立直/和牌演出氛围以及部分音效/BGM 素材均参考或源自《雀魂》。
  - **再次声明：相关语音、音效及音乐素材版权归 Cat Food Studio（猫粮工作室）所有，本项目仅作学习研究使用，禁止任何商业用途。**
- **天凤（Tenhou）与常见开源日麻计算器**：
  - 牌型编码体系、向听数搜索、役种判定与符数/番数算点逻辑借鉴了社区通用的日麻规则与算法实现思路。
- **社区矢量麻将牌面资源**：
  - 麻将牌面矢量图标设计参考了开源社区常见的扁平化日麻牌面风格（如 [FluffyStuff/riichi-mahjong-tiles](https://github.com/FluffyStuff/riichi-mahjong-tiles) 等设计风格）。

---

## 📄 开源许可与声明

- 代码部分按开源学习交流目的公开，**禁止将本项目（含代码、模型权重、图标及音视频素材）用于任何商业用途**。
- 使用者需自行承担因违反当地法律法规或第三方素材版权而产生的一切责任。
