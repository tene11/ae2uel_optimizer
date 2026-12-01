package ae2opti.mixin;

import ae2opti.AE2Opti;
import ae2opti.AE2OptiConfig;
import ae2opti.CraftingBudgetHolder;
import ae2opti.CraftingInventoryVersion;
import ae2opti.MediumQueueMap;
import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingMedium;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.WorldCoord;
import appeng.crafting.MECraftingInventory;
import appeng.me.cache.CraftingGridCache;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/**
 * ACO (AE2 Crafting Optimizer) の「CPU実行の時間予算」の考え方を 1.12.2 向けに書き直したもの。
 *
 * <p>updateCraftingLogic は remainingOperations = accelerator + 1 - (直近3tickの使用数)
 * だけパターンを送る。その accelerator の読み出しだけを差し替える。
 * GUI表示や getCoProcessors() の値は変えない。</p>
 *
 * <ol>
 *   <li>CPUごと: 実測時間に合わせて上限 (cap) を自動調整する。目標時間は
 *       targetMillisPerCpu と「網の予算の持ち分」の小さいほう。</li>
 *   <li>ME網ごと: 網の予算 (sharedMillisPerGrid) を、動いているCPUで均等に割る。
 *       使い切らなかったCPUの余りは、足りなかったCPUに回す（{@link CraftingBudgetHolder#ae2opti$getShareNanos}）。
 *       持ち分は前のtickの集計で決めるので、AE2 がCPUを回す順番に左右されない。</li>
 *   <li>緊急停止: それでも網が予算の {@link #EMERGENCY_FACTOR} 倍を使ったら、残りのCPUは最低限しか送らない。
 *       ただし前のtickに止められたCPUは止めない（同じCPUばかり後回しにならないように）。</li>
 *   <li>送り先のキャッシュ: このtick「埋まっている」と答えた送り先には、同じ網の中で聞き直さない。</li>
 *   <li>材料チェックの省略: パターンの送り先がすべて「埋まっている」と分かっているなら、canCraft を呼ばない。</li>
 *   <li>材料不足を覚える: canCraft が false だったパターンは、CPUの在庫が増えるまで canCraft を呼ばない
 *       （取り出した材料を戻すだけの「戻し入れ」は、在庫が増えたとは数えない）。</li>
 *   <li>送り先の順番待ちの列（visitedMediums）を、パターンのハッシュ計算をしない IdentityHashMap にする。</li>
 *   <li>送り先の偏りをなくす: 列を網で1つにし、作り直すたびに先頭をずらす（{@link MediumQueueMap}）。</li>
 * </ol>
 *
 * <p>以前は「網の予算を使い切ったら、残りのCPUは最低限」だった。CPUを回す順番は毎tick同じなので、
 * 後ろのほうのCPUがずっと後回しになる不具合があった（ROADMAP 優先度2）。</p>
 */
@Mixin(value = CraftingCPUCluster.class, remap = false)
public abstract class CraftingCPUClusterMixin {

    /** 網の予算の何倍を使ったら、残りのCPUを止めるか */
    @Unique
    private static final long EMERGENCY_FACTOR = 2L;

    @Shadow
    private int accelerator;

    @Shadow
    private int remainingOperations;

    @Shadow
    private MECraftingInventory inventory;

    @Shadow
    private boolean isComplete;

    @Shadow
    @Final
    @Mutable
    private Map<ICraftingPatternDetails, Queue<ICraftingMedium>> visitedMediums;

    /** 終わったジョブのパターンが残り続けないように、これを超えたら一度空にする */
    @Unique
    private static final int AE2OPTI$CRAFT_FAIL_LIMIT = 4096;

    /**
     * canCraft が false だったパターン（同じオブジェクト） → そのときの在庫の番号（{@link CraftingInventoryVersion}）。
     * long[] にしているのは、番号を書き換えるたびに Long を作らないため。
     */
    @Unique
    private final Map<ICraftingPatternDetails, long[]> ae2opti$craftFail = new IdentityHashMap<>();

    /** ae2opti$craftFail を記録したときの在庫。storeItems で在庫が作り直されたら、記録は捨てる */
    @Unique
    private MECraftingInventory ae2opti$craftFailInv;

    /** 実効コプロセッサ数の上限。-1 = まだ決まっていない（制限なし） */
    @Unique
    private int ae2opti$cap = -1;

    @Unique
    private long ae2opti$startNanos;

    /** このtickの目標時間（ナノ秒）。-1 = 自動調整しない */
    @Unique
    private long ae2opti$targetNanos = -1L;

    /** このtick、cap がこれより下がらない値 */
    @Unique
    private int ae2opti$floor;

    /** このtick、網の予算の緊急停止で止められたか */
    @Unique
    private boolean ae2opti$emergencyCut;

    /** 前のtick、緊急停止で止められたか */
    @Unique
    private boolean ae2opti$cutLastTick;

    /** このtick executeCrafting まで進んだか（タスクが無い・完了済みなら false） */
    @Unique
    private boolean ae2opti$ran;

    /** updateCraftingLogic の間だけ持つ、この網の CraftingGridCache */
    @Unique
    private CraftingGridCache ae2opti$grid;

    @Unique
    private static CraftingBudgetHolder ae2opti$holder(CraftingGridCache cc) {
        return cc instanceof CraftingBudgetHolder ? (CraftingBudgetHolder) cc : null;
    }

    /**
     * [D] visitedMediums を IdentityHashMap（crafting.fairMediumOrder なら {@link MediumQueueMap}）に差し替える。
     *
     * <p>executeCrafting は送り先を1つ試すたびに visitedMediums.get(details) を呼ぶので、そのたびにパターンの
     * hashCode / equals が走っていた（PackagedAuto のパターンなどは重い）。鍵は tasks の鍵と同じオブジェクトなので、
     * 同じオブジェクトかどうかで引いても結果は変わらない。</p>
     *
     * <p>CPU（クラスター）が組まれたときの設定で決まる。設定を変えたら、ワールドを入り直すかCPUを組み直すこと。</p>
     */
    @Inject(method = "<init>", at = @At("RETURN"))
    private void ae2opti$identityVisitedMediums(WorldCoord min, WorldCoord max, CallbackInfo ci) {
        if (AE2OptiConfig.crafting.fairMediumOrder) {
            this.visitedMediums = new MediumQueueMap();
        } else if (AE2OptiConfig.crafting.identityMediumQueue) {
            this.visitedMediums = new IdentityHashMap<>();
        }
    }

    /**
     * ジョブが終わったCPUの、パターンごとの記録を捨てる（AE2UEL の visitedMediums は消されずに残り続けていた）。
     *
     * <p>completeJob の中で消すと、送り出しの途中（pushPattern からすぐに加工品が戻ってきたとき）に
     * executeCrafting の visitedMediums.get(details) が null になって落ちるので、次の tick の頭で消す。</p>
     */
    @Inject(method = "updateCraftingLogic", at = @At("HEAD"))
    private void ae2opti$clearFinishedJob(IGrid grid, IEnergyGrid eg, CraftingGridCache cc, CallbackInfo ci) {
        if (!this.isComplete) {
            return;
        }
        if (!this.ae2opti$craftFail.isEmpty()) {
            this.ae2opti$craftFail.clear();
        }
        if (this.visitedMediums instanceof MediumQueueMap) {
            // 網で1つにした列は、ほかのCPUも使っているので消さない
            ((MediumQueueMap) this.visitedMediums).clearLocal();
        } else if (AE2OptiConfig.crafting.identityMediumQueue && !this.visitedMediums.isEmpty()) {
            this.visitedMediums.clear();
        }
    }

    @Inject(method = "updateCraftingLogic", at = @At("HEAD"))
    private void ae2opti$startTimer(IGrid grid, IEnergyGrid eg, CraftingGridCache cc, CallbackInfo ci) {
        this.ae2opti$startNanos = System.nanoTime();
        this.ae2opti$ran = false;
        this.ae2opti$grid = cc;

        final AE2OptiConfig.Crafting cfg = AE2OptiConfig.crafting;
        long target = cfg.throttleCpu ? cfg.targetMillisPerCpu * 1_000_000L : -1L;
        int floor = cfg.minCoProcessors;
        boolean cut = false;

        final CraftingBudgetHolder holder = ae2opti$holder(cc);
        if (cfg.sharedGridBudget && holder != null) {
            final long budget = cfg.sharedMillisPerGrid * 1_000_000L;
            final long share = holder.ae2opti$getShareNanos(budget);
            if (target < 0 || share < target) {
                // 網の持ち分のほうが厳しい: 持ち分を目標にし、下限も「網が混んでいるとき」の値にする
                target = share;
                floor = cfg.minCoProcessorsWhenGridBusy;
            }
            cut = holder.ae2opti$getUsedNanos() >= budget * EMERGENCY_FACTOR && !this.ae2opti$cutLastTick;
        }

        this.ae2opti$targetNanos = target;
        this.ae2opti$floor = floor;
        this.ae2opti$emergencyCut = cut;

        if (this.visitedMediums instanceof MediumQueueMap) {
            ((MediumQueueMap) this.visitedMediums).setHolder(cfg.fairMediumOrder ? holder : null);
        }
    }

    @ModifyExpressionValue(method = "updateCraftingLogic",
            at = @At(value = "FIELD",
                    target = "Lappeng/me/cluster/implementations/CraftingCPUCluster;accelerator:I",
                    opcode = Opcodes.GETFIELD))
    private int ae2opti$limitCoProcessors(int original) {
        int result = original;

        if (this.ae2opti$targetNanos >= 0) {
            final int min = Math.min(original, this.ae2opti$floor);
            if (this.ae2opti$cap < 0 || this.ae2opti$cap > original) {
                this.ae2opti$cap = original;
            } else if (this.ae2opti$cap < min) {
                this.ae2opti$cap = min;
            }
            result = this.ae2opti$cap;
        } else {
            this.ae2opti$cap = -1;
        }

        if (this.ae2opti$emergencyCut) {
            result = Math.min(result, AE2OptiConfig.crafting.minCoProcessorsWhenGridBusy);
        }
        return result;
    }

    @Inject(method = "executeCrafting", at = @At("HEAD"))
    private void ae2opti$markRan(IEnergyGrid eg, CraftingGridCache cc, CallbackInfo ci) {
        this.ae2opti$ran = true;
    }

    /**
     * [A] 「埋まっている」という答えだけを、このtickの間、網ごとに覚える。
     * 「空いている」は覚えない（パターンを送ると埋まるため）。
     */
    @WrapOperation(method = "executeCrafting",
            at = @At(value = "INVOKE",
                    target = "Lappeng/api/networking/crafting/ICraftingMedium;isBusy()Z"))
    private boolean ae2opti$cacheBusy(ICraftingMedium medium, Operation<Boolean> original) {
        final CraftingBudgetHolder holder = ae2opti$holder(this.ae2opti$grid);
        if (!AE2OptiConfig.crafting.cacheBusyMediums || holder == null || !holder.ae2opti$inUpdateTick()) {
            return original.call(medium);
        }
        if (holder.ae2opti$isKnownBusy(medium)) {
            return true;
        }
        final boolean busy = original.call(medium);
        if (busy) {
            holder.ae2opti$markBusy(medium);
        }
        return busy;
    }

    /**
     * canCraft（材料のシミュレート取り出し）の前に、次の2つを試す。
     *
     * <p><b>[C] 送り先が全部埋まっているなら false</b>（crafting.skipCraftCheckWhenAllBusy）:
     * 元の処理でも、canCraft が true になったあと送り先が全部埋まっていれば何も送られないので、結果は同じ。
     * 違いは、visitedMediums の順番待ちの列が空になるまで回されないことだけ（次に回る送り先が少し変わる）。
     * この false は材料不足ではないので、[E] では覚えない。</p>
     *
     * <p><b>[E] 材料不足を覚える</b>（crafting.cacheCraftCheckFailures）:
     * canCraft が false から true に変わるのは、CPUの在庫が増えたときだけ（在庫が減っても true にはならない）。
     * なので false だったときの在庫の番号を覚えておき、番号が変わっていなければ canCraft を呼ばずに false を返す。
     * 中間素材待ちで止まっているパターンが多い大きなジョブ（AE2-VM の計算結果など）ほど効く。結果は元と同じ。</p>
     *
     * <p>AE2Enhanced は canCraft の失敗を「CPUの在庫が変わるまで」覚える（CanCraftCacheService）。
     * [C] で false を返すと材料不足として覚えられ、送り先が空いても止まったままになりうる。
     * [E] は同じことの二重がけになる。なので AE2Enhanced があるときは、どちらも使わない。</p>
     */
    @WrapOperation(method = "executeCrafting",
            at = @At(value = "INVOKE",
                    target = "Lappeng/me/cluster/implementations/CraftingCPUCluster;canCraft(Lappeng/api/networking/crafting/ICraftingPatternDetails;[Lappeng/api/storage/data/IAEItemStack;)Z"))
    private boolean ae2opti$checkCanCraft(CraftingCPUCluster self, ICraftingPatternDetails details,
            IAEItemStack[] condensedInputs, Operation<Boolean> original) {
        if (AE2Opti.ae2EnhancedLoaded) {
            return original.call(self, details, condensedInputs);
        }
        final AE2OptiConfig.Crafting cfg = AE2OptiConfig.crafting;
        if (cfg.skipCraftCheckWhenAllBusy && cfg.cacheBusyMediums && this.ae2opti$allTargetsKnownBusy(details)) {
            return false;
        }
        if (!cfg.cacheCraftCheckFailures) {
            return original.call(self, details, condensedInputs);
        }

        final MECraftingInventory inv = this.inventory;
        if (!(inv instanceof CraftingInventoryVersion)) {
            // MECraftingInventoryMixin が当たっていない
            return original.call(self, details, condensedInputs);
        }
        if (inv != this.ae2opti$craftFailInv) {
            this.ae2opti$craftFail.clear();
            this.ae2opti$craftFailInv = inv;
        }
        final long version = ((CraftingInventoryVersion) inv).ae2opti$getVersion();
        final long[] failedAt = this.ae2opti$craftFail.get(details);
        if (failedAt != null && failedAt[0] == version) {
            // 前に足りなかったときから、在庫は増えていない
            return false;
        }

        final boolean result = original.call(self, details, condensedInputs);
        if (result) {
            if (failedAt != null) {
                this.ae2opti$craftFail.remove(details);
            }
        } else if (failedAt != null) {
            failedAt[0] = version;
        } else {
            if (this.ae2opti$craftFail.size() >= AE2OPTI$CRAFT_FAIL_LIMIT) {
                this.ae2opti$craftFail.clear();
            }
            this.ae2opti$craftFail.put(details, new long[]{version});
        }
        return result;
    }

    /**
     * [E] の続き: executeCrafting の中の「戻し入れ」では、在庫の番号（{@link CraftingInventoryVersion}）を進めない。
     *
     * <p>executeCrafting は、材料を取り出したあと送り先が受け取らなかった（pushPattern が false）ときや、
     * 取り出しが途中で足りなくなったときに、取り出した材料を injectItems でそのまま戻す。
     * これで番号が進むと、覚えていた材料不足がすべて捨てられ、ブロッキングモードのインターフェースや
     * 詰まった機械が多いと [E] がほとんど効かなくなっていた。</p>
     *
     * <p>戻し入れは、同じパターンの処理の中で取り出した物を戻すだけで、取り出しから戻すまでの間に
     * canCraft は呼ばれない。なので戻したあとの在庫は、材料不足を覚えたときより増えていない（結果は元と同じ）。</p>
     *
     * <p>executeCrafting の中の injectItems はこの戻し入れ（2か所）だけ。ほかの Mod が executeCrafting を
     * 書き換えていて当たらなくても、[E] が効きにくくなるだけなので require = 0。</p>
     */
    @WrapOperation(method = "executeCrafting",
            at = @At(value = "INVOKE",
                    target = "Lappeng/crafting/MECraftingInventory;injectItems(Lappeng/api/storage/data/IAEItemStack;Lappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)Lappeng/api/storage/data/IAEItemStack;"),
            require = 0)
    private IAEItemStack ae2opti$putBackWithoutVersion(MECraftingInventory inv, IAEItemStack input, Actionable mode,
            IActionSource src, Operation<IAEItemStack> original) {
        if (!(inv instanceof CraftingInventoryVersion)) {
            return original.call(inv, input, mode, src);
        }
        final CraftingInventoryVersion counter = (CraftingInventoryVersion) inv;
        counter.ae2opti$setCountInjections(false);
        try {
            return original.call(inv, input, mode, src);
        } finally {
            counter.ae2opti$setCountInjections(true);
        }
    }

    /** このパターンの送り先が、このtick全部「埋まっている」と分かっているなら true */
    @Unique
    private boolean ae2opti$allTargetsKnownBusy(ICraftingPatternDetails details) {
        final CraftingBudgetHolder holder = ae2opti$holder(this.ae2opti$grid);
        if (holder == null || !holder.ae2opti$inUpdateTick()) {
            return false;
        }
        // cc.getMediums はパターンのハッシュ計算が重い（spark で canCraft 本体より重かった）ので、同じオブジェクトで引くキャッシュを使う
        final List<ICraftingMedium> mediums = holder.ae2opti$getMediumsCached(details);
        if (mediums.isEmpty()) {
            return false;
        }
        for (ICraftingMedium m : mediums) {
            if (m != null && !holder.ae2opti$isKnownBusy(m)) {
                return false;
            }
        }
        // 送り先は全部埋まっている（null は元の処理でも捨てられる）
        return true;
    }

    @Inject(method = "updateCraftingLogic", at = @At("RETURN"))
    private void ae2opti$afterUpdate(IGrid grid, IEnergyGrid eg, CraftingGridCache cc, CallbackInfo ci) {
        final long elapsed = System.nanoTime() - this.ae2opti$startNanos;
        this.ae2opti$grid = null;
        if (this.visitedMediums instanceof MediumQueueMap) {
            ((MediumQueueMap) this.visitedMediums).setHolder(null);
        }

        final CraftingBudgetHolder holder = ae2opti$holder(cc);
        if (holder != null) {
            holder.ae2opti$addUsedNanos(elapsed);
            if (this.ae2opti$ran) {
                // 許された回数を使い切った = もっと送りたかった
                holder.ae2opti$recordCpu(this.remainingOperations <= 0, elapsed);
            }
        }

        final boolean cut = this.ae2opti$emergencyCut;
        this.ae2opti$cutLastTick = cut;

        // 止められたtickの時間は参考にならないので、cap は動かさない。
        // executeCrafting まで進まなかったtick（直近3tickで使い切っていて、送れる回数が0以下）も動かさない。
        // AE2 は「4tickで合計 accelerator+1 回まで」なので、たくさん送ったあとの3tickは何もしない。
        // そこで時間が短いからと cap を増やすと、3tickで約1.4倍になり、目標時間を超えたまま落ち着いてしまう。
        if (cut || !this.ae2opti$ran || this.ae2opti$targetNanos < 0 || this.ae2opti$cap < 0) {
            return;
        }
        final long target = Math.max(1L, this.ae2opti$targetNanos);
        final int max = this.accelerator;
        final int min = Math.min(max, this.ae2opti$floor);
        int cap = this.ae2opti$cap;

        if (elapsed > target) {
            // 目標を超えた: 比例で縮める（最低でも1/4は減らす）
            long proportional = (long) cap * target / elapsed;
            long fallback = cap - Math.max(1, cap / 4);
            cap = (int) Math.max(min, Math.min(proportional, fallback));
        } else if (elapsed < target / 2 && cap < max) {
            // 余裕がある: 1/8ずつ戻す
            cap = (int) Math.min(max, (long) cap + Math.max(1, cap / 8));
        }
        this.ae2opti$cap = cap;
    }
}
