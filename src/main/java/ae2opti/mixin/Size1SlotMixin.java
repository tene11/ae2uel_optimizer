package ae2opti.mixin;

import ae2opti.AE2OptiConfig;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * [T-3] ターミナルのスロット描画で、数がすでに1の ItemStack をもう一度コピーしない（terminal.cacheSlotStacks）。クライアント専用。
 *
 * <p>AEBaseGui.drawSlot は ME スロットを描くとき、毎フレーム {@code new Size1Slot(slot)} を作り、その getStack が
 * 「元の ItemStack をコピーして数を1にしたもの」を返す。ME スロットの ItemStack（{@link InternalSlotMEMixin} が使い回すもの）は
 * もともと数が1なので、そのまま返す。数が1でなければ、今までどおりコピーする。</p>
 *
 * <p>Size1Slot は AE2 のパッケージの中だけのクラスなので、targets で指定する。getStack・ItemStack.copy は Minecraft のメソッドなので、
 * 開発環境（MCP 名）と本番（SRG 名）の両方を書いておく（どちらか片方に当たればよい）。</p>
 */
@Mixin(targets = "appeng.client.gui.Size1Slot", remap = false)
public abstract class Size1SlotMixin {

    @WrapOperation(method = {"getStack", "func_75211_c"},
            at = {
                    @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;copy()Lnet/minecraft/item/ItemStack;"),
                    @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;func_77946_l()Lnet/minecraft/item/ItemStack;")
            })
    private ItemStack ae2opti$skipSize1Copy(ItemStack stack, Operation<ItemStack> original) {
        if (AE2OptiConfig.terminal.cacheSlotStacks && stack.getCount() == 1) {
            return stack;
        }
        return original.call(stack);
    }
}
