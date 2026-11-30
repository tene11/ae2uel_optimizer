package ae2opti.client;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * アイテムの表示名と、小文字にした表示名を、アイテムの種類（＋NBT）ごとに1つだけ覚える（terminal.shareItemNames）。
 * クライアント専用。全部の画面（ターミナル、ワイヤレス、パターン、AE2Enhanced などの ItemRepo を使う画面）で共有する。
 *
 * <p>鍵は {@code AEItemStack.getDefinition()} が返す ItemStack。これは AE2 がアイテムの種類（＋NBT）ごとに1つだけ作って
 * 使い回している（AESharedItemStack の中身）ので、同じ種類なら同じオブジェクトになる。
 * AESharedItemStack 自体は AE2 の外から型を書けない（パッケージ内だけのクラス）ので、その中身の ItemStack を鍵にしている。
 * ItemStack は equals / hashCode を上書きしていないので、WeakHashMap は「同じオブジェクトかどうか」で引く。
 * AE2 がその種類を使わなくなれば、ここからも自動で消える。</p>
 *
 * <p>AE2 の AEItemStack も表示名を覚えるが、それはオブジェクトごとで、コピー（クラフト可能だけ表示のときの
 * {@code is.copy()} など）には引き継がれない。こちらは種類ごとなので、コピーでも作り直さずに済む。</p>
 *
 * <p>言語を切り替えたら、覚えた名前は使わない（言語ごとに作り直す）。メインスレッド以外からは使わない。</p>
 */
public final class ClientItemNames {

    private static final class Entry {
        final String lang;
        final String name;
        String lower;

        Entry(String lang, String name) {
            this.lang = lang;
            this.name = name;
        }
    }

    private static final Map<ItemStack, Entry> NAMES = new WeakHashMap<>();

    private ClientItemNames() {
    }

    private static boolean usable() {
        final Minecraft mc = Minecraft.getMinecraft();
        return mc != null && mc.isCallingFromMinecraftThread();
    }

    private static String lang() {
        final Minecraft mc = Minecraft.getMinecraft();
        return mc.gameSettings == null ? "" : mc.gameSettings.language;
    }

    /** 覚えている表示名。無い・言語が違う・メインスレッド以外なら null */
    public static String getName(ItemStack definition) {
        if (definition == null || !usable()) {
            return null;
        }
        final Entry e = NAMES.get(definition);
        if (e == null || !e.lang.equals(lang())) {
            return null;
        }
        return e.name;
    }

    /** 作った表示名を覚える */
    public static void putName(ItemStack definition, String name) {
        if (definition == null || name == null || !usable()) {
            return;
        }
        final Entry e = NAMES.get(definition);
        if (e != null && e.name.equals(name) && e.lang.equals(lang())) {
            return;
        }
        NAMES.put(definition, new Entry(lang(), name));
    }

    /**
     * {@code name.toLowerCase()} と同じ結果を返す。name が覚えている表示名と同じオブジェクトなら、
     * 小文字にしたものも1回だけ作って使い回す。それ以外はそのまま toLowerCase する。
     */
    public static String lower(ItemStack definition, String name) {
        if (definition != null && name != null && usable()) {
            final Entry e = NAMES.get(definition);
            if (e != null && e.name == name) {
                String lower = e.lower;
                if (lower == null) {
                    lower = name.toLowerCase();
                    e.lower = lower;
                }
                return lower;
            }
        }
        return name == null ? null : name.toLowerCase();
    }
}
