package ae2opti.mixin;

import ae2opti.AE2OptiConfig;
import ae2opti.ServerLoad;
import appeng.api.AEApi;
import appeng.api.networking.crafting.CraftingItemList;
import appeng.api.storage.channels.IItemStorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.container.implementations.ContainerCraftingCPU;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * クラフトCPUの状況画面（ContainerCraftingCPU と、それを継承するクラフト状況の画面 ContainerCraftingStatus）の更新間隔を、
 * 重さに合わせて変える。
 *
 * <p>AE2 は画面を開いている間、変わったアイテムを毎tick、GZIP で圧縮した3つのパケットにして送る。
 * 大量クラフト中は spark で 1.03% あった（2026-11-26）。</p>
 *
 * <ul>
 *   <li>普段は元どおり毎tick送る（リアルタイムに動いて見えるように）。</li>
 *   <li>1回の送信が重い（1tickあたりに直して cpuGuiSlowSendMicros 以上）か、
 *       サーバーの平均 MSPT が cpuGuiSlowMspt 以上なら、次は cpuGuiSlowInterval tick 後まで待つ。</li>
 *   <li>待っている間は {@code list.isEmpty()} を true に見せるだけ。変わったアイテムの一覧（list）は
 *       リセットされずにたまっていき、送るときにまとめて最新の数を送るので、取りこぼしはない。</li>
 * </ul>
 *
 * <p>予想時間など @GuiSync の値（super.detectAndSendChanges）は、今までどおり毎tick送る。</p>
 *
 * <p>あわせて、送るときの「予定（PENDING）」の数の数え方を軽くする（crafting.cpuGuiFastPending）。
 * {@code CraftingCPUCluster.getItemStack(what, PENDING)} は、アイテム1つごとに全タスクの出力を調べ直す
 * （変わったアイテムの数 × タスクの数）。AE2-VM の計算結果のようにタスクが多いジョブでは、spark で 0.97%
 * （そのうち isSameType だけで 0.59%）あった（2026-12-01）。送るたびに、本家の
 * {@code getListOfItem(list, PENDING)}（同じ集計）で一覧を1回だけ作り、そこから引く。結果は元と同じ。</p>
 *
 * <p>メソッド名は開発環境（MCP 名）と本番（SRG 名）の両方を書いておく（どちらか片方に当たればよい）。
 * AE2Enhanced（MixinContainerCraftingCPUThrottle）も同じ {@code list.isEmpty()} を包んでいるが、
 * どちらも @WrapOperation なので重ねがけで動く。CrazyAE はクラフト状況の画面を @Overwrite しているが、
 * 最後に super.detectAndSendChanges() を呼ぶので、こちらの処理は通る。</p>
 */
@Mixin(value = ContainerCraftingCPU.class, remap = false,priority = 1100)
public abstract class ContainerCraftingCPUMixin {

    /** 送信を何回見送るか（残り） */
    @Unique
    private int ae2opti$wait;

    /** 前に送ってから何tick経ったか */
    @Unique
    private int ae2opti$ticksSinceSend = 1;

    /** このtickは送っているか */
    @Unique
    private boolean ae2opti$sending;

    @Unique
    private long ae2opti$startNanos;

    /** この送信で作った「予定」の一覧（送るたびに作り直す） */
    @Unique
    private IItemList<IAEItemStack> ae2opti$pending;

    /** ae2opti$pending を作ったCPU */
    @Unique
    private CraftingCPUCluster ae2opti$pendingCpu;

    @Inject(method = {"detectAndSendChanges", "func_75142_b"}, at = @At("HEAD"))
    private void ae2opti$guiHead(CallbackInfo ci) {
        this.ae2opti$sending = false;
        this.ae2opti$startNanos = System.nanoTime();
        this.ae2opti$pending = null;
        this.ae2opti$pendingCpu = null;
    }

    /**
     * {@code getItemStack(out, PENDING)} を、送信ごとに1回だけ作る一覧から引く形にする。
     *
     * <p>本家は「出力が isSameType のタスクの (出力数 × 残り回数) の合計」を、元の {@code what} の数を入れ替えて返す。
     * {@code getListOfItem(PENDING)} は同じ合計を ItemList に足していく（同じ種類はまとめられる）ので、
     * findPrecise で引いた数を {@code what} のコピーに入れれば同じ結果になる。</p>
     */
    @WrapOperation(method = {"detectAndSendChanges", "func_75142_b"},
            at = @At(value = "INVOKE",
                    target = "Lappeng/me/cluster/implementations/CraftingCPUCluster;getItemStack(Lappeng/api/storage/data/IAEItemStack;Lappeng/api/networking/crafting/CraftingItemList;)Lappeng/api/storage/data/IAEItemStack;"))
    private IAEItemStack ae2opti$fastPending(CraftingCPUCluster cpu, IAEItemStack what, CraftingItemList which,
            Operation<IAEItemStack> original) {
        if (which != CraftingItemList.PENDING || !AE2OptiConfig.crafting.cpuGuiFastPending || what == null) {
            return original.call(cpu, what, which);
        }
        if (this.ae2opti$pending == null || this.ae2opti$pendingCpu != cpu) {
            final IItemList<IAEItemStack> list = AEApi.instance().storage()
                    .getStorageChannel(IItemStorageChannel.class).createList();
            cpu.getListOfItem(list, CraftingItemList.PENDING);
            this.ae2opti$pending = list;
            this.ae2opti$pendingCpu = cpu;
        }
        final IAEItemStack found = this.ae2opti$pending.findPrecise(what);
        final IAEItemStack result = what.copy();
        result.setStackSize(found == null ? 0L : found.getStackSize());
        return result;
    }

    @WrapOperation(method = {"detectAndSendChanges", "func_75142_b"},
            at = @At(value = "INVOKE", target = "Lappeng/api/storage/data/IItemList;isEmpty()Z"))
    private boolean ae2opti$throttleGui(IItemList<?> list, Operation<Boolean> original) {
        final boolean empty = original.call(list);
        if (empty || !AE2OptiConfig.crafting.cpuGuiAdaptiveUpdate) {
            return empty;
        }
        if (this.ae2opti$wait > 0) {
            this.ae2opti$wait--;
            // 送らない（一覧はそのまま残る）
            return true;
        }
        this.ae2opti$sending = true;
        return false;
    }

    @Inject(method = {"detectAndSendChanges", "func_75142_b"}, at = @At("RETURN"))
    private void ae2opti$guiReturn(CallbackInfo ci) {
        // 一覧はこの送信の間だけ使う（tickをまたいで持たない）
        this.ae2opti$pending = null;
        this.ae2opti$pendingCpu = null;
        final AE2OptiConfig.Crafting cfg = AE2OptiConfig.crafting;
        if (!this.ae2opti$sending) {
            if (this.ae2opti$ticksSinceSend < Integer.MAX_VALUE) {
                this.ae2opti$ticksSinceSend++;
            }
            return;
        }
        this.ae2opti$sending = false;

        final long elapsed = System.nanoTime() - this.ae2opti$startNanos;
        final int interval = Math.max(1, cfg.cpuGuiSlowInterval);
        // まとめて送った分は重くなるので、1tickあたりに直してから比べる（遅いまま戻らなくなるのを防ぐ）
        final long perTick = elapsed / Math.max(1, Math.min(this.ae2opti$ticksSinceSend, interval));
        this.ae2opti$ticksSinceSend = 1;

        final boolean heavySend = cfg.cpuGuiSlowSendMicros > 0 && perTick >= cfg.cpuGuiSlowSendMicros * 1_000L;
        final boolean heavyServer = cfg.cpuGuiSlowMspt > 0 && ServerLoad.averageMspt() >= cfg.cpuGuiSlowMspt;
        this.ae2opti$wait = (heavySend || heavyServer) ? interval - 1 : 0;
    }
}
