package ae2opti.mixin;

import ae2opti.AE2OptiConfig;
import appeng.util.item.AEItemStack;
import com.google.common.collect.MapMaker;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

/**
 * [S-2] ストレージバスが Storage Drawers（IItemRepository）を読むときの、AE のアイテムの作り直しをなくす（storage.cacheDrawerStacks）。
 *
 * <p>ストレージバスは tick のたびに（変化が無いと間隔はのびる）、ドロワーの中身を全部
 * {@code AEItemStack.fromItemStack(記録の見本)} で AE のアイテムに作り直していた。これは毎回、AE の登録表（重さの大半は
 * NBT の比較）と鉱石辞書を引く。spark（Nomi-CEu）で ItemRepositoryAdapter の読み直し 0.41% のうち 0.23% がこれ。</p>
 *
 * <p>Storage Drawers が返す見本（itemPrototype）は、ドロワーが中に持っている ItemStack そのもので、入れる物が変わると
 * 新しいオブジェクトに置き換わる。そこで「見本のオブジェクト → 作った AE のアイテム」を覚えておき、次からはそのコピー
 * （登録表も鉱石辞書も引かない）を返す。念のため、見本のアイテム・メタデータ・NBT のオブジェクトが変わっていたら作り直す。
 * 表は見本を弱参照で持つ（同じオブジェクトかどうかで引く）ので、ドロワーが見本を捨てれば消える。</p>
 *
 * <p>対象は ItemRepositoryAdapter.InventoryCache.update の中のラムダ（{@code lambda$update$0}）。
 * Storage Drawers の型（IItemRepository・ItemRecord）を書かずに済むように、その中の fromItemStack の呼び出しだけを包む。
 * ラムダの名前はコンパイラ次第なので require = 0（当たらなければ何もしない）。AE2UEL v0.56.5 と最新版で同じコード。</p>
 */
@Mixin(targets = "appeng.parts.misc.ItemRepositoryAdapter$InventoryCache", remap = false)
public abstract class ItemRepositoryAdapterMixin {

    /** 見本（ItemStack、同じオブジェクトかどうかで引く・弱参照） → 作ったときの情報 */
    @Unique
    private static final Map<ItemStack, Object[]> AE2OPTI$TEMPLATES = new MapMaker().weakKeys().makeMap();

    @WrapOperation(method = "lambda$update$0",
            at = @At(value = "INVOKE",
                    target = "Lappeng/util/item/AEItemStack;fromItemStack(Lnet/minecraft/item/ItemStack;)Lappeng/util/item/AEItemStack;"),
            require = 0)
    private static AEItemStack ae2opti$cachedFromItemStack(ItemStack proto, Operation<AEItemStack> original) {
        if (!AE2OptiConfig.storage.cacheDrawerStacks || proto == null || proto.isEmpty()) {
            return original.call(proto);
        }

        final Item item = proto.getItem();
        final int meta = proto.getMetadata();
        final NBTTagCompound tag = proto.getTagCompound();

        final Object[] entry = AE2OPTI$TEMPLATES.get(proto);
        if (entry != null && entry[1] == item && (Integer) entry[2] == meta && entry[3] == tag) {
            // 覚えた見本と同じ中身。コピーを返す（呼び出し側が数を書き換えるので、見本そのものは渡さない）
            return (AEItemStack) ((AEItemStack) entry[0]).copy();
        }

        final AEItemStack created = original.call(proto);
        if (created != null) {
            AE2OPTI$TEMPLATES.put(proto, new Object[]{created.copy(), item, meta, tag});
        }
        return created;
    }
}
