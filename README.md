# AE2UEL Optimizer

Performance and bug fixes for **AE2 Unofficial Extended Life** (Minecraft 1.12.2).

[English](#english) | [日本語](#日本語)

---

## English

### What it does

AE2UEL Optimizer optimizes and fixes how AE2UEL runs. Each feature can be turned off one by one in `config/ae2uel_optimizer.cfg`.
Debug tools are off by default.

**Energy grid (quartz fibers / subnets)**
- Reuse the list of networks linked through quartz fibers (`linkedGridCache`)
- Shortcut power inject/extract and skip a useless scan (`fastPath`, `skipEmptyRemoval`)

**Crafting CPUs**
- Share each network's time budget evenly between CPUs (`throttleCpu`, `sharedGridBudget`)
- Remember busy targets, and skip the ingredient check when all targets are busy (`cacheBusyMediums`, `skipCraftCheckWhenAllBusy`)
- Remember patterns whose ingredient check failed (`cacheCraftCheckFailures`)
- Spread patterns evenly over their target machines (`fairMediumOrder`)
- Lighter pattern check in interfaces (`fastPatternLookup`)
- Update the CPU status screen less often only under heavy load (`cpuGuiAdaptiveUpdate`)
- Count the scheduled amounts on the CPU status screen only once (`cpuGuiFastPending`)

**FE P2P tunnels**
- Cache the block behind each output (`cacheAttachedStorage`)
- Skip outputs that are already full (`skipFullOutputs`)
- Keep the output list until tunnels are re-linked (`keepOutputsTicks`)
- Collect power for the ME Controller / Energy Acceptor and inject it once per tick (`acceptorBuffer`)
- Collect the tunnel tax once per tick; multiplier and per-tick cap can be set (`batchTunnelTax`, `tunnelTaxMultiplier`, `tunnelTaxCapPerTick`)
- Move FE as `long`, so more than ~2.1 billion FE can pass at once; `long` all the way with Draconic Evolution, PackagedDraconic and Flux Networks (`newDistribution`, `longReceivers`)

**Item transfer and storage buses**
- Do powered transfers in one move (`directPoweredTransfer`, off by default via `mixins.platform`; no effect with NAE2/AE2Enhanced)
- Lighter storage buses on Storage Drawers (`cacheDrawerStacks`)

**GregTech CEu ME hatches and buses** (only with GregTech CEu)
- ME Stocking Bus: do not report slots as changed when the amount is the same, so waiting multiblocks stop searching recipes again (`gregtech.skipUnchangedStock`)

**ME terminals** (client, for FPS)
- Re-sort at most every 250 ms (`resortIntervalMillis`)
- Do not re-sort when only amounts change (`skipCountOnlyResort`)
- Prepare the search only once per re-sort (`fastSearch`)
- Do not re-send the same search text to JEI (`skipSameJeiText`)
- Share item display names between screens (`shareItemNames`)
- Skip copying the drawn item of every slot (`cacheSlotStacks`)

**Bug fixes**
- "Ghost nodes": tiles from a chunk or dimension that was unloaded before AE2 finished setting them up stayed on the network forever. This could make a subnet connect to the main network, and items could leak into a subnet's storage bus.
- FE P2P: a loop-back connection could break the distribution, and `getEnergyStored` could overflow to a negative number.
- Betterer P2P: a new link could take over an unrelated P2P with the same frequency, unknown P2P types could crash, and every relink rebuilt the network.
- Crafting CPUs: finished jobs' target queues were kept forever, and the first targets got most of the work.

**Commands** (OP only, read-only)
- `/ae2opti ghostcheck` — lists ghost nodes on all networks.
- `/ae2opti energylinks` — shows networks linked through quartz fibers and timing.
- `/ae2opti fibercheck` — checks for subnets merged into another network (with `debug.fiberCrosstalk`).

### Results

For the test conditions and how it was measured, see [TESTING.md](TESTING.md).

**Heavy autocrafting** (Forge = Java 8, Cleanroom = Java 25)

| | Forge, without | Forge, with | Cleanroom, without | Cleanroom, with |
|---|---|---|---|---|
| TPS (measured) | 6.96 | **20.0** | 11.3 | **20.0** |
| Real time per tick | 143.4 ms | **35.5 ms** | 85.2 ms | **30.1 ms** |
| AE2 total (`appeng.me`) | 104.2 ms/tick | **6.2 ms/tick** | 58.6 ms/tick | **5.9 ms/tick** |
| Crafting CPU (`executeCrafting`) | 90.0 ms/tick | **3.3 ms/tick** | 47.3 ms/tick | **3.3 ms/tick** |
| FE P2P + energy input | 9.8 ms/tick | **0.7 ms/tick** | 8.0 ms/tick | **0.6 ms/tick** |

### Requirements and compatibility

- **Required**: AE2 Unofficial Extended Life (tested with v0.56.6 / v0.56.7), MixinBooter
- Install on **both client and server**.
- **Works with AE2UEL add-ons in general.** The table below lists the ones with special handling or notes.
- Does not use `@Redirect` or `@Overwrite`, so it usually stacks with other mods that change the same code.
- Every mixin can be disabled in the `mixins` section of the config (needs a restart), in case one fails to apply with another mod.
- If you run into a crash or an error, feel free to report it in an issue or a comment.
- Updating from 1.0.x: existing config files keep the old crafting CPU throttle values. Delete the `crafting` section (or the whole file) to get the new defaults.

| Mod | Status |
|---|---|
| Betterer P2P | Fixes are applied when installed |
| Draconic Evolution, PackagedDraconic, Flux Networks | `long` FE transfer supported |
| AE2Enhanced | `crafting.skipCraftCheckWhenAllBusy` and `crafting.cacheCraftCheckFailures` turn themselves off, and `storage.directPoweredTransfer` is not loaded |
| NAE2 | `storage.directPoweredTransfer` has no effect, so keep `mixins.platform` off (the default). If turned on, a harmless warning about `PlatformMixin` appears in the log |
| CrazyAE | CPU-related errors may occur |

**If crafting stops or the game crashes** (especially with AE2Enhanced or CrazyAE): set `craftingCpuCluster` and `craftingGridCache` to `false` in the `mixins` section of the config and restart. This turns off all crafting CPU changes. Please report it in an issue as well.

[AE2-VM:Legacy](https://www.curseforge.com/minecraft/mc-mods/ae2-vm-legacy), which optimizes crafting calculations, is recommended alongside this mod.

### Thanks

- **[AE2 Crafting Optimizer (ACO)](https://github.com/syarukasu/ae2-crafting-optimizer)** by syarukasu — the design of this mod owes a lot to ACO. Many thanks to syarukasu, and to the developers of the original mods.
- **[Applied-Energistics-2-NH](https://github.com/GTNewHorizons/Applied-Energistics-2-NH)** (the GT New Horizons team and contributors) — some optimizations are based on their changes (#1391, #1665).
- The AE2 Unofficial Extended Life team, and the authors of the add-ons this mod works with.

### Development

This mod was developed with a lot of help from Anthropic's AI assistant **Claude**.

### License

LGPL-3.0. See [LICENSE](LICENSE).

> English is not my first language, so I wrote the English text with help from AI.

---

## 日本語

### 機能

AE2UEL Optimizer は、AE2UELの動作を最適化、修正するmodです。
`config/ae2uel_optimizer.cfg` から1つずつオフにできます。
デバッグ用の機能はデフォルトでオフです。

**電力まわり（石英ファイバー・サブネット）**
- 石英ファイバーでつながった網の一覧を使い回す（`linkedGridCache`）
- 電力の出し入れの近道と、無駄な走査を省く（`fastPath`・`skipEmptyRemoval`）

**クラフト CPU**
- 網ごとの時間の予算を CPU で均等に分ける（`throttleCpu`・`sharedGridBudget`）
- 埋まっている送り先を覚え、全部埋まっていれば材料チェックを省く（`cacheBusyMediums`・`skipCraftCheckWhenAllBusy`）
- 材料チェックに失敗したパターンを覚えておく（`cacheCraftCheckFailures`）
- パターンを送り先の機械に均等に配る（`fairMediumOrder`）
- インターフェースのパターン確認を軽くする（`fastPatternLookup`）
- 重いときだけ CPU 画面の更新間隔をあける（`cpuGuiAdaptiveUpdate`）
- CPU 画面の「予定」の数を1回だけ数える（`cpuGuiFastPending`）

**FE P2P**
- 出口の先のブロックを覚えておく（`cacheAttachedStorage`）
- 満タンの出口を飛ばす（`skipFullOutputs`）
- 出口の一覧をつなぎ替えるまで使い回す（`keepOutputsTicks`）
- コントローラー・Energy Acceptor への電力を tick に1回まとめて入れる（`acceptorBuffer`）
- トンネル税を tick ごとにまとめて取る。倍率と上限も設定できる（`batchTunnelTax`・`tunnelTaxMultiplier`・`tunnelTaxCapPerTick`）
- P2P の中を `long` で扱い、1回で約21億 FE を超えて運べる。DE・PackagedDraconic・Flux Networks とは `long` のまま受け渡す（`newDistribution`・`longReceivers`）

**アイテムの出し入れ・ストレージバス**
- 電力つきの出し入れを1回で済ませる（`directPoweredTransfer`。`mixins.platform` で既定オフ。NAE2・AE2Enhanced があると効かない）
- ドロワーに付けたストレージバスを軽くする（`cacheDrawerStacks`）

**GregTech CEu の ME ハッチ・バス**（GregTech CEu があるときだけ）
- ME Stocking Bus：数が変わっていないスロットを「変わった」と知らせず、材料待ちのマルチブロックがレシピ探索をやり直さないようにする（`gregtech.skipUnchangedStock`）

**ME ターミナル**（クライアント、FPS 向け）
- 並べ直しを 250ms に1回までにする（`resortIntervalMillis`）
- 数だけ変わったときは並べ直さない（`skipCountOnlyResort`）
- 検索の準備を並べ直しごとに1回だけにする（`fastSearch`）
- JEI に同じ検索文字を送り直さない（`skipSameJeiText`）
- 表示名を画面どうしで共有する（`shareItemNames`）
- スロットの描画でアイテムをコピーしない（`cacheSlotStacks`）

**不具合修正**
- 「幽霊ノード」：AE2 が準備を終える前にアンロードされたチャンクやディメンションのタイルが、網に残り続けていました。サブネットがメインネットとつながり、ストレージバスにアイテムが混ざる原因になっていたと考えられます。
- FE P2P：ループ配線で配分が壊れる、`getEnergyStored` があふれてマイナスになる。
- Betterer P2P：同じ周波数の無関係な P2P を乗っ取る、知らない種類の P2P で落ちる、つなぎ直すたびに網が作り直される。
- クラフト CPU：終わったジョブの送り先の列を持ち続ける、最初のほうの送り先にばかり仕事が集まる。

**コマンド**（OP 権限、読むだけ）
- `/ae2opti ghostcheck` — 全部の網から幽霊ノードを探して一覧にします。
- `/ae2opti energylinks` — 石英ファイバーでつながった網と、処理時間を表示します。
- `/ae2opti fibercheck` — サブネットが別の網と混ざっていないか調べます（`debug.fiberCrosstalk` と一緒に使います）。

### 効果

計測の条件と方法は [TESTING.md](TESTING.md) を見てください。

**大量クラフト中**（Forge = Java 8、Cleanroom = Java 25）

| | Forge・なし | Forge・あり | Cleanroom・なし | Cleanroom・あり |
|---|---|---|---|---|
| 実測 TPS | 6.96 | **20.0** | 11.3 | **20.0** |
| 1tick の実処理時間 | 143.4 ms | **35.5 ms** | 85.2 ms | **30.1 ms** |
| AE2 全体（`appeng.me`） | 104.2 ms/tick | **6.2 ms/tick** | 58.6 ms/tick | **5.9 ms/tick** |
| クラフト CPU（`executeCrafting`） | 90.0 ms/tick | **3.3 ms/tick** | 47.3 ms/tick | **3.3 ms/tick** |
| FE P2P・電力の受け入れ | 9.8 ms/tick | **0.7 ms/tick** | 8.0 ms/tick | **0.6 ms/tick** |

### 必要なもの・互換性

- **必須**：AE2 Unofficial Extended Life（v0.56.6 / v0.56.7 で確認）、MixinBooter
- **クライアントとサーバーの両方**に入れてください。
- **AE2UEL のアドオンとは、基本的に一緒に使えます。** 下の表は、個別に対応しているものや注意があるものです。
- `@Redirect` と `@Overwrite` は使っていないので、同じ場所を書き換える他の Mod ともたいてい重ねがけできます。
- 他の Mod とぶつかって mixin の適用に失敗したときのために、設定の `mixins` カテゴリで mixin ごと読み込まないようにできます（再起動が必要）。
- クラッシュやエラーが発生した場合は気軽にissueやコメントで報告してください。
- 1.0.x から更新した場合：すでにある設定ファイルは、クラフト CPU の間引きの古い値のままです。新しい既定値にするには、`crafting` の項目（またはファイルごと）を消してください。

| Mod | 状態 |
|---|---|
| Betterer P2P | 導入時修正を当てる |
| Draconic Evolution・PackagedDraconic・Flux Networks | `long` での受け渡しに対応 |
| AE2Enhanced | `crafting.skipCraftCheckWhenAllBusy`・`crafting.cacheCraftCheckFailures` は自動でオフ、`storage.directPoweredTransfer` は読み込まれない |
| NAE2 | `storage.directPoweredTransfer` は効かないので、`mixins.platform` はオフ（既定）のままにする。オンにするとログに `PlatformMixin` の警告が出るが問題なし |
| CrazyAE | CPU絡みのエラーが出る場合あり |

**クラフトが止まる・落ちる場合**（特に AE2Enhanced や CrazyAE と一緒のとき）：設定の `mixins` カテゴリで `craftingCpuCluster` と `craftingGridCache` を `false` にして再起動してください。クラフト CPU まわりの変更がすべて外れます。あわせて Issue で教えてもらえると助かります。

クラフトの際の計算を最適化するmod [AE2-VM:Legacy](https://www.curseforge.com/minecraft/mc-mods/ae2-vm-legacy) との併用を推奨します。

### 謝辞

- **[AE2 Crafting Optimizer（ACO）](https://github.com/syarukasu/ae2-crafting-optimizer)**（syarukasu氏作）— この Mod の設計の考え方は ACO を大いに参考にしています。ACOの開発者のsyarukasu氏、また元になったmodの開発者のみなさんに感謝を述べます。
- **[Applied-Energistics-2-NH](https://github.com/GTNewHorizons/Applied-Energistics-2-NH)** （GTNew Horizons の開発チームと貢献者のみなさん）— 一部の最適化は、こちらの変更（#1391・#1665）を参考にしています。
- AE2 Unofficial Extended Life の開発チームと、この Mod と一緒に動くアドオンの作者のみなさん。

### 開発について

この Mod の開発には、Anthropic の AI アシスタント **Claude** の力を大きく借りました。

### ライセンス

LGPL-3.0。[LICENSE](LICENSE) を見てください。
