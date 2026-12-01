package ae2opti.mixin;

import ae2opti.CraftingInventoryVersion;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.data.IAEItemStack;
import appeng.crafting.MECraftingInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * クラフトCPUの在庫（MECraftingInventory）に「在庫が増えた回数」を持たせる。
 * crafting.cacheCraftCheckFailures で使う（{@link CraftingCPUClusterMixin}）。
 *
 * <p>MECraftingInventory はクラフト計算（CraftingJob）でも使われるが、ここでするのは数を1つ足すことだけなので、
 * 計算の重さはほぼ変わらない。</p>
 *
 * <p>在庫を増やす入り口は injectItems だけ（NBT からの読み込みも、ジョブ開始時の addStorage も、
 * 加工品が戻ってきたときもここを通る）。クラフトCPUが取り出した材料をそのまま戻すとき（executeCrafting の戻し入れ）は、
 * 在庫が増えたわけではないので数えない（{@link CraftingCPUClusterMixin}）。getItemList() に直接足す Mod があると番号が進まないが、
 * AE2UEL・AE2-VM にはそういう呼び出しはない。// 要ローカル検証: CrazyAE・AE2Enhanced・NAE2</p>
 */
@Mixin(value = MECraftingInventory.class, remap = false)
public abstract class MECraftingInventoryMixin implements CraftingInventoryVersion {

    @Unique
    private long ae2opti$version;

    /** false の間は番号を進めない（{@link CraftingInventoryVersion#ae2opti$setCountInjections}） */
    @Unique
    private boolean ae2opti$countInjections = true;

    // ジェネリクスの橋渡しメソッド（IAEStack 版）に当たらないように、引数まで書いている
    @Inject(method = "injectItems(Lappeng/api/storage/data/IAEItemStack;Lappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)Lappeng/api/storage/data/IAEItemStack;",
            at = @At("HEAD"))
    private void ae2opti$countInjection(IAEItemStack input, Actionable mode, IActionSource src,
            CallbackInfoReturnable<IAEItemStack> cir) {
        if (input != null && mode == Actionable.MODULATE && this.ae2opti$countInjections) {
            this.ae2opti$version++;
        }
    }

    @Override
    public long ae2opti$getVersion() {
        return this.ae2opti$version;
    }

    @Override
    public void ae2opti$setCountInjections(boolean count) {
        this.ae2opti$countInjections = count;
    }
}
