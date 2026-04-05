# KotobaAid (PoC)

KotobaAid は、Pixel 7 Pro を主対象にしたオンデバイス文章支援 Android アプリの PoC です。  
短文の言い換え・校正・タイトル生成・要約を、クラウド API 前提ではなく端末内推論で実行する構成を目指しています。

## 目的

- オフライン中心の日本語文章支援 UX を検証する
- Gemma 4 / Gemma 3n のモデル差をアプリ内で比較しやすくする
- text-only / image+text の両経路を同一アプリで扱える設計にする
- 将来のモデル追加をしやすい MVVM + 抽象化構成にする

## 想定ユースケース

- メモやチャット文の自然な言い換え
- 軽い文章校正
- 入力文の要点タイトル作成
- オフラインでの短文要約
- 将来拡張: 画像付きの要約・タイトル補助

## 対象端末

- 主対象: Pixel 7 Pro
- minSdk: 31 (Android 12)
- targetSdk: 35

## Gemma 4 / Gemma 3n 比較と採用方針

公式情報確認先 (2026-04 時点):
- https://ai.google.dev/gemma/docs/core
- https://ai.google.dev/gemma/docs/gemma-3n
- https://ai.google.dev/edge/litert-lm/overview
- https://ai.google.dev/edge/litert-lm/android
- https://ai.google.dev/edge/mediapipe/solutions/genai/llm_inference

比較サマリ:
- Gemma 3n:
  - 低リソース端末向け最適化 (E2B/E4B, PLE caching, conditional loading)
  - text + image(+audio) のマルチモーダル設計が明確
  - モバイル実装での現実性が高い
- Gemma 4:
  - 高性能で将来性が高い
  - LiteRT-LM でのサポート進展はあるが、端末メモリ・モデルサイズ・運用条件の影響が大きい
  - PoC 初期段階では「まず確実に動く導入」が重要

本 PoC での扱い:
- Gemma 3n: 実動優先の主実装 (text + optional image)
- Gemma 4: 同一インターフェースで差し替え可能な adapter 重視実装
  - 画像入力も有効化済み (image+text)
  - ただし読み込む Gemma 4 モデルが vision 対応ビルドであることが前提

## 実装範囲 (実動 / 拡張前提)

実動実装:
- 単画面 Compose UI
- 日本語 / 英語 UI の明示切替
- モード選択: 言い換え / 校正 / タイトル生成 / 要約
- 翻訳モード: 日本語→英語 / 英語→日本語
- モデル選択: Gemma 3n / Gemma 4
- モデル読み込み: 端末ファイル選択で明示的に取り込み
- モデルダウンロード: URL 指定で .litertlm を直接保存
- モデル永続化: 読み込み済みモデルパスと選択モデルを保持
- 画像選択: OpenDocument で JPEG/PNG 1枚選択、プレビュー、読み込み検証
- カメラ入力: カメラアイコンから起動、画面下ボタンに現在入力中プロンプトを1行表示し、撮影と同時に推論実行
- カメラ前面/背面の切替
- カメラ画面上で入力プロンプト文言の読み上げ
- MediaProjection による画面1枚取得 + フローティングオーバーレイ解析
  - 画面を1枚キャプチャ
  - 画面内テキスト抽出
  - プロンプトに沿って説明/要約を生成
  - オーバーレイ上で進捗・検知テキスト・出力表示、コピー、読み上げ
- 推論状態管理: Loading / Ready / Generating / Error
- 入力長バリデーション
- 出力コピー
- PromptBuilder + PromptTemplateRepository 分離
- AiModelRunner 抽象 + RunnerFactory

拡張前提:
- ストリーミング表示 (現状は1回応答)
- モデルダウンロード進捗表示 / 再試行制御 / 認証付き配布対応
- ベンチマーク表示

## 技術構成

- 言語: Kotlin
- UI: Jetpack Compose (Material 3)
- アーキテクチャ: MVVM
- 推論: LiteRT-LM Kotlin API
- 画像プレビュー: Coil
- 構成分離:
  - UI: ui/screen, ui/state
  - ViewModel: ui/viewmodel
  - Domain: domain/model, domain/prompt, domain/inference
  - Inference/Data: data/inference, data/image, data/error

## 依存関係 (主要)

- com.google.ai.edge.litertlm:litertlm-android
- androidx.compose (BOM)
- androidx.lifecycle (runtime/viewmodel/compose)
- io.coil-kt:coil-compose

## モデルファイルの入手と配置

本アプリでは次の 3 通りを利用できます。

1. アプリ内で URL からダウンロード
2. アプリ内で端末ファイルを明示読み込み
3. 従来どおり手動配置

### 1) モデル取得

Gemma 利用条件に同意してモデルを取得
- 例: Hugging Face の Gemma / LiteRT community

### 2) 手動配置する場合の保存先

端末上にモデル配置ディレクトリを作成
- /sdcard/Android/data/com.kazumaproject.kotobaaid/files/models

### 3) ファイル名例

ファイルを配置
- Gemma 3n 候補ファイル名例:
  - gemma-3n-E2B-it-litert-lm.litertlm
  - gemma-3n-e2b-it-litert-lm.litertlm
- Gemma 4 候補ファイル名例:
  - gemma-4-E2B-it-litert-lm.litertlm
  - gemma-4-e2b-it-litert-lm.litertlm

ADB 例:

~~~bash
adb shell mkdir -p /sdcard/Android/data/com.kazumaproject.kotobaaid/files/models
adb push gemma-3n-E2B-it-litert-lm.litertlm /sdcard/Android/data/com.kazumaproject.kotobaaid/files/models/
~~~

### 4) アプリ内で明示読み込みする場合

1. モデル選択 (Gemma 3n / Gemma 4)
2. モデル管理セクションの「端末からモデルを読み込む」を押す
3. .litertlm ファイルを選択
4. アプリ内保存後に自動初期化

### 5) アプリ内で URL ダウンロードする場合

1. モデル選択 (Gemma 3n / Gemma 4)
2. モデルURLを入力
3. 「URLからダウンロード」を押す
4. 保存完了後に自動初期化

## 初回起動時の注意

- 初回モデル初期化は時間がかかる場合があります
- GPU 初期化失敗時は CPU にフォールバックします
- モデル未配置時はエラー表示に想定パスを出します
- 端末から取り込んだモデルはアプリ再起動後も保持されます
- 選択中モデルも再起動後に復元されます

## オフライン動作の前提

- 推論自体はローカル実行を想定
- モデルダウンロードは事前準備が必要
- 本体実行時にクラウド API 呼び出しは行いません

## パフォーマンス上の注意

- 入力文字数は 1200 文字に制限
- 画像は JPEG/PNG、8MB 上限
- モデルサイズが大きいほど初期化時間・メモリ使用量が増加

## 画像入力時の注意

- 現在の PoC では Gemma 3n で画像入力を有効化
- Gemma 4 も画像入力を有効化
- ただし Gemma 4 のモデルファイル自体が vision 非対応の場合は推論エラーになります
- URI は OpenDocument 経由で取得し、読み込み失敗時は UI に明示
- カメラ機能は `CAMERA` 権限が必要です
- 画面解析オーバーレイは「他アプリ上に表示」権限と画面キャプチャ許可が必要です

## 既知の制限

- 生成結果は逐次ストリーミング表示ではなく、完了後表示
- モデル配布/更新 UI は基本機能のみ (進捗表示・認証付き配布は未対応)
- 長文・高解像度画像では応答遅延が目立つ可能性
- 端末依存で GPU/NPU 可用性が変動

## モデルごとの制限

- Gemma 3n:
  - 本 PoC の主実装
  - image+text を利用可能
- Gemma 4:
  - adapter 重視の実装
  - image+text を有効化済み
  - vision 対応の Gemma 4 .litertlm を使用する必要あり

## 対応状況が変わった際の確認ポイント

- LiteRT-LM Android ガイド更新
- Gemma 4 / Gemma 3n モデルカード更新
- MediaPipe LLM Inference の deprecation 方針変更
- モデル配布形式 (.litertlm, .task) の運用差

## セットアップ

~~~bash
./gradlew :app:assembleDebug
~~~

Android Studio で開く場合:
1. プロジェクトを開く
2. Gradle Sync
3. 実機 (Pixel 7 Pro 推奨) で実行

## 実行手順

1. アプリ起動
2. モデル選択 (Gemma 3n / Gemma 4)
3. 表示言語を日本語/英語から選択
3. モデル管理で「端末読み込み」または「URLダウンロード」を実行
4. 処理モード選択
5. 入力文を入力
6. 必要なら画像を選択 (Gemma 3n / Gemma 4 の vision 対応モデル時)
7. 実行
8. 出力をコピー

補足:
- 通常モードでは、表示言語を日本語にすると日本語出力、英語にすると英語出力を優先します。
- 翻訳モードでは、表示言語に関わらずモードの変換方向を優先します。

## テスト

~~~bash
./gradlew :app:testDebugUnitTest
~~~

## 今後の拡張案

- 応答ストリーミング UI
- モデルダウンロード管理 UI
- 生成履歴保存と比較 UI
- 推論速度・TTFT の簡易ベンチ可視化
- より詳細なユニットテスト / UI テスト
