# CLAUDE.md

AK Garden Breeding（Mod ID: `ak_garden`）の開発ガイド。仕様の正本は [Docs/設計書.md](Docs/設計書.md)。仕様を変えるときは、先に設計書を更新する。

## 基本ルール

- ユーザーへの回答・説明は**日本語**で書く。
- 設計書も日本語で書く。文体は既存の設計書に合わせる（です・ます調ではなく「〜する」「〜にする」の常体、短い文、表を多用。むずかしい漢語より、やさしい言い方を選ぶ。例：「株」「掛け合わせ」「適合度」「裏の世代」）。
- 未決定事項・作業は `TODO.todo`（VS Code 拡張 Todo+ の形式）に残す。
- **変更履歴**：0.1.0 より後に入れた、遊ぶ人に見える変更は `Docs/release/CHANGES.md` の「未リリース」に、遊ぶ人向けの言葉で書く（追加・変更・修正。設定を足したら設定名も書く。公開前の機能を直した時は、その機能の「追加」の説明を書き直す）。短い版 `Docs/release/CHANGES-short.md`（投稿ページの更新履歴用、1つの変更を1行）も合わせて直す。`release.bat`を実行したら、両方の「未リリース」の見出しをそのバージョンと日付に変え、新しい「未リリース」を上に作る。同時に投稿ページの下書き `Docs/release/post-draft.md` の「更新履歴」の先頭に、そのバージョンの `CHANGES-short.md` を1行にまとめて足し、機能を足した時は「できること」と zip の `src/dist/README.txt` も直す（手本は AK Trade Expansion の `docs/release/CHANGES.md`）

## プロジェクト概要

花を掛け合わせて、まだ誰も見たことのない花を咲かせる Minecraft の Fabric Mod。遊びの種類は「のんびり・収集」。遺伝はメンデルの法則をかんたんにした形に、遺伝的アルゴリズムの考え方（交叉・突然変異・環境への適合）を入れたもの。

- Minecraft Java Edition 26.4.1 / Fabric Loader 0.20.1 以上 / Fabric API 0.170.1+26.4.1 / Java 25（26.3 から 26.4 に移したのは 2026-12-09、26.4.1 は 2026-12-30。移し方の覚え書きは `../Minecraft26.4移行ガイド.md`）
- Gradle は JDK 25 で動かす。JDK の場所はリポジトリではなく、ユーザーの `~/.gradle/gradle.properties` の `org.gradle.java.home` に書く（PC ごとに違うため。2026-12-17 に `gradle.properties` から移した）
- Mod ID：`ak_garden`、パッケージ：`com.akf.garden`、Maven グループ：`com.akf`
- 単独で動く。AK Trade Expansion（`../AkTradeExpansionMod`）は任意の連携（設計書 11章）

## 現在の状態

- **実装中**。[Docs/設計書.md](Docs/設計書.md) 初版ドラフト（もとは `NextMod案` の案９.md）。
- 段階1〜13 まで済み（段階11 のゲーム内確認は 0.0.41 で遊んで済ませた。2026-12-02）。次は 0.1 のリリース（段階14）。遊ぶ人のゲーム（Prism の Fabric26.3。26.4 版は 26.4 の構成が要る）に入っている jar が古いことがあるので、不具合の話はまず版を確かめる
- 遊びの決まりの数は `config/GardenConfig`（設定の型）から `breeding/GardenRules` に移して使う。設定を足す時は 8.2 の手順（型・補正・画面・言語・README）に `GardenRules.apply` も加える
- テクスチャ・モデル・ブロックステートは `Source/GardenBreeding/tools/assets/gen.js` で作る（`node tools/assets/gen.js`）。手で書き換えず、スクリプトを直して作り直す。
- Mod のアイコン（`assets/ak_garden/icon.png`）は `tools/icon/genicon.js` で作る（`node tools/icon/genicon.js`）。32×32 の絵を 4 倍にする
- レシピの解禁（`data/ak_garden/advancement/recipes/`）は `tools/data/recipes.js` で作る（`node tools/data/recipes.js`）。レシピを足したら表に足して作り直す
- 名前付き品種のキーが野生の花の見た目と重ならないかは `tools/data/wildcheck.js` で確かめる（`node tools/data/wildcheck.js`）。`variety` や `wild` を変えたら実行する
- Trade Expansion 連携のデータ（`data/ak_garden/ak_trade_expansion/`）は `tools/data/trade.js` で作る（`node tools/data/trade.js`）。名前付き品種や系統の見本を変えたら作り直す。系統の見本は `ModStrains` とスクリプトの両方にあるので、そろえる。花屋の建物の定義（`facility/florist.json`）もこのスクリプトで作る
- 花屋の建物の構造物（`data/ak_garden/structure/facility/<土地>/florist.nbt`）は `tools/structures/genflorist.js` で作る（`node tools/structures/genflorist.js`）。Trade Expansion の構造物の決まり（北向き・前が z = 0・看板が中心）に合わせる
- 最初に出す版（0.1）には、段階11 までに作ったものに、作物の品種改良（段階12）と連携の続き（段階13：依頼のお題・花屋）を足して出す（設計書 14章）。段階12・13 は作った（0.0.26〜0.0.28。Trade Expansion 0.3.28・0.3.29 が要る）。0.1 のリリース（`release.bat`）はユーザーに確かめてから

## ディレクトリ構成

| パス | 内容 |
| --- | --- |
| [Docs/設計書.md](Docs/設計書.md) | 設計書（要件 R1〜R13、遺伝の仕組み、ブロック・アイテム、図鑑、品評会、設定、データパック、永続データ、連携、実装の進め方） |
| `Source/GardenBreeding/` | Gradle プロジェクト（Fabric Loom。`src/main`・`src/client`・`src/test`（`core/` の単体テスト）・`src/gametest`（ゲーム内の自動テスト、テスト用 Mod `ak_garden_test`）） |
| `TODO.todo` | 決めること・作業（Todo+ の形式） |

## 環境

- Loom は難読化なし版向け（プラグイン ID `net.fabricmc.fabric-loom`、1.20-SNAPSHOT）。依存は `implementation` / `compileOnly` / `localRuntime` で書き、`modImplementation` などの `mod*` 系は使わない
- 識別子は `Identifier`（`ResourceLocation` ではない）
- Minecraft 26.x は難読化されていない。**名前は Mojang 公式名を使う**（Yarn の名前は使わない）
- 任意の依存：Mod Menu `22.0.0-rc.3`・YACL `3.9.12+26.4-fabric`（`compileOnly` と `localRuntime`。jar に同梱しない。`fabric.mod.json` の `suggests`）
- AK Trade Expansion：`compileOnly`（API の jar だけ、`gradle.properties` の `trade_expansion_version`）。開発中は Trade Expansion で `gradlew publishToMavenLocal` をして、`mavenLocal()` から `com.akf.tradeexpansion:ak_trade_expansion:<版>:api` に依存する

## 実装ルール（詳細は設計書）

- **`core/` は純粋な計算**：遺伝子・交叉・突然変異・適合度・裏の世代・近交・目標への近さ・色と見た目のキー・珍しさ・品評会の点数。Minecraft のクラスを使わない。乱数は外から渡す。単体テストはここに書く（設計書 12.2）
- 環境の値の読み取り（バイオーム・光・水・土）だけは Minecraft 側（`env/`）で行い、数にして `core/` に渡す
- **サーバーが正**：掛け合わせの結果、図鑑の更新、品評会の結果はすべてサーバーで決める。クライアントは表示だけ
- `src/main` からクライアントのクラスを使わない。YACL が無い時は設定画面のクラスを読み込まない
- 連携のクラスは `FabricLoader.isModLoaded("ak_trade_expansion")` の時だけ読み込む
- 遺伝子は品種の花のブロックエンティティと、アイテムのデータコンポーネント `ak_garden:genome` に持つ。切り花は `ak_garden:variety`（見た目のキー）だけ、登録品種なら `ak_garden:registered` も持つ。**切り花に付加情報を増やさない**（Trade Expansion の商品は付加情報の全部一致で数えるため。設計書 11章）
- `genome` には `format`（版番号）を持たせ、新しい項目は省略可能にする。保存項目名は snake_case
- SavedData は `ak_garden:almanac`（プレイヤーごとの図鑑）・`ak_garden:show`（品評会）・`ak_garden:registry`（登録品種の名簿）・`ak_garden:clock`（花の時刻。ベッドで飛ばした時間の累計）
- データパックは `data/ak_garden/ak_garden/{strain,color_map,variety,wild,theme}/`。`/reload` で読み直す
- 育種の苗床は「遅れて計算する」（開いた時・読み込んだ時に、過ぎた時間の分をまとめて計算する）
- 言語ファイルは `ja_jp.json` と `en_us.json` の両方
- コマンドは `/akgarden`（管理者用）

## 設計書を編集するとき

- 仕様を変えるときは、関係する箇所（要件一覧 1.1、用語 1.3、設定項目 8.2、データパック 9章、永続データ 10章、コマンド・テスト 12章、決めること 13章、実装の進め方 14章）もそろえる。
- 設定を足したら、設計書 8.2 と、実装では設定の型（Codec）・範囲の補正・設定画面・言語ファイル・README の設定一覧を一緒に直す。
- 決めたことは設計書 13.1 から本文に移し、`TODO.todo` の項目を完了にする。

## Minecraft / Fabric の API を確認するとき

設計書に書く API 名は、推測ではなく jar を `javap` で調べて確認する。

- Minecraft：`%USERPROFILE%\.gradle\caches\fabric-loom\26.4.1\minecraft-common.jar`（クライアントだけのクラスは同じ所の `minecraft-client-only.jar`）
- Fabric API の各モジュール：`%USERPROFILE%\.gradle\caches\modules-2\files-2.1\net.fabricmc.fabric-api\`
- `javap` は PATH に無い。`C:\Program Files\Android\openjdk\jdk-21.0.8\bin\javap.exe` を使う。
- 作りの手本は AK Trade Expansion（`../AkTradeExpansionMod`）。設定画面（設計書 Q35・G章）、他 Mod 向けの API（S章）、ゲーム内の自動テスト（`src/gametest`）はそちらに合わせる。

## ビルド

- **実装したら、`build.bat` でビルドしてからコミットする**（ユーザーの指示）。版は下の「版の付け方」。
  - `build.bat`：普段のビルド。`gradlew build`。版は上げない（開発中の版が自動で付く）。`build.bat gametest` ならサーバーの自動テストもする
  - `release.bat patch` / `minor` / `major`：公開用。版を上げ、`Docs/release/CHANGES.md`・`CHANGES-short.md` の「未リリース」を版と日付にして、`gradlew build releaseZip -Prelease`（jar と、配布用の zip `build/distributions/AKGardenBreeding-<版>+26.3.zip`：jar・LICENSE・`src/dist/README.txt`。README.txt の `@VERSION@` は版に置き換わる。遊ぶ人向けの説明を変えたら README.txt も直す）。続けて投稿ページのサムネイル（`Docs/release/thumbnail.png`、1280×720、版の番号入り。`tools/thumbnail/genthumb.ps1` を pwsh で実行する。Windows PowerShell 5 では日本語が化ける）を作り直し、投稿用のスクリーンショット（`shots.bat`）も撮り直す（ゲームの窓が数分開く）。**ユーザーに確認してから実行する**
  - `shots.bat`：クラフターズコロニーの投稿ページ（下書きは `Docs/release/post-draft.md`）用のスクリーンショット4枚（庭・図鑑・育種の苗床・品評会の看板、1920×1080）を `Docs/release/Screenshot/auto/` に撮る（`runClientGameTestShots`、テストの `PostScreenshots`。決まったシードの普通の世界のスポーン地点に庭を作って撮る。版は上げない。窓が数分開く、操作しない）。手本は Trade Expansion の `shots.bat`
  - GitHub Releases：タグ `v<版>` を push すると、`.github/workflows/release.yml` がビルドとテスト（`build runGameTest releaseZip -Prelease`）をして Release を作り、zip と jar を付ける。説明は `Docs/release/CHANGES.md` のその版の所と `Docs/release/post-github.md` の「ここから下」の所（英語と日本語）。タグと `gradle.properties` の版が違うと止まる。CI には Trade Expansion の API が無いので、`trade_expansion_version`（例 `0.5.0+26.4`）の `+` より前の版のタグ（`v0.5.0`）の Trade Expansion の GitHub Release から `ak_trade_expansion-<版>-api.jar` を落とし、手元の Maven の形（`~/.m2`）に置いてからビルドする。そのため **Trade Expansion のその版の Release に api.jar を付けておく**（`gh release upload v<版> -R sr2200/AkTradeExpansionMod build/libs/ak_trade_expansion-<版>-api.jar`）。前は Trade Expansion を CI でビルドしていたが、Maven Central の 429 で 0.2.0 が止まったのでやめた（0.2.0 の Release は手元の zip と jar で `gh release create` した）。手本は AK Evolving Blueprints の `release.yml`
- コミットのメッセージに版は入れない（ビルドのたびに版が上がらなくなったため。2026-12-04）。公開の時だけ「0.2.0 を公開する」のように書く
- 版の付け方（2026-12-04 に変えた。テンプレート `../_ModTemplate` と同じ）：
  - 版は `大.中.小+Minecraft の版`（例 `0.2.0+26.4.1`）。`+` から後ろは版の比べ方に使われない
  - 小は直しだけ（`release.bat patch`）、中は機能を足した・変えた（`release.bat minor`）、大はワールド・設定・データパックの形が変わる（`release.bat major`）。`0.x` はベータ版で、`1.0.0` にする時はユーザーが決める
  - `gradle.properties` の `version` は**最後に公開した版**。変えるのは `release.bat`（`tools/version/bump.ps1`）だけ。手で書きかえない
  - 開発中のビルドは `build.gradle` が自動で `<次の小の版>-dev.<タグ v<版> からのコミット数>+26.4.1` にする（例 `0.1.1-dev.3+26.4.1`）。公開用は `-Prelease` を付ける（`release.bat` が付ける）
  - 公開したら、コミットしてからタグ `v<版>`（例 `v0.2.0`。Minecraft の版は付けない）を付けて push する（ユーザーに確認してから）
- **ゲーム内の自動テスト（`runGameTest`・`runClientGameTest`・`build.bat gametest` など）は、ユーザーに言われた時だけ実行する**（ユーザーの指示）。普段は `build.bat`（単体テストまで）でよい。テストのケースは段階ごとに書き足しておく
- この環境では今のフォルダのプログラムを名前だけでは実行できないので、`cmd /c "<フルパス>\build.bat"` のようにフルパスで呼ぶ

```sh
cd Source/GardenBreeding
build.bat                           # 普段のビルド（版は上げない）
./gradlew build                     # ビルドと単体テスト。成果物は build/libs/ak_garden-<版>.jar（開発中は ak_garden-0.1.1-dev.3+26.4.jar の形）
./gradlew runGameTest               # サーバーの自動テスト（結果は build/autotest/server-results.json）
./gradlew runClientGameTest         # クライアントの自動テスト（窓が開く）。26.4 の Vulkan で窓の大きさを変えると落ちる時は -Pautotest.backend=opengl を付ける
./gradlew runClientGameTestMinimal  # Mod Menu・YACL を外したクライアントの自動テスト
./gradlew runClient                 # 開発用クライアントで起動
./gradlew runServer                 # 開発用サーバーで起動
```

## TODO.todo の更新

2026-12-31 に決めた（AK Trade Expansion で、古い記録と新しい記録が食いちがったり、置き場所をまちがえたりしたため。全部の Mod で同じ。正本は `../_ModTemplate/template/CLAUDE.md`）。

- **確かめる項目の置き場所は「残っている確かめ方」で決める**（項目の名前や、もともとあった場所では決めない）。項目が多くなったら、次のまとまりに分ける（少ないうちは分けなくてよい）：
  - 記録で判定：ログと保存データの数値で決まる。「数値を見て判定できる」（もう決められる）と「データ不足で判定できない」に分ける。後ろの方には「足りないもの」（何の記録が、あとどれだけ要るか）を必ず書く
  - 画像で判定：画像だけで決まるもの。動き・重さ・音・数値のつり合いは入れない
  - 動かして判定：ゲームを動かして Claude が確かめる。感想待ち：ユーザーの好みで決まる。1人ではできない：2人か別のサーバーが要る
- 確かめ方が2つ以上残る項目は、項目を分ける。1つだけ残ったら、その場所へ移す
- 一部が済んだら、題名から済んだ部分を消して「→ 済み：」に短く書く。題名には残っていることだけを書く。タグ（`@画像`・`@感想` など）も済んだら外す
- 記録の行（→）は書き足さず、今の結論に**書きかえる**（前の数値や「まだ0回」を残さない）。判定した日か版を書く
- 「集計がまだ無い」「まだ使っていない」と書く前に、ログと今ある集計を確かめる
- ユーザーが決めたことは、日付と一緒に「決めたこと」と書き、同じ問いを残さない。問題を見つけて直すか決まっていない時は、次にすることとして書く
- 終わった項目は `✔` と `@done` を付けて、すぐ `Archive` の先頭へ移す。PR をマージしたら、項目の中の「マージした後に」やブランチ名も直す
- 更新したら、同じ機能の名前で `TODO.todo` を検索し、ほかの項目と食いちがっていないかを見る

## 作業の流れ（ブランチと PR）

2026-12-12 に決めた（AK Evolving Blueprints と同じ）。

| 場面 | すること |
| --- | --- |
| 小さな直し（文書・1か所の直し） | `main` に直接コミットしてよい（push はユーザーに確かめてから） |
| 機能の追加・大きな直し | 始める前に `main` からブランチ（例：`feature/bee-pollination`・`fix/crash-on-join`）を作り、そこにコミットする（`main` には直接コミットしない）。できたら push して PR にし、手元で `build.bat` が通ったことを確かめてから（PR で動く CI は無い）マージする。PR の本文は日本語で、変えたことと確かめたこと（ビルド・テスト）を書く |
| Issue を直す | コミットか PR の本文に `Closes #<番号>` と書く（マージした時に Issue が閉じる） |

- Minecraft の版ごとのブランチ（2026-12-30）：`main` は 26.4.1。26.4 向けの直しは `mc-26.4`（26.4.1 に上げる直前の `main`）で行い、両方に要る直しは `main` でコミットしてから `git cherry-pick` で `mc-26.4` に写す（`main` を `mc-26.4` にマージしない）。`mc-26.4` でビルドすると `my_mods` の jar が 26.4 用に入れ替わる（`-PnoCopyMyMods` で止められる）
- 作業を始める時は今のブランチを確かめる（`git branch --show-current`）。続きの作業は、`TODO.todo` やブランチ名を見て、そのブランチで行う
- ブランチの push・PR を作ること・PR のマージ・ブランチの削除・Issue を閉じることは、ユーザーに言われた時だけ行う
- 公開（`release.bat`・タグ `v<版>`）は、PR をマージした後の `main` で行う
- Claude Code の `/ship`（コミット・push・PR 作り・CI の見張り）を使ってもよい。ユーザーが打った時だけ動く
