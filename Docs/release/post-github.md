# 投稿ページの下書き（GitHub Releases）

GitHub Releases の説明の、版ごとに変わらない所。英語と日本語の両方で書く（英語が上）。
タグ `v<版>` を push すると、`.github/workflows/release.yml` が説明を次の順に作る（手で貼らなくてよい）：

1. `CHANGES.md` のその版の所（変わったこと）
2. このファイルの「ここから下」の所（動く環境・入れ方）

- `<版>` は release.yml が本当の版に置きかえる
- 内容は [post-draft.md](post-draft.md)・`Source/GardenBreeding/src/dist/README.txt` と食い違わないようにする。英語は Claude に訳してもらう
- 出した後に直す時は `gh release edit v<版> --notes-file <ファイル>`

<!-- ↓ ここから下を貼る ↓ -->

---

## Download

`AKGardenBreeding-<版>+26.4.1.zip` contains the mod (`ak_garden-<版>+26.4.1.jar`), a Japanese guide (README.txt) and LICENSE. You can also download the jar by itself.

## Requirements

- Minecraft Java Edition 26.4.1
- Fabric Loader 0.20.1 or later
- Fabric API 0.170.1+26.4.1 or later (required)
- Java 25 or later
- Mod Menu and YACL (optional, for the in-game config screen)
- AK Trade Expansion for 26.4.1 (optional: cut flowers, plants and seeds sell at its markets, and flower requests and a florist building are added)
- Install on both the server and the client

## Install

1. Install Fabric Loader for Minecraft 26.4.1
2. Put Fabric API and `ak_garden-<版>+26.4.1.jar` into the `mods` folder (remove older `ak_garden-*.jar` first)
3. (Optional) Put Mod Menu, YACL and AK Trade Expansion into the `mods` folder

Please back up your world before installing.

---

## ダウンロード

`AKGardenBreeding-<版>+26.4.1.zip` に、Mod 本体（`ak_garden-<版>+26.4.1.jar`）・説明書（README.txt）・LICENSE が入っています。jar だけでもダウンロードできます。

## 動く環境

- Minecraft Java Edition 26.4.1
- Fabric Loader 0.20.1 以上
- Fabric API 0.170.1+26.4.1 以上（必須）
- Java 25 以上
- Mod Menu・YACL（任意。ゲーム内の設定画面）
- AK Trade Expansion の 26.4.1 版（任意。切り花・株・種が市場で売れ、花の依頼と村の建物「花屋」が加わる）
- サーバーとクライアントの両方に入れてください

## 入れ方

1. Minecraft 26.4.1 の Fabric Loader を入れる
2. Fabric API と `ak_garden-<版>+26.4.1.jar` を `mods` フォルダに入れる（古い `ak_garden-*.jar` は先に消す）
3. （任意）Mod Menu・YACL・AK Trade Expansion を `mods` フォルダに入れる

入れる前に、ワールドのバックアップを取ってください。
