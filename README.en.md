<div align="center">
  <img src="icons/logo.svg" alt="RiichiNami Logo" width="128" height="128" />
  <h1>RiichiNami (嶋)</h1>
  <p>A Native Android Companion App for Tabletop Riichi Mahjong</p>
  <p>
    <a href="README.md">简体中文</a> |
    <a href="README.ja.md">日本語</a> |
    <strong>English</strong>
  </p>
</div>

> **⚠️ Disclaimer & Non-Commercial Notice**
>
> **This project is strictly for personal learning and technical research purposes only. Any commercial use, as well as any use for gambling or illegal activities, is strictly prohibited.**
>
> Some background music (BGM), voice lines, and sound effects (SFX) included in this project are copyrighted by **Mahjong Soul (Cat Food Studio)**. These assets are used solely for non-profit educational and demonstration purposes. If you are a copyright holder and wish to have any assets removed, please contact the repository maintainer.

**RiichiNami** is a native Android companion app designed for offline tabletop Riichi (Japanese) Mahjong games. It integrates a **match score compass, offline AI tile recognition via CameraX + ONNX Runtime, a full Yaku/Fu/Han scoring engine, a Yaku encyclopedia, and immersive audio feedback**.

---

## ✨ Key Features

- **Riichi Mahjong Score Compass**
  - Supports both **4-player (Yonma)** and **3-player (Sanma)** modes
  - Tracks prevailing wind, round number, honba sticks, riichi sticks, player scores, and net deltas in real time
  - Supports Riichi declarations, Kita (North) dora in Sanma, exhaustive draw (Ryuukyoku) settlement, Tobi (bust) detection, and final match settlement
  - Up to **30-step Undo** history to prevent accidental taps during tabletop play
  - Built-in seat wind draw, dice roller, and customizable rules / Uma settings
- **Offline AI Tile Recognition**
  - Real-time camera capture powered by **CameraX**
  - Runs a **YOLO26n** model (`yolo26n-bvn.onnx`) locally on-device using **ONNX Runtime**—no internet connection required—to recognize Manzu, Pinzu, Souzu, and Honor tiles, with support for marking Red Fives (Akadora)
  - > **⚠️ Important Notice**: The included YOLO tile recognition model was trained exclusively on **Taiyo Chemicals (大洋化学) AMOS Smart 28mm** mahjong tiles. Using tiles of other brands, fonts, or sizes may result in reduced recognition accuracy. Since the author only owns this single physical set, please collect your own dataset and fine-tune the model if you need support for other mahjong tile sets.
- **Scoring & Settlement Engine**
  - Pure Kotlin core engine implementing shanten calculation, meld decomposition, yaku detection, fu/han calculation, and Ron/Tsumo point distribution
- **Yaku Encyclopedia**
  - Built-in reference guide of Riichi Mahjong yaku, han values, and conditions
- **Immersive Audio & Visuals**
  - Dynamic BGM switching between regular play and Riichi state, plus voice lines and SFX for Riichi, Ron, dice rolls, tile shuffling, and slams

---

## 📂 Directory Structure (`main` branch)

```text
richinami/
├── android-app/                 # Native Android project (Kotlin + Jetpack Compose)
│   └── app/src/main/
│       ├── assets/
│       │   └── yolo26n-bvn.onnx # Bundled YOLO26n ONNX inference model
│       ├── java/sbs/sanka/riichinami/
│       │   ├── audio/           # Audio & BGM/SFX manager (RiichiAudioManager)
│       │   ├── core/            # Tiles, melds, shanten, yaku, and scoring logic
│       │   ├── data/            # Yaku encyclopedia data
│       │   ├── game/            # Game state machine & controller (with Undo)
│       │   ├── ui/              # Compose screens (Compass, Camera, Settlement, Encyclopedia, Dialogs)
│       │   └── vision/          # ONNX Runtime + YOLO26 detection & post-processing
│       └── res/
│           ├── drawable/        # 37 vector mahjong tile drawables (tile_*.xml)
│           └── raw/             # BGM and SFX audio resources
├── icons/
│   ├── logo.svg                 # App logo SVG
│   └── tiles/                   # 37 original SVG mahjong tile icons (including red fives)
└── weights/                     # Fine-tuned backup weights (yolo26n-riichi-ft4.onnx / .pt)
```

---

## 🛠️ Tech Stack & Requirements

- **Language**: Kotlin 2.2.20 (Java 17)
- **UI**: Jetpack Compose + Material 3
- **Camera**: AndroidX CameraX 1.4.1
- **On-Device Inference**: Microsoft ONNX Runtime Android 1.20.0
- **Minimum SDK**: Android 8.0 (API 26) | **Compile / Target SDK**: 35

### Build & Run

1. Open `android-app/` in **Android Studio** (Ladybug or newer recommended for AGP 9.1.0).
2. Wait for Gradle sync to finish.
3. Connect a physical Android device (recommended for CameraX tile recognition) or emulator and click **Run**, or build a Debug APK from the CLI:

```bash
cd android-app
./gradlew assembleDebug
```

---

## 🙏 Open-Source Projects, Inspirations & Acknowledgements

This project was built upon and inspired by the following open-source libraries, tools, and works:

### 1. Open-Source Frameworks & Libraries
- **[Jetpack Compose](https://developer.android.com/compose)** & **[Material 3](https://m3.material.io/)**: Declarative Android UI and animations.
- **[AndroidX CameraX](https://developer.android.com/training/camerax)**: Camera preview and image capture for AI tile recognition.
- **[ONNX Runtime](https://github.com/microsoft/onnxruntime)** (MIT License): On-device offline inference for the YOLO26n model.
- **[Ultralytics YOLO](https://github.com/ultralytics/ultralytics)**: Object detection training and ONNX export (YOLO26n architecture).

### 2. Design Inspirations & References
- **Mahjong Soul / 雀魂 (Cat Food Studio)**:
  - The compass table interaction, Riichi/winning atmosphere, and part of the BGM/voice/SFX assets were inspired by or sourced from *Mahjong Soul*.
  - **Again, copyright for those BGM, voice, and sound effect assets belongs to Cat Food Studio. This project is strictly for learning and research, with commercial use prohibited.**
- **Tenhou & Open-Source Riichi Mahjong Calculators**:
  - Tile indexing, shanten search, yaku evaluation, and fu/han scoring logic draw inspiration from standard community Riichi Mahjong implementations.
- **Community Vector Mahjong Tiles**:
  - Tile vector artwork styling draws inspiration from open-source flat Riichi tile sets (such as [FluffyStuff/riichi-mahjong-tiles](https://github.com/FluffyStuff/riichi-mahjong-tiles)).

---

## 📄 License & Notice

- The source code is shared for **educational and research purposes only**. **Commercial use of any part of this repository (code, model weights, icons, or audio assets) is strictly prohibited.**
- Users are solely responsible for ensuring compliance with local laws and third-party copyrights.
