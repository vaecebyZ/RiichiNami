<div align="center">
  <img src="icons/logo.svg" alt="RiichiNami Logo" width="128" height="128" />
  <h1>RiichiNami（嶋）</h1>
  <p>リアル対局向けのネイティブ Android リーチ麻雀サポートアプリ</p>
  <p>
    <a href="README.md">简体中文</a> |
    <strong>日本語</strong> |
    <a href="README.en.md">English</a>
  </p>
</div>

> **⚠️ 免責事項・利用規約**
>
> **本プロジェクトは個人の学習および技術研究のみを目的として公開されており、いかなる商用利用も固く禁じます。また、賭博や違法行為への使用も禁止します。**
>
> 本プロジェクトに含まれる一部の BGM・音声・効果音素材の著作権は **雀魂（Cat Food Studio）** に帰属します。これらの素材は非営利の学習・デモ用途のみに使用しており、権利上の問題がある場合は速やかに削除いたしますのでご連絡ください。

**RiichiNami** は、オフラインのリーチ麻雀（日本麻雀）対局をサポートするネイティブ Android アプリです。**対局点数コンパス、CameraX による AI 牌認識、役・符・飜の自動計算、役一覧図鑑、臨場感のあるサウンド演出**などを備えています。

---

## ✨ 主な機能

- **リーチ麻雀 対局コンパス**
  - **四人麻雀** / **三人麻雀** モード切替に対応
  - 場風・局数・本場・供託（リーチ棒）・各家の持ち点・収支をリアルタイムに記録
  - リーチ宣言、三麻の北抜き、流局精算、トビ終了判定、終局精算に対応
  - 誤操作防止のため最大 30 手の **取り消し（Undo）** 機能を実装
  - 場所決め（親決め）、サイコロ、ルール・ウマ（Uma）設定ダイアログを搭載
- **AI カメラ牌認識（オフライン推論）**
  - **CameraX** によるリアルタイム撮影
  - **ONNX Runtime** を用いて端末ローカルで **YOLO26n** モデル（`yolo26n-bvn.onnx`）を実行し、萬子・筒子・索子・字牌の自動認識および赤ドラ指定をサポート
  - > **⚠️ 重要なお知らせ**：同梱の YOLO 牌認識モデルは **大洋化学 AMOS Smart 28mm** の麻雀牌のみで学習されています。他社製・異なるフォントやサイズの麻雀牌を使用した場合、認識精度が低下する可能性があります。作者の手元にこの 1 セットしか実物がないため、他の麻雀牌に対応させたい場合は各自でデータ収集・追加学習を行ってください。
- **和了点数計算エンジン**
  - Kotlin で実装されたシャンテン数計算、面子・副露分解、役判定、符・飜計算、ロン／ツモ時の点数配分ロジックを内蔵
- **役一覧図鑑**
  - リーチ麻雀の主な役と飜数・成立条件を対局中でもすぐに確認可能
- **サウンド＆BGM 演出**
  - 対局 BGM とリーチ中の BGM 自動切替に加え、リーチ発声、ロン発声、サイコロ、洗牌、打牌／めくり効果音を搭載

---

## 📂 ディレクトリ構成（`main` ブランチ）

```text
richinami/
├── android-app/                 # Android ネイティブプロジェクト（Kotlin + Jetpack Compose）
│   └── app/src/main/
│       ├── assets/
│       │   └── yolo26n-bvn.onnx # アプリ内蔵 YOLO26n ONNX 推論モデル
│       ├── java/sbs/sanka/riichinami/
│       │   ├── audio/           # オーディオ・BGM/SFX 管理（RiichiAudioManager）
│       │   ├── core/            # 牌・副露・シャンテン数・役・符飜計算コア
│       │   ├── data/            # 役図鑑データ
│       │   ├── game/            # 対局状態管理・コントローラ（Undo 対応）
│       │   ├── ui/              # Compose UI（コンパス、カメラ、精算、図鑑、ダイアログ）
│       │   └── vision/          # ONNX Runtime + YOLO26 検出・後処理
│       └── res/
│           ├── drawable/        # ベクター麻雀牌アイコン 37 種（tile_*.xml）
│           └── raw/             # BGM・効果音リソース
├── icons/
│   ├── logo.svg                 # アプリアイコン SVG
│   └── tiles/                   # SVG 麻雀牌アイコン原データ 37 種（赤五含む）
└── weights/                     # ファインチューニング済みバックアップ重み（yolo26n-riichi-ft4.onnx / .pt）
```

---

## 🛠️ 技術スタック・動作環境

- **開発言語**：Kotlin 2.2.20（Java 17）
- **UI フレームワーク**：Jetpack Compose + Material 3
- **カメラ**：AndroidX CameraX 1.4.1
- **オンデバイス推論**：Microsoft ONNX Runtime Android 1.20.0
- **対応環境**：Android 8.0（API 26）以上、Compile / Target SDK 35

### ビルドと実行

1. **Android Studio**（AGP 9.1.0 対応の Ladybug 以降を推奨）で `android-app/` を開きます。
2. Gradle の同期完了を待ちます。
3. 実機（CameraX 牌認識のテストに推奨）またはエミュレータを接続して **Run** をクリックするか、以下のコマンドで Debug APK をビルドします：

```bash
cd android-app
./gradlew assembleDebug
```

---

## 🙏 オープンソース・参考プロジェクトと著作権表示

本プロジェクトの実装およびデザインは、以下のオープンソースプロジェクト・ツール・作品から多くの着想と恩恵を受けています。

### 1. オープンソースライブラリ・技術スタック
- **[Jetpack Compose](https://developer.android.com/compose)** & **[Material 3](https://m3.material.io/)**：宣言的 Android UI およびアニメーションの構築に使用。
- **[AndroidX CameraX](https://developer.android.com/training/camerax)**：牌認識用カメラプレビューおよび撮影機能の実装に使用。
- **[ONNX Runtime](https://github.com/microsoft/onnxruntime)**（MIT License）：Android 端末上でのオフライン YOLO モデル推論に使用。
- **[Ultralytics YOLO](https://github.com/ultralytics/ultralytics)**：物体検出モデルの学習および ONNX エクスポートに使用（YOLO26n アーキテクチャ）。

### 2. デザイン着想・参考元
- **雀魂（Mahjong Soul / Cat Food Studio）**：
  - 対局コンパスの UI/UX、リーチ・和了時の演出、および一部の BGM・音声・効果音素材は『雀魂』を参考または引用しています。
  - **重ねて明記いたしますが、関連する音声・効果音・BGM 素材の著作権は Cat Food Studio に帰属します。本プロジェクトは学習・研究目的のみであり、商用利用は一切禁止です。**
- **天鳳（Tenhou）およびオープンソースの麻雀点数計算アルゴリズム**：
  - 牌の内部表現、シャンテン数探索、役判定、符・飜計算の設計はコミュニティで広く知られる日麻ルールおよび実装手法を参考にしています。
- **コミュニティのベクター麻雀牌デザイン**：
  - 麻雀牌のベクターアイコンは、オープンソースコミュニティのフラットな麻雀牌デザイン（[FluffyStuff/riichi-mahjong-tiles](https://github.com/FluffyStuff/riichi-mahjong-tiles) など）を参考にしています。

---

## 📄 ライセンス・注意事項

- 本リポジトリのコードは学習・研究目的でのみ公開されており、**コード・モデル重み・アイコン・音声素材を含むすべての要素の商用利用を禁止します**。
- 本プロジェクトの利用により生じた法令違反や権利侵害等について、作者は一切の責任を負いません。
