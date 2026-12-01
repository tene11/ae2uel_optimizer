package ae2opti.mixin;

import ae2opti.AE2OptiConfig;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.IMEInventory;
import appeng.api.storage.data.IAEStack;
import appeng.core.stats.Stats;
import appeng.util.Platform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * [S-1] 電力を使う出し入れ（Platform.poweredExtraction / poweredInsert）の二度手間をなくす（storage.directPoweredTransfer）。
 *
 * <p>AE2UEL は本番（MODULATE）でも、まず SIMULATE でネットワーク（または相手のインベントリ）に出し入れを試し、
 * 動かせる数を知ってから電力を確かめ、もう一度 MODULATE でやり直す。ネットワークを2回たどることになる。
 * インターフェイスの在庫補充（usePlan）・インポート/エクスポートバス・ターミナルなど、出し入れのほとんどがここを通る。
 * spark（Nomi-CEu）では、インターフェイスの在庫補充から 0.46%（ほとんどが液体インターフェイス）。</p>
 *
 * <p>ここでは GTNH フォーク（#1391）と同じく、MODULATE のときは次のようにする。</p>
 * <ol>
 *   <li>頼まれた数ぶんの電力があるかだけを SIMULATE で確かめ、払える数まで減らす（元と同じ計算）。</li>
 *   <li>その数で、いきなり MODULATE で出し入れする（1回だけ）。</li>
 *   <li>実際に動いた数ぶんだけ電力を払う。</li>
 * </ol>
 *
 * <p>元との違い: 元は SIMULATE で「動かせそう」と出た数ぶんの電力を先に払っていたので、SIMULATE と MODULATE の結果が
 * 食い違う相手（まれ）では、動かなかった分まで払っていた。こちらは動いた分だけ払う。動く数・戻り値は元と同じ。
 * SIMULATE のときは元の処理のまま。</p>
 *
 * <p>HEAD で止める（cancellable）ので、ほかの Mod がこのメソッドの中に入れた処理は、MODULATE のときは動かない。
 * ぶつかったら storage.directPoweredTransfer か mixins.platform を切る。</p>
 */
@Mixin(value = Platform.class, remap = false)
public abstract class PlatformMixin {

    @Inject(method = "poweredExtraction(Lappeng/api/networking/energy/IEnergySource;Lappeng/api/storage/IMEInventory;Lappeng/api/storage/data/IAEStack;Lappeng/api/networking/security/IActionSource;Lappeng/api/config/Actionable;)Lappeng/api/storage/data/IAEStack;",
            at = @At("HEAD"), cancellable = true)
    private static <T extends IAEStack<T>> void ae2opti$directExtraction(IEnergySource energy, IMEInventory<T> cell, T request,
            IActionSource src, Actionable mode, CallbackInfoReturnable<T> cir) {
        if (mode != Actionable.MODULATE || !AE2OptiConfig.storage.directPoweredTransfer
                || energy == null || cell == null || request == null || src == null) {
            // SIMULATE と、null（元の Preconditions に任せる）は元の処理
            return;
        }
        final long wanted = request.getStackSize();
        if (wanted <= 0) {
            return;
        }

        final double factor = ae2opti$factor(cell);
        final double power = energy.extractAEPower(wanted / factor, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        final long toExtract = Math.min((long) ((power * factor) + 0.9), wanted);
        if (toExtract <= 0) {
            cir.setReturnValue(null);
            return;
        }

        final T req = request.copy();
        req.setStackSize(toExtract);
        final T ret = cell.extractItems(req, Actionable.MODULATE, src);

        if (ret != null && ret.getStackSize() > 0) {
            energy.extractAEPower(ret.getStackSize() / factor, Actionable.MODULATE, PowerMultiplier.CONFIG);
            final int moved = (int) ret.getStackSize();
            src.player().ifPresent(player -> Stats.ItemsExtracted.addToPlayer(player, moved));
        }
        cir.setReturnValue(ret);
    }

    @Inject(method = "poweredInsert(Lappeng/api/networking/energy/IEnergySource;Lappeng/api/storage/IMEInventory;Lappeng/api/storage/data/IAEStack;Lappeng/api/networking/security/IActionSource;Lappeng/api/config/Actionable;)Lappeng/api/storage/data/IAEStack;",
            at = @At("HEAD"), cancellable = true)
    private static <T extends IAEStack<T>> void ae2opti$directInsert(IEnergySource energy, IMEInventory<T> cell, T input,
            IActionSource src, Actionable mode, CallbackInfoReturnable<T> cir) {
        if (mode != Actionable.MODULATE || !AE2OptiConfig.storage.directPoweredTransfer
                || energy == null || cell == null || input == null || src == null) {
            return;
        }
        final long wanted = input.getStackSize();
        if (wanted <= 0) {
            return;
        }

        final double factor = ae2opti$factor(cell);
        final double power = energy.extractAEPower(wanted / factor, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        final long toAdd = Math.min((long) ((power * factor) + 0.9), wanted);
        if (toAdd <= 0) {
            // 電力が無い: 元と同じく、何も入れずに input をそのまま返す
            cir.setReturnValue(input);
            return;
        }

        final long inserted;
        final T result;
        if (toAdd >= wanted) {
            // 全部入れる（元と同じく input をそのまま渡し、相手の残りをそのまま返す）
            result = cell.injectItems(input, Actionable.MODULATE, src);
            inserted = wanted - (result == null ? 0 : result.getStackSize());
        } else {
            // 電力が足りない分を残す（元と同じ形の戻り値）
            final T split = input.copy();
            split.setStackSize(toAdd);
            final T notStored = cell.injectItems(split, Actionable.MODULATE, src);
            inserted = toAdd - (notStored == null ? 0 : notStored.getStackSize());

            final T leftover = input.copy();
            leftover.decStackSize(toAdd);
            leftover.add(notStored);
            result = leftover;
        }

        if (inserted > 0) {
            energy.extractAEPower(inserted / factor, Actionable.MODULATE, PowerMultiplier.CONFIG);
            src.player().ifPresent(player -> Stats.ItemsInserted.addToPlayer(player, (int) inserted));
        }
        cir.setReturnValue(result);
    }

    @Unique
    private static double ae2opti$factor(IMEInventory<?> cell) {
        return Math.max(1.0, cell.getChannel().transferFactor());
    }
}
