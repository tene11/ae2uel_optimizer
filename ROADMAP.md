# AE2UEL Optimizer（ae2opti）ロードマップ

次に何をやるかをまとめたものです（2026-12-05 書き直し）。

- 1.1.0 までに入れたものは [CHANGELOG.md](CHANGELOG.md)、効果の計測は [TESTING.md](TESTING.md) を見てください。
- 1.1.0 までの実装メモ・ソースの調査結果・計測ログは [docs/roadmap-archive.md](docs/roadmap-archive.md) に移しました。同じ場所を触るときはそちらも読んでください。
- 割合の数字は特記がなければ、計測 その8（2026-12-01 夜、Nomi-CEu、1.1.0 前）のサーバー tick に対する割合です。

## 要約

| 順 | テーマ | 負荷・理由 | 状態 |
|---|---|---|---|
| 1 | 失敗したクラフト要求の間引き | AE2FC・Lazy AE2 の Level Maintainer がストレージ更新のたびにジョブを作り直す | 未着手 |
| 2 | `passesBlackOrWhitelist` の結果を覚える | 約1.1%。Stocking Bus の取り出しでも通る | 未着手 |
| 3 | GT の ME Stocking Bus | 取り出し約3.4%、Nomi Labs の搬入チェック約1.8% | G-1 はブランチに実装あり（手元で続き） |
| 4 | 電力まわりの残り | Energy Acceptor への直接の FE 約0.8%、P2P の隣のタイル探し約0.4% | 未着手 |
| 5 | クラフト計算の安全対策 | 同じ計算の重複、数のあふれ（ACO 由来） | 未着手 |
| 6 | 小さいもの | どれも 0.3% 以下 | 後回し |
| 7 | AE2 以外 | PackagedDraconic の Fusion Crafter 約2.8% | 未着手 |

## 1. 失敗したクラフト要求の間引き

- 原因: AE2UEL の `MultiCraftingTracker.handleCrafting` は、`submitJob` に失敗すると毎回ジョブを計算し直す。`CraftingJob` を作るたびに `MECraftingInventory` が網の在庫を丸ごとコピーする。
- 効く場所:
  - AE2FC の Fluid Level Maintainer：`onStorageUpdate` のたびに `doWork` を呼ぶ。初回の計測（2026-11-25）で 4.1%（うちジョブ生成 3.3%）。11-26 の再計測では 0.20% で、クラフトの状況で大きく変わる。
  - Lazy AE2 の Level Maintainer：その5 で 0.37%（`submitJob`・`MECraftingInventory`）。
- 案: 失敗した要求を一定時間（または網の在庫が変わるまで）出し直さない。ACO の `MultiCraftingTrackerCraftRequestThrottleMixin` と同じ考え方。`MultiCraftingTracker` 側に入れれば、AE2FC 専用の mixin は要らない。
- 気をつけること: 補充の反応速度が元から大きく変わらないこと。

## 2. `passesBlackOrWhitelist` の結果を覚える

- `MEInventoryHandler.passesBlackOrWhitelist` → `PrecisePriorityList.isEmpty` が約1.1%。`ItemList.isEmpty()` が毎回イテレーターを作っている。
- 案: リストの version（変更回数）が同じ間は結果を使い回す。
- ストレージバスごとに通るので、GT の Stocking Bus の取り出し（3.）も軽くなる。

## 3. GregTech CEu の ME Stocking Bus

対象は GTCEu 2.8.10（Nomi-CEu 1.7.7 同梱、`updateIntervals` は既定の 40）。

- [x] **G-1：中身が同じなら通知しない**（`gregtech.skipUnchangedStock`）
  - `ExportOnlyAEItemSlot.setStack` は中身が同じでも毎回通知し、材料待ちのマルチブロックがそのたびにレシピ探索をやり直す。
  - 実装はブランチ `claude/project-thread-qw34h7`（PR #1 はクローズ、手元でまとめて進める）。
  - `// 要ローカル検証`: 起動ログに適用エラーが出ないこと、Stocking Bus の数が 2 秒以内に追従すること、材料が届いたらマルチブロックが動き出すこと。
- [ ] 一覧に無い物だけ網をたどらない（SIMULATE の前に `findPrecise` で無ければ null）。ずれても表示が遅れるだけなので安全側。
- 見送り: 在庫の数を網の一覧（`getStorageList`）から読む案。取り出せない物（取り出し禁止のストレージバスなど）でもレシピが動き、増殖の恐れがある。Nomi Labs の増殖対策の前提も崩れる。
- 見送り: エクスポートバスのキャッシュ。アイテム用は AE2UEL が元から網の一覧で有無を見ていて伸びしろが小さい。

## 4. 電力まわりの残り

- [ ] Ender IO の導管などから Energy Acceptor に直接入る FE（`ForgeEnergyAdapter.receiveEnergy`）約0.8%。P2P 用のバッファ（`AcceptorBuffers`）を P2P 以外にも広げる。
- [ ] P2P FE の出口の隣のタイル探し（`ae2opti$cachedTile`）約0.4%。キャッシュが同じ tick の中だけなので毎回外れている。tick をまたいで覚え、`onNeighborChanged` とタイルの無効化で捨てる。
  - 気をつけること: 隣のチャンクの読み込み直しや、GT のカバーのように TileEntity を置き換えずに capability が変わる場合。

## 5. クラフト計算の安全対策（ACO 由来）

軽くするためというより、壊れないようにするための項目。

- [ ] 同じ計算の重複を防ぐ：`CraftingGridCache.beginCraftingJob` は同じ要求でも毎回新しいジョブを作る。同じ要求が計算中なら新しく作らない。
- [ ] 数のあふれ対策：`CraftingTreeProcess` は素の `long` の掛け算。巨大な要求でマイナスになる。`Math.multiplyExact` などで止める。

## 6. 小さいもの（後回し）

- [ ] CPU の順番による偏り：`CraftingGridCache.onUpdateTick` は毎 tick 同じ順で CPU を回すので、空いた送り先は最初の CPU が取る（opti なしでも起きる）。回し始める位置を毎 tick ずらす。
- [ ] `executeCrafting` の中の `CraftingGridCache.getMediums` 0.21%（その7）。`ae2opti$getMediumsCached` をこちらにも使う。
- [ ] `executeCrafting` の中の `AEItemStack.fromItemStack` 0.26%（その7）。呼び出し元を要確認。
- [ ] P2P FE の `stillLinked` 0.15%。入口ごとに 1 tick 1 回だけ確かめる。
- [ ] ターミナルの数の描画 `StackSizeRenderer`（クライアント 1.9%）。まとめて描けば少し減る。
- [ ] InvTweaks（BogoSorter）順でも T-4（数だけの変化では並べ直さない）を効かせる。BogoSorter が数を使っていない場合だけ。普段使っていないので後回し。

## 7. AE2 以外

- [ ] PackagedDraconic の `TileFusionCrafter` 約2.8%（作業中に毎 tick `PacketSyncCrafter.sync` 1.4%、`getInjectors` の stream 1.4%）。既存の PackagedDraconic 用の mixin 設定に入れられる。

## 見送り・済み

| 項目 | 理由 |
|---|---|
| パターン更新を 1tick にまとめる（ACO） | AE2UEL で対応済み（`updatePatterns` フラグ → `onUpdateTick` で1回） |
| GT へのレシピ受け渡し（ACO） | GTCEu 側の `previousRecipe` 再利用と `invalidInputsForRecipes` でほぼカバーされている |
| 分子組み立て機 | 1.1.0 の計測で上位に出ていない。Java 8 で重いという報告には Cleanroom を勧める |
| 1-F：中央ケーブル付け直し時の一瞬の合体 | 前提が誤り（接続可能面の初期値は0面）。実機でも起きていないので閉じる |
| 1-C・1-D：`refreshPower` の回数、サブネットの待機電力 | 1-A・1-B で電力まわりが 14% → 1.5% に下がったので不要 |
| Lazy AE2 の Level Maintainer の GUI（本家 #53） | Lazy AE2 Patch で対応。足りない分が見つかったら opti で直す |
| `Platform.isModLoaded` 0.08% | 小さい。v0.56.6 以降は本家がキャッシュしている |
| Ender IO / GregTech 本体の負荷 | opti の範囲外 |

## 計測の推移

| 場所 | 初回（11-25、opti なし） | 再計測（11-26） | 1.1.0（12-01〜02、大量クラフト中） |
|---|---|---|---|
| `EnergyGridCache.injectPower` | 14.0% | 1.46% | 0.23 ms/t |
| `EnergyGridCache.extractAEPower` | 2.8% | 0.28% | 0.23 ms/t |
| `CraftingCPUCluster.executeCrafting` | 10.5% | 2.28% | 3.3 ms/t |
| P2P FE | 18.5% | 0.84% ＋ 0.50% | 0.47 ms/t |
| AE2FC `TileFluidLevelMaintainer` | 4.1% | 0.20% | — |

- 初回と再計測はスレッド全体に対する割合、1.1.0 は 1tick あたりの ms（Forge・あり）。そのまま比べられない。1.1.0 の詳細（opti なしとの比較）は [TESTING.md](TESTING.md)。

---

## 共通ルール：他 Mod の mixin とぶつからないようにする

**書き方**
- `@Redirect` と `@Overwrite` は使わない。代わりに重ねがけできる `@WrapOperation`、`@ModifyExpressionValue`、`@Inject` を使う。
- 他の Mod があるときだけ要る mixin は、後読み（MixinBooter の `ILateMixinLoader`）の別の mixin 設定にして、その Mod がなければ読み込まない。
- 後読みのローダー（`shouldMixinConfigQueue`）の中で `AE2OptiMixinPlugin` や Forge の `Configuration` を読み込まない。`ClassCircularityError` になり、`mixins.*` のオンオフが効かなくなる（#2）。cfg は JDK のクラスだけで読む。
- opti は LGPL で公開するので、GPL の Mod（AE2Enhanced、Better P2P など）は設計の参考だけにする。

**チェック**
- [ ] 実装前に、対象クラスを触っている Mod のソース（または jar の mixin 設定）を確認する。
- [ ] Modパック一式で起動し、mixin の競合や適用失敗（`InvalidInjectionException` など）がログに出ないか確認する。
- [ ] 競合しそうな Mod を入れた状態と外した状態の両方で動かす。

**今わかっている重なり**

| 対象 | 触っている Mod | 内容 |
|---|---|---|
| `CraftingCPUCluster.executeCrafting` | CrazyAE | `@Redirect` ×3（`isValidItemForSlot`、`InventoryCrafting` の生成、`Platform.getContainerItem`） |
| `CraftingCPUCluster.executeCrafting` | NAE2 | `pushPattern` を包んでいる |
| `CraftingCPUCluster.addTile` | CrazyAE | `@Overwrite` |
| `CraftingCPUCluster.accelerator` | CrazyAE | 最大 `Integer.MAX_VALUE` まで増やす |
| `CraftingGridCache.onUpdateTick` | CrazyAE | TAIL に `@Inject` |
| `DualityInterface.pushPattern` | NAE2 | `getTileEntity`・`pushItemsOut` を包んでいる（opti の `contains` とは別の場所） |
| `DualityInterface.pushPattern` | AE2Enhanced | 複数触っている。`contains` かどうかは未確認 |
| `Platform.poweredExtraction` / `poweredInsert` | NAE2・AE2Enhanced | opti の S-1 と重なるので S-1 は既定オフ（`mixins.platform`） |
| `ItemRepo.postUpdate` | AE2Enhanced | `updateView` の前を止めている（opti の T-1・T-4 とは別の場所） |
| `ItemRepo` の `Pattern.compile` | AE2Enhanced | `@Redirect`。AE2Enhanced があるときは opti の `mixins.ae2opti.terminal.json` を読まない |
| `GridConnection.canSupportMoreChannels` | CrazyAE | `@Inject`（opti が触るのは `create`） |
| `MultiblockRecipeLogic` / Stocking Bus | Nomi Labs | `prepareRecipe` の前に毎回 Stocking を同期（増殖対策） |

**まだ確認していないもの**
- AE2-VM（`shinyashen/AE2-VM-1.12`）。併用推奨・ぶつからないようにする方針。
- AE2 Stuff Unofficial、PackagedAuto、AE2FC、ae2wtlib などの mixin。

## 設定ファイル（config/ae2uel_optimizer.cfg）の決まり

- 軽量化・不具合修正は既定でオン、デバッグ用（`debug`）だけオフ。結果が元と少しでも変わるもの、他の Mod と重なって効かないものは、設定のコメントにそう書く（例：`storage.directPoweredTransfer` は既定オフ）。
- 新しい mixin クラスを足したら、`AE2OptiConfig.Mixins` に項目を足し、`AE2OptiMixinPlugin.KEYS` にも対応を書く。後読みの設定なら、ローダー側の読み方（上の #2 の注意）も合わせる。
- Forge の `@Config` は既存の cfg の値を残すので、既定値を変えたときは CHANGELOG に「古い cfg は書き換えるか行を消す」と書く。
