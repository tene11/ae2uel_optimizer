package ae2opti;

/**
 * MECraftingInventory に mixin で実装させる「在庫が増えた回数」の入れ物。
 * mixin パッケージの外に置くこと。
 *
 * <p>クラフトCPUの材料チェック（canCraft）の失敗を覚えておくのに使う。
 * canCraft の結果が false から true に変わるのは、CPUの在庫が増えたときだけなので、
 * 「失敗したときの番号」と今の番号が同じなら、もう一度チェックしても false になる。</p>
 */
public interface CraftingInventoryVersion {

    /** injectItems（MODULATE）で在庫が増えるたびに1つ進む番号 */
    long ae2opti$getVersion();
}
