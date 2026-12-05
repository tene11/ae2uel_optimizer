# Changelog

## [1.1.1] - 2026-12-05

### Fixed
- The game could log `ClassCircularityError: ae2opti/AE2OptiMixinPlugin` at startup (seen with MixinBooter 12.6), and then the `mixins.*` switches in the config were ignored for `mixins.ae2opti.json` and `mixins.ae2opti.terminal.json` (everything in them was applied, even when turned off) (#2). The late mixin loader now reads `mixins.platform` from the config file by itself instead of loading the mixin plugin class.

### 修正
- 起動時に `ClassCircularityError: ae2opti/AE2OptiMixinPlugin` が出て、`mixins.ae2opti.json` と `mixins.ae2opti.terminal.json` では cfg の `mixins.*` のオンオフが効かなくなっていた（オフにしても全部適用されていた。MixinBooter 12.6 で確認、#2）。late mixin ローダーが mixin プラグインのクラスを読み込まず、`mixins.platform` を cfg から自前で読むようにした。

## [1.1.0] - 2026-12-02

### Added
- Crafting CPUs: remember patterns whose ingredient check failed until items come back to the CPU (`crafting.cacheCraftCheckFailures`), and look up the per-pattern target queue without hashing the pattern (`crafting.identityMediumQueue`). Big jobs with many waiting patterns (for example plans from AE2-VM) get lighter.
- Crafting CPUs: spread patterns evenly over their targets (`crafting.fairMediumOrder`). All CPUs on a network share one target queue per pattern, and each refill starts one target later.
- Crafting status screen: count the scheduled amounts once per update instead of scanning every task for each item (`crafting.cpuGuiFastPending`).
- ME interfaces: before pushing a pattern, look for the very same pattern object first instead of comparing the pattern NBT with every pattern in the interface (`crafting.fastPatternLookup`).
- Item/fluid transfers with power (interfaces stocking up, buses, terminals): move once and pay for what actually moved, instead of simulating first and then doing the same move again (`storage.directPoweredTransfer`). Off by default (`mixins.platform`): it has no effect when NAE2 or AE2Enhanced is installed.
- Storage buses on Storage Drawers: reuse the AE item for each drawer's item instead of building it again on every update (`storage.cacheDrawerStacks`).
- P2P FE tunnels: keep each input's list of outputs across ticks and rebuild it only when tunnels are re-linked or the network state changes (`p2p.keepOutputsTicks`, default 20).
- ME terminals (client, for FPS): re-sort at most every 250 ms while only the contents change (`terminal.resortIntervalMillis`, also the fluid terminal), build the search text/pattern/settings once per re-sort (`terminal.fastSearch`), stop re-sending the same search text to JEI (`terminal.skipSameJeiText`), share each item type's display name between screens (`terminal.shareItemNames`), and stop copying the drawn ItemStack of every slot on every frame (`terminal.cacheSlotStacks`).
- ME terminals (client, for FPS): do not re-sort at all when only the amounts of items already shown changed (`terminal.skipCountOnlyResort`). Sorting by amount/InvTweaks and the craftable-only view still re-sort as before.

### Changed
- Crafting CPU throttle is gentler by default, so ordinary CPUs craft as fast as vanilla AE2UEL: `crafting.minCoProcessors` 8 → 64, `crafting.minCoProcessorsWhenGridBusy` 0 → 64, `crafting.targetMillisPerCpu` 5 → 10, `crafting.sharedMillisPerGrid` 10 → 20. CPUs with 64 co-processors or fewer are no longer slowed down; only bigger ones are limited when the server is busy. Existing config files keep their old values (change them or delete the lines to get the new defaults).

### Fixed
- Crafting CPUs kept the target queues of finished jobs forever.
- The first interfaces/machines in a pattern's target list got most of the work, especially with several CPUs crafting the same pattern.
- Crafting CPU throttle: big CPUs settled at about 1.4× the target time, because the limit was raised during the ticks where AE2 sends nothing (after using up its 4-tick allowance).
- `crafting.cacheCraftCheckFailures` was reset every time a CPU put back ingredients that a target did not accept, so it barely worked with blocking-mode interfaces or busy machines.

### 追加
- クラフト CPU：材料チェックに失敗したパターンを、CPU にアイテムが戻ってくるまで覚えておく（`crafting.cacheCraftCheckFailures`）、パターンごとの送り先の列をハッシュ計算なしで引く（`crafting.identityMediumQueue`）。待ちのパターンが多い大きなジョブ（AE2-VM の計算結果など）が軽くなります。
- クラフト CPU：パターンを送り先に均等に配る（`crafting.fairMediumOrder`）。網の CPU で送り先の列を1つにし、列を作り直すたびに先頭をずらします。
- クラフト状況の画面：「予定」の数を、アイテムごとに全タスクを調べ直さず、送るたびに1回だけ数える（`crafting.cpuGuiFastPending`）。
- ME インターフェイス：パターンを送る前の確認で、中のパターンと NBT を1つずつ比べる代わりに、まず同じオブジェクトを探す（`crafting.fastPatternLookup`）。
- 電力を使うアイテム・液体の出し入れ（インターフェイスの在庫補充・バス・ターミナル）：先にお試ししてから同じ出し入れをもう一度やるのをやめ、1回で動かして動いた分だけ電力を払う（`storage.directPoweredTransfer`）。NAE2 や AE2Enhanced と一緒のときは効かないので、既定でオフ（`mixins.platform`）。
- Storage Drawers に付けたストレージバス：ドロワーのアイテムごとに作った AE のアイテムを使い回し、更新のたびに作り直さない（`storage.cacheDrawerStacks`）。
- P2P FE トンネル：入口の出口一覧を tick をまたいで使い回し、トンネルのつなぎ替えや網の状態が変わったときだけ作り直す（`p2p.keepOutputsTicks`、既定 20）。
- ME ターミナル（クライアント、FPS 向け）：中身が変わっただけのときの並べ直しを 250ms に1回までにする（`terminal.resortIntervalMillis`、液体ターミナルも）、検索文字・正規表現・設定値を並べ直し1回につき1回だけ作る（`terminal.fastSearch`）、同じ検索文字を JEI に送り直さない（`terminal.skipSameJeiText`）、アイテムの表示名を画面どうしで共有する（`terminal.shareItemNames`）、スロットの描画で毎フレーム ItemStack をコピーしない（`terminal.cacheSlotStacks`）。
- ME ターミナル（クライアント、FPS 向け）：表示中のアイテムの数だけが変わったときは並べ直さない（`terminal.skipCountOnlyResort`）。数の順・InvTweaks 順と「クラフト可能だけ表示」は今までどおり並べ直します。

### 変更
- クラフト CPU の間引きの既定値を緩めて、普通の CPU は元の AE2UEL と同じ速さで動くようにした：`crafting.minCoProcessors` 8 → 64、`crafting.minCoProcessorsWhenGridBusy` 0 → 64、`crafting.targetMillisPerCpu` 5 → 10、`crafting.sharedMillisPerGrid` 10 → 20。コプロセッサーが 64 個以下の CPU は遅くならず、それより多い CPU だけがサーバーが混んでいるときに抑えられる。すでにある設定ファイルは古い値のまま（新しい既定値にするには書き換えるか、その行を消す）。

### 修正
- クラフト CPU が、終わったジョブの送り先の列をずっと持ち続けていた。
- パターンの送り先の一覧で、最初のほうのインターフェース・機械にばかり仕事が集まる（同じパターンを複数の CPU で流すと特に）。
- クラフト CPU の間引き：AE2 が何も送らない tick（4tick 分の回数を使い切ったあと）でも上限を上げていたため、大きい CPU が目標時間の約1.4倍で落ち着いていた。
- `crafting.cacheCraftCheckFailures`：送り先が受け取らなかった材料を CPU に戻すたびに覚えた結果が捨てられ、ブロッキングモードのインターフェースや詰まった機械が多いとほとんど効いていなかった。

## [1.0.0] - 2026-11-27

First release. / 最初のリリース。

### Added
- Energy grid: try the network's own storage first, reuse the list of networks linked through quartz fibers, and skip the empty `removeIf` scan. Networks with many subnets no longer get heavy.
- Crafting CPUs: share the per-network time budget evenly, remember busy interfaces/Packagers within a tick, skip the ingredient check when every target is busy, and slow down CPU status screen updates only under heavy load.
- FE P2P: cache output targets, skip full outputs, inject into ME Controllers/Energy Acceptors once per tick, collect the tunnel tax once per tick, and move FE as `long` (with Draconic Evolution, PackagedDraconic and Flux Networks support).
- Config: every feature can be turned off, and every mixin can be disabled (`mixins` category).
- Commands: `/ae2opti ghostcheck`, `/ae2opti energylinks`, `/ae2opti fibercheck`.

### Fixed
- Ghost nodes: tiles from a chunk or dimension unloaded before AE2 finished setting them up stayed on the network. This could connect a subnet to the main network and leak items into its storage bus.
- One crafting CPU always ending up last and slow.
- FE P2P: loop-back connections breaking the distribution, and `getEnergyStored` overflowing to a negative number.
- Betterer P2P: new links taking over an unrelated P2P with the same frequency, crashes with unknown P2P types, and network rebuilds on every relink.

### 追加
- 電力まわり：まず自分の網の電力で試す、石英ファイバーでつながった網の一覧を使い回す、無駄な `removeIf` の走査を省く。サブネットが大量にあっても重くならないようにしました。
- クラフト CPU：網ごとの時間の予算を均等に分ける、埋まっているインターフェース・Packager を tick の間覚える、送り先が全部埋まっているときは材料チェックを省く、重いときだけ CPU の状況画面の更新間隔をあける。
- FE P2P：出口の先を覚える、満タンの出口を飛ばす、コントローラー・Energy Acceptor へは tick に1回まとめて入れる、トンネル税を tick ごとにまとめて取る、`long` での受け渡し（Draconic Evolution・PackagedDraconic・Flux Networks に対応）。
- 設定：機能を1つずつオフにでき、mixin ごと読み込まないようにもできる（`mixins` カテゴリ）。
- コマンド：`/ae2opti ghostcheck`・`/ae2opti energylinks`・`/ae2opti fibercheck`。

### 修正
- 幽霊ノード：AE2 が準備を終える前にアンロードされたチャンクやディメンションのタイルが網に残り続け、サブネットがメインネットとつながってストレージバスにアイテムが混ざる原因になっていた。
- 特定のクラフト CPU だけずっと後回しで遅くなる。
- FE P2P：ループ配線で配分が壊れる、`getEnergyStored` があふれてマイナスになる。
- Betterer P2P：同じ周波数の無関係な P2P を乗っ取る、知らない種類の P2P で落ちる、つなぎ直すたびに網が作り直される。
