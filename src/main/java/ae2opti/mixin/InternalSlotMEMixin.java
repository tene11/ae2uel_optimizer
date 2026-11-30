package ae2opti.mixin;

import ae2opti.AE2OptiConfig;
import appeng.api.storage.data.IAEItemStack;
import appeng.client.me.InternalSlotME;
import appeng.util.item.AEItemStack;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * [T-3] ターミナルのスロットが描画のたびに ItemStack をコピーしないようにする（terminal.cacheSlotStacks）。クライアント専用。
 *
 * <p>InternalSlotME.getStack は呼ばれるたびに {@code asItemStackRepresentation()}（NBT ごとの ItemStack のコピー）を返す。
 * スロットの描画で毎フレーム、1スロットにつき何回も呼ばれる。そこで、スロットごとに最後に作ったコピーを覚えておき、
 * 同じ種類（AE2 が種類ごとに1つだけ持つ定義の ItemStack が同じオブジェクト）のあいだは使い回す。</p>
 *
 * <p>コピーを返す {@code asItemStackRepresentation()} そのものは変えない（AE2 や他の Mod は新しいコピーが返ると思って使っている）。
 * 使い回すのはこのスロットの getStack だけ。返したものの数を誰かが書き換えていたら、作り直す。
 * バニラの GuiContainer.drawSlot は、数を書き換えるときは先にコピーしている。</p>
 */
@Mixin(value = InternalSlotME.class, remap = false)
public abstract class InternalSlotMEMixin {

    @Unique
    private ItemStack ae2opti$cachedDefinition;

    @Unique
    private ItemStack ae2opti$cachedStack;

    @WrapOperation(method = "getStack",
            // 呼び出し側の型（IAEItemStack）で書かれている。@WrapOperation の第1引数は、この型と完全に同じでないと適用に失敗する
            at = @At(value = "INVOKE", target = "Lappeng/api/storage/data/IAEItemStack;asItemStackRepresentation()Lnet/minecraft/item/ItemStack;"))
    private ItemStack ae2opti$cachedSlotStack(IAEItemStack ais, Operation<ItemStack> original) {
        if (!AE2OptiConfig.terminal.cacheSlotStacks || !(ais instanceof AEItemStack)) {
            return original.call(ais);
        }
        final ItemStack definition = ((AEItemStack) ais).getDefinition();
        final ItemStack cached = this.ae2opti$cachedStack;
        if (cached != null && definition == this.ae2opti$cachedDefinition
                && cached.getCount() == definition.getCount() && !cached.isEmpty()) {
            return cached;
        }
        final ItemStack stack = original.call(ais);
        this.ae2opti$cachedDefinition = definition;
        this.ae2opti$cachedStack = stack;
        return stack;
    }
}
