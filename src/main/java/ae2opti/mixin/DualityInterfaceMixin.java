package ae2opti.mixin;

import ae2opti.AE2OptiConfig;
import appeng.helpers.DualityInterface;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.RandomAccess;
import java.util.Set;

/**
 * インターフェイスの pushPattern の頭にある {@code craftingList.contains(パターン)} を軽くする（crafting.fastPatternLookup）。
 *
 * <p>AE2UEL v0.56.5 まで craftingList は ArrayList。contains は「渡されたパターン.equals(中の各パターン)」を
 * 当たるまで順に呼ぶ。エンコードされたパターンはどれも同じアイテムなので、外れるたびに NBT を丸ごと比べていた
 * （spark: ArrayList.contains 0.36%、中身は FluidPatternDetails.equals・PatternHelper.equals → AEItemStack.equals）。
 * v0.56.6 以降は ObjectOpenHashSet だが、こちらはパターンの hashCode が毎回走る（PackagedAuto などは重い）。</p>
 *
 * <p>CPU が送ってくるパターンは、このインターフェイスが網に登録したものと同じオブジェクト。
 * なので、まず「同じオブジェクトが入っているか」を == だけで探す（中身は多くても数十個）。
 * 見つからないときだけ元の contains を呼ぶ。結果は元と同じ。</p>
 *
 * <p>ワールドを入り直すと、動いているジョブのパターンは NBT から読み直した別のオブジェクトになり、== では当たらない。
 * その場合は元の contains の結果を覚えておく（同じリストで個数が変わらない間・最大 {@link #AE2OPTI$MEMO_LIMIT} 件）。
 * 覚えた結果は updateCraftingList（パターンの出し入れ）のたびに捨てる。</p>
 *
 * <p>AE2UEL のバージョンによってリストの型が違うので、List 版と Set 版の両方を用意し、当たったほうだけが使われる（require = 0）。</p>
 */
@Mixin(value = DualityInterface.class, remap = false)
public abstract class DualityInterfaceMixin {

    /** 覚えておく結果の上限。超えたら一度空にする */
    @Unique
    private static final int AE2OPTI$MEMO_LIMIT = 64;

    /** == で当たらなかったパターン（同じオブジェクト） → 元の contains の結果 */
    @Unique
    private final Map<Object, Boolean> ae2opti$containsMemo = new IdentityHashMap<>();

    /** 覚えた結果がどのリストのものか。リストが差し替わったり個数が変わったりしたら捨てる */
    @Unique
    private Collection<?> ae2opti$memoOwner;

    @Unique
    private int ae2opti$memoSize = -1;

    /** AE2UEL v0.56.5 まで（craftingList が List） */
    @WrapOperation(method = "pushPattern",
            at = @At(value = "INVOKE", target = "Ljava/util/List;contains(Ljava/lang/Object;)Z"),
            require = 0)
    private boolean ae2opti$containsList(List<?> list, Object key, Operation<Boolean> original) {
        return this.ae2opti$contains(list, key, original);
    }

    /** AE2UEL v0.56.6 から（craftingList が Set） */
    @WrapOperation(method = "pushPattern",
            at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z"),
            require = 0)
    private boolean ae2opti$containsSet(Set<?> set, Object key, Operation<Boolean> original) {
        return this.ae2opti$contains(set, key, original);
    }

    /** パターンの出し入れがあったら、覚えた結果を捨てる */
    @Inject(method = "updateCraftingList", at = @At("RETURN"))
    private void ae2opti$clearContainsMemo(CallbackInfo ci) {
        this.ae2opti$resetMemo();
    }

    @Unique
    private boolean ae2opti$contains(Collection<?> c, Object key, Operation<Boolean> original) {
        if (c == null || key == null || !AE2OptiConfig.crafting.fastPatternLookup) {
            return original.call(c, key);
        }

        // 1. 同じオブジェクトを探す（equals も hashCode も呼ばない）
        if (c instanceof List && c instanceof RandomAccess) {
            final List<?> list = (List<?>) c;
            for (int i = 0, n = list.size(); i < n; i++) {
                if (list.get(i) == key) {
                    return true;
                }
            }
        } else {
            for (Object o : c) {
                if (o == key) {
                    return true;
                }
            }
        }

        // 2. 当たらなかった（ワールドを入り直したあとのジョブなど）。前に調べた結果があれば使う
        if (c != this.ae2opti$memoOwner || c.size() != this.ae2opti$memoSize) {
            this.ae2opti$resetMemo();
            this.ae2opti$memoOwner = c;
            this.ae2opti$memoSize = c.size();
        }
        final Boolean memo = this.ae2opti$containsMemo.get(key);
        if (memo != null) {
            return memo;
        }

        // 3. 元の contains で調べて覚える
        final boolean result = original.call(c, key);
        if (this.ae2opti$containsMemo.size() >= AE2OPTI$MEMO_LIMIT) {
            this.ae2opti$containsMemo.clear();
        }
        this.ae2opti$containsMemo.put(key, result);
        return result;
    }

    @Unique
    private void ae2opti$resetMemo() {
        this.ae2opti$containsMemo.clear();
        this.ae2opti$memoOwner = null;
        this.ae2opti$memoSize = -1;
    }
}
