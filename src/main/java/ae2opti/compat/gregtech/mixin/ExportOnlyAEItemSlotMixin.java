package ae2opti.compat.gregtech.mixin;

import ae2opti.AE2OptiConfig;
import ae2opti.compat.gregtech.StockCompare;
import appeng.api.storage.data.IAEItemStack;
import gregtech.common.metatileentities.multi.multiblockpart.appeng.slot.ExportOnlyAEItemSlot;
import gregtech.common.metatileentities.multi.multiblockpart.appeng.slot.ExportOnlyAESlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * [G-1] GTCEu の ME Stocking Bus：中身が変わらないときは「変わった」と通知しない（gregtech.skipUnchangedStock）。
 *
 * <p>Stocking Bus は {@code updateIntervals}（既定 40tick）ごと、Nomi-CEu では Nomi Labs の増殖対策でさらにレシピを始める直前にも、
 * 16 スロットすべての数を網から取り直して {@code setStack} で入れ直す。GTCEu 2.8.10 のアイテム用スロットの {@code setStack} は、
 * 中身が同じでも毎回包み直して通知（trigger）する。通知はマルチブロックの「入力が変わった」一覧に入り、
 * 材料が足りずに止まっていたマルチブロックが、そのたびにレシピ探索をやり直していた。</p>
 *
 * <p>入れ直したあとの中身が今と同じ（アイテム・メタデータ・NBT・capability・数）なら、何もせずに返す。
 * 中身が同じなので、GT から見える状態は元と同じ。液体用のスロット（ExportOnlyAEFluidSlot）は、GT 側がもともと同じならやめている。</p>
 *
 * <p>GTCEu（modid gregtech）があるときだけ読み込む（mixins.ae2opti.gregtech.json）。GTCEu 2.8.10（Nomi-CEu 1.7.7 同梱）と
 * 最新の開発版で、このメソッドは同じコード。</p>
 */
@Mixin(value = ExportOnlyAEItemSlot.class, remap = false)
public abstract class ExportOnlyAEItemSlotMixin extends ExportOnlyAESlot<IAEItemStack> {

    private ExportOnlyAEItemSlotMixin() {
        super();
    }

    @Inject(method = "setStack(Lappeng/api/storage/data/IAEItemStack;)V", at = @At("HEAD"), cancellable = true)
    private void ae2opti$skipUnchangedStock(IAEItemStack stack, CallbackInfo ci) {
        if (!AE2OptiConfig.gregtech.skipUnchangedStock || stack == null || this.stock == null) {
            // null どうしは元の処理がすぐ返す。片方だけ null は中身が変わる。
            return;
        }
        if (StockCompare.isSame(this.stock.getDefinition(), stack.getDefinition(), stack.getStackSize())) {
            ci.cancel();
        }
    }
}
