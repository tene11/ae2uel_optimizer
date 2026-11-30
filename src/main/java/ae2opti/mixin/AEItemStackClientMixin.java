package ae2opti.mixin;

import ae2opti.AE2OptiConfig;
import ae2opti.client.ClientItemNames;
import appeng.util.item.AEItemStack;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * AEItemStack の表示名を、アイテムの種類ごとに共有する（terminal.shareItemNames）。クライアント専用。
 *
 * <p>AE2 の getDisplayName は、オブジェクトごとに1回だけ表示名を作って覚える。
 * ただしコピーには引き継がれないので、「クラフト可能だけ表示」で並べ直すたびに全部のコピーで作り直していた
 * （GregTech のアイテムなどは表示名を作るのが重い）。そこで、種類ごとに {@link ClientItemNames} に覚えておき、
 * まだ作っていないオブジェクトはそこから受け取る。</p>
 *
 * <p>getDisplayName と displayName は @SideOnly(CLIENT) なので、この mixin は mixins.ae2opti.json の "client" に入れる。</p>
 */
@Mixin(value = AEItemStack.class, remap = false)
public abstract class AEItemStackClientMixin {

    @Shadow
    private String displayName;

    @Shadow
    public abstract ItemStack getDefinition();

    /** このオブジェクトで表示名を作るところ（HEAD で共有の名前が無かった）なら true */
    @Unique
    private boolean ae2opti$computingName;

    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
    private void ae2opti$sharedName(CallbackInfoReturnable<String> cir) {
        if (this.displayName != null || !AE2OptiConfig.terminal.shareItemNames) {
            return;
        }
        final String shared = ClientItemNames.getName(this.getDefinition());
        if (shared != null) {
            this.displayName = shared;
            cir.setReturnValue(shared);
        } else {
            this.ae2opti$computingName = true;
        }
    }

    @Inject(method = "getDisplayName", at = @At("RETURN"))
    private void ae2opti$rememberName(CallbackInfoReturnable<String> cir) {
        // 名前を作ったときだけ覚える（すでに覚えていた呼び出しでは何もしない）
        if (this.ae2opti$computingName) {
            this.ae2opti$computingName = false;
            ClientItemNames.putName(this.getDefinition(), cir.getReturnValue());
        }
    }
}
