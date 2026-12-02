package ae2opti.compat.gregtech;

import net.minecraft.item.ItemStack;

/**
 * GTCEu の ME Stocking Bus のスロットで、「入れ直そうとしている中身が今と同じか」を調べる。
 *
 * <p>GT 側の {@code ExportOnlyAEItemSlot.setStack(stack)} は、{@code stack.createItemStack()} を包み直して今の中身と置き換える。
 * ここでは、その置き換えたあとの中身が今の中身と同じになるか（アイテム・メタデータ・NBT・capability・数）を、
 * ItemStack を作らずに調べる。数は {@code createItemStack()} と同じく int の上限で切った値で比べる。</p>
 *
 * <p>GT・AE2 のクラスを参照しないので、単体テストで直接呼べる。</p>
 */
public final class StockCompare {

    private StockCompare() {
    }

    /**
     * @param current  今の中身（GT の WrappedItemStack が持つ ItemStack そのもの）。書き換えない。
     * @param incoming 入れ直そうとしている中身の見本（IAEItemStack#getDefinition）。書き換えない。
     * @param incomingSize 入れ直そうとしている数（IAEItemStack#getStackSize）
     * @return 置き換えても中身が変わらないとき true
     */
    public static boolean isSame(ItemStack current, ItemStack incoming, long incomingSize) {
        if (current == null || incoming == null || current.isEmpty() || incoming.isEmpty()) {
            return false;
        }
        if (incomingSize <= 0) {
            // createItemStack() が空になり、GT 側では中身が null になる（= 変わる）
            return false;
        }
        final int count = (int) Math.min(Integer.MAX_VALUE, incomingSize);
        return current.getCount() == count
                && ItemStack.areItemsEqual(current, incoming)
                && ItemStack.areItemStackTagsEqual(current, incoming)
                && current.areCapsCompatible(incoming);
    }
}
