# Testing AE2UEL Optimizer

How AE2UEL Optimizer was tested and how its performance was measured.

[English](#english) | [日本語](#日本語)

---

## English

### Test environment (2026/12/02)

Tests are done on a late-game Nomi-CEu world.

Test world: [TestingWorld v1](https://github.com/tene11/ae2uel_optimizer/releases/tag/testing-world-v1)

**Versions**

| Item | Version / note |
|---|---|
| Loader | Tested on both (Minecraft 1.12.2):<br>Cleanroom 0.7.16-alpha<br>Forge 14.23.5.2864 |
| AE2UEL | v0.56.6 |
| MixinBooter | required |
| Play mode | Singleplayer (integrated server) |
| Profiler | spark (flare) |
| Modpack | Nomifactory CEu 1.7.7 |

**Changes from Nomi-CEu**

| Change | Mod (jar) |
|---|---|
| Added | `flare-0.8.0.jar` |
| Added | `FluxNetworks-1.12.2-4.1.1.34.jar` |
| Added | `lazy-ae2-1.12.2-1.1.26.jar` |
| Added | `lazy-ae2-patch-1.2.2.jar` |
| Added | `zbgt-0.16.2.jar` |
| Added | `ae2_vm_112-1.1.0.jar` |
| Added | AE2UEL Optimizer (only in the "with" runs) |
| Removed | `spark-forge1122.jar` (flare is used instead) |
| Version changed | `BetterQuestingUnofficial-4.3.2.jar` |
| Version changed | `groovyscript-1.5.0.jar` (Cleanroom only) |

To measure under the same conditions, use the same Nomi-CEu version and the same changes as above.

**Conditions**
- World: late-game Nomi-CEu world, singleplayer (integrated server).
- Profiler: flare, measured with `/flare profiler`.
- Only the server thread (`Server thread`) was measured. Sampling interval: 4 ms.
- AE2UEL Optimizer config: all defaults.
- Measuring time: about 10 minutes per run.
- Test location: around X30, Y92, Z20 in the Void (DIM119)

**Game settings** (`options.txt`, settings that can affect the measurement)

| Setting | Value |
|---|---|
| Render distance (`renderDistance`) | 8 chunks (in singleplayer this is also the server's view distance) |
| Max FPS (`maxFps`) / VSync | 60 / on |
| Graphics (`fancyGraphics`) | Fast |
| Smooth lighting (`ao`) | Off |
| Clouds / particles / entity shadows | Off / minimal / off |
| Mipmap levels | 0 |
| GUI scale | 3 |
| VBO / FBO | On / on |
| Pause on lost focus (`pauseOnLostFocus`) | On (window kept in front while measuring) |

**PC specs**

| Item | Value |
|---|---|
| PC | Laptop |
| CPU | Intel Core i7-11390H (4 cores / 8 threads) |
| RAM | 16 GB (DDR4) |
| GPU | Intel Iris Xe Graphics (integrated) |
| OS | Windows 11, 64-bit |
| Memory for Minecraft (`-Xmx`) | 6 GB |

**Steps**
1. Back up the world.
2. Load the backup with AE2UEL Optimizer installed.
3. For the heavy crafting test, craft 32 Heart Of A Universe.
4. Measure with flare and save the result.
5. Restore the same backup, remove AE2UEL Optimizer, and do the same thing.

The only change is whether AE2UEL Optimizer is installed. Mods, world, place and crafting jobs are all the same.

**What I compared** (inclusive time, in % or ms/tick)

| Where to look | Meaning |
|---|---|
| `appeng.me` / `TickHandler.onTick` | All of AE2's network work |
| `CraftingCPUCluster.executeCrafting` | Crafting CPUs |
| `CraftingGridCache.onUpdateTick` | Crafting per network (should stay under `crafting.sharedMillisPerGrid`) |
| `EnergyGridCache.injectPower` / `extractAEPower` | Energy grid, quartz fibers |
| `PartP2PFEPower` | FE P2P |
| `ContainerCraftingCPU` / `ContainerCraftingStatus` | CPU status screen (only while it is open) |

**Results**

Heavy crafting (32 Heart Of A Universe), AE2UEL Optimizer 1.1.0, measured on 2026/12/01–02. Values are ms per tick (inclusive time ÷ number of ticks).

| | Forge, without | Forge, with | Cleanroom, without | Cleanroom, with |
|---|---|---|---|---|
| TPS (measured) | 6.96 | **20.0** | 11.3 | **20.0** |
| Real time per tick | 143.4 ms | **35.5 ms** | 85.2 ms | **30.1 ms** |
| AE2 total (`appeng.me`) | 104.2 ms | **6.2 ms** | 58.6 ms | **5.9 ms** |
| `TickHandler.onTick` | 91.6 ms | **4.5 ms** | 48.6 ms | **4.4 ms** |
| `CraftingGridCache.onUpdateTick` | 90.1 ms | **3.4 ms** | 47.4 ms | **3.4 ms** |
| `CraftingCPUCluster.executeCrafting` | 90.0 ms | **3.3 ms** | 47.3 ms | **3.3 ms** |
| `EnergyGridCache.extractAEPower` | 25.1 ms | **0.23 ms** | 17.3 ms | **0.18 ms** |
| `EnergyGridCache.injectPower` | 6.3 ms | **0.23 ms** | 5.2 ms | **0.25 ms** |
| `PartP2PFEPower` | 9.4 ms | **0.47 ms** | 7.6 ms | **0.37 ms** |
| `ContainerCraftingCPU` / `ContainerCraftingStatus` | 0.32 ms | 0.47 ms | 0.73 ms | 0.43 ms |

- "Real time per tick" is the sampled time inside the server tick divided by the number of ticks. The MSPT shown by spark/flare was lower than this in the runs below 20 TPS, so TPS and this value are used instead.
- 10-second windows without tick statistics in the profile are left out.
- `ContainerCraftingCPU` / `ContainerCraftingStatus` only runs while the crafting status screen is open. The screen was open for a different length of time in each run (10-second windows with the screen open: 5 / 38 / 15 / 32 in the column order above). Use this row only as a reference.


---

## 日本語

### テスト環境 (2026/12/02)

テストにはNomi-CEu の最終盤のワールドで行っています。

検証ワールド: [TestingWorld v1](https://github.com/tene11/ae2uel_optimizer/releases/tag/testing-world-v1)


**バージョン**

| 項目 | バージョン・メモ |
|---|---|
| ローダー | 両方でテストしてます（Minecraft 1.12.2）：<br>Cleanroom 0.7.16-alpha<br>Forge 14.23.5.2864<br> |
| AE2UEL | v0.56.6|
| MixinBooter | 必須 |
| プレイ形式 | シングルプレイ（内蔵サーバー）|
| プロファイラ | spark（flare）|
| modpack | Nomifactory CEu ver.1.7.7 |

**Nomi-CEu からの変更**

| 変更 | Mod（jar） |
|---|---|
| 追加 | `flare-0.8.0.jar` |
| 追加 | `FluxNetworks-1.12.2-4.1.1.34.jar` |
| 追加 | `lazy-ae2-1.12.2-1.1.26.jar` |
| 追加 | `lazy-ae2-patch-1.2.2.jar` |
| 追加 | `zbgt-0.16.2.jar` |
| 追加 | `ae2_vm_112-1.1.0.jar` |
| 追加 | AE2UEL Optimizer（「あり」の計測のときだけ） |
| 削除 | `spark-forge1122.jar`（代わりに flare を使用） |
| バージョン変更 | `BetterQuestingUnofficial-4.3.2.jar` |
| バージョン変更 | `groovyscript-1.5.0.jar`（Cleanroom 環境のみ） |

同じ条件で測るときは、Nomi-CEu のバージョンと上の変更をそろえてください。



**条件**
- ワールド：Nomi-CEu の最終盤のワールド、シングルプレイ（内蔵サーバー）。
- プロファイラ：flare。`/flare profiler` で計測。
- サーバーのスレッド（`Server thread`）だけを計測。サンプリング間隔は 4ms。
- AE2UEL Optimizer のconfig　は全てデフォルト
- 計測時間：1回あたり約10分。
- 測定場所：Void (DIM119) X30, Y92, Z20 付近

**ゲームの設定**（`options.txt`、計測に影響しうる項目）

| 項目 | 値 |
|---|---|
| 描画距離（`renderDistance`） | 8 チャンク（シングルプレイではサーバーの視界距離も同じ） |
| 最大 FPS（`maxFps`）／VSync | 60／オン |
| グラフィック（`fancyGraphics`） | 軽量 |
| スムースライティング（`ao`） | オフ |
| 雲／パーティクル／エンティティの影 | オフ／最小／オフ |
| ミップマップレベル | 0 |
| GUI の大きさ | 3 |
| VBO／FBO | オン／オン |
| フォーカスが外れたら一時停止（`pauseOnLostFocus`） | オン（計測中はウィンドウを前面のまま） |

**PCスペック**

| 項目 | 内容 |
|---|---|
| PC | ノート PC |
| CPU | Intel Core i7-11390H（4コア / 8スレッド） |
| メモリ | 16 GB（DDR4） |
| GPU | Intel Iris Xe Graphics（内蔵） |
| OS | Windows 11（64 ビット） |
| 割り当てメモリ（`-Xmx`） | 6 GB |

**手順**
1. ワールドのバックアップを取る。
2. AE2UEL Optimizer を入れた状態で、そのバックアップを読み込む。
3. 大量クラフトの計測では、Heart Of A Universe を32個クラフトする。
4. flare で計測して、結果を保存する。
5. 同じバックアップを戻し、AE2UEL Optimizer を外して同じことをする。

変更点は AE2UEL Optimizer の有無だけです。Mod・ワールド・場所・流したジョブはすべて同様です。

**比べた場所**（inclusive の時間、% または ms/tick）

| 見る場所 | 意味 |
|---|---|
| `appeng.me` / `TickHandler.onTick` | AE2 の網の処理全部 |
| `CraftingCPUCluster.executeCrafting` | クラフト CPU |
| `CraftingGridCache.onUpdateTick` | 網ごとのクラフト（`crafting.sharedMillisPerGrid` 以下に収まるはず） |
| `EnergyGridCache.injectPower` / `extractAEPower` | 電力まわり・石英ファイバー |
| `PartP2PFEPower` | FE P2P |
| `ContainerCraftingCPU` / `ContainerCraftingStatus` | CPU の状況画面（開いている間だけ） |

**計測結果**

大量クラフト中（Heart Of A Universe を32個）、AE2UEL Optimizer 1.1.0、2026/12/01〜02 に計測。値は 1tick あたりの ms（inclusive の時間 ÷ tick 数）です。

| | Forge・なし | Forge・あり | Cleanroom・なし | Cleanroom・あり |
|---|---|---|---|---|
| 実測 TPS | 6.96 | **20.0** | 11.3 | **20.0** |
| 1tick の実処理時間 | 143.4 ms | **35.5 ms** | 85.2 ms | **30.1 ms** |
| AE2 全体（`appeng.me`） | 104.2 ms | **6.2 ms** | 58.6 ms | **5.9 ms** |
| `TickHandler.onTick` | 91.6 ms | **4.5 ms** | 48.6 ms | **4.4 ms** |
| `CraftingGridCache.onUpdateTick` | 90.1 ms | **3.4 ms** | 47.4 ms | **3.4 ms** |
| `CraftingCPUCluster.executeCrafting` | 90.0 ms | **3.3 ms** | 47.3 ms | **3.3 ms** |
| `EnergyGridCache.extractAEPower` | 25.1 ms | **0.23 ms** | 17.3 ms | **0.18 ms** |
| `EnergyGridCache.injectPower` | 6.3 ms | **0.23 ms** | 5.2 ms | **0.25 ms** |
| `PartP2PFEPower` | 9.4 ms | **0.47 ms** | 7.6 ms | **0.37 ms** |
| `ContainerCraftingCPU` / `ContainerCraftingStatus` | 0.32 ms | 0.47 ms | 0.73 ms | 0.43 ms |

- 「1tick の実処理時間」は、サーバーの tick の中でサンプリングされた時間を tick 数で割ったものです。TPS が 20 を下回った計測では spark/flare が表示する MSPT がこれより小さく出ていたので、代わりに TPS とこの値を使っています。
- プロファイルの中で tick の統計が抜けている 10 秒区間は除いています。
- `ContainerCraftingCPU` / `ContainerCraftingStatus` はクラフト状況の画面を開いている間だけ動く処理です。計測ごとに画面を開いていた時間が違います（画面を開いていた 10 秒区間の数：表の列の順に 5・38・15・32）。この行は参考値です。
