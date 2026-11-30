# Testing AE2UEL Optimizer

How AE2UEL Optimizer was tested and how its performance was measured.

[English](#english) | [日本語](#日本語)

---

## English

### Test environment (2026/11/30)

Tests are done on a late-game Nomi-CEu world.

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


---

## 日本語

### テスト環境 (2026/11/30)

テストにはNomi-CEu の最終盤のワールドで行っています。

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
