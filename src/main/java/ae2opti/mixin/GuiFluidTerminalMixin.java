package ae2opti.mixin;

import ae2opti.AE2OptiConfig;
import appeng.client.me.FluidRepo;
import appeng.fluids.client.gui.GuiFluidTerminal;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * [T-1] 液体ターミナルの並べ直しの回数を減らす（terminal.resortIntervalMillis）。クライアント専用。
 *
 * <p>GuiFluidTerminal.postUpdate はパケットが届くたびに FluidRepo.updateView を呼び、毎回全部を並べ直す
 * （FluidRepo には「変わったか」の印が無く、updateScreen からも呼ばれない）。
 * そこで postUpdate からの並べ直しは、前の並べ直しから指定の時間がたつまで待たせ、待たせた分は
 * updateScreen で時間がたってからまとめて1回やる。検索欄の入力・設定の切り替えからの並べ直しは、今までどおりすぐやる。</p>
 *
 * <p>ワイヤレス液体ターミナル（GuiWirelessFluidTerminal）は GuiFluidTerminal を継承しているので、こちらにも効く。</p>
 */
@Mixin(value = GuiFluidTerminal.class, remap = false)
public abstract class GuiFluidTerminalMixin {

    @Shadow
    @Final
    private FluidRepo repo;

    @Shadow
    private void setScrollBar() {
    }

    @Unique
    private long ae2opti$lastResortMillis;

    /** postUpdate で待たせた並べ直しがあるか */
    @Unique
    private boolean ae2opti$pendingResort;

    @WrapOperation(method = "postUpdate",
            at = @At(value = "INVOKE", target = "Lappeng/client/me/FluidRepo;updateView()V"))
    private void ae2opti$throttleFluidResort(FluidRepo repo, Operation<Void> original) {
        final int interval = AE2OptiConfig.terminal.resortIntervalMillis;
        final long now = Minecraft.getSystemTime();
        if (interval > 0 && now - this.ae2opti$lastResortMillis < interval) {
            this.ae2opti$pendingResort = true;
            return;
        }
        this.ae2opti$lastResortMillis = now;
        this.ae2opti$pendingResort = false;
        original.call(repo);
    }

    @Inject(method = {"updateScreen", "func_73876_c"}, at = @At("HEAD"))
    private void ae2opti$flushFluidResort(CallbackInfo ci) {
        if (!this.ae2opti$pendingResort) {
            return;
        }
        final long now = Minecraft.getSystemTime();
        if (now - this.ae2opti$lastResortMillis < AE2OptiConfig.terminal.resortIntervalMillis) {
            return;
        }
        this.ae2opti$lastResortMillis = now;
        this.ae2opti$pendingResort = false;
        this.repo.updateView();
        this.setScrollBar();
    }
}
