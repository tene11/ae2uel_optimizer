package ae2opti.mixin;

import ae2opti.AE2OptiConfig;
import ae2opti.client.ClientItemNames;
import appeng.api.config.Settings;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.IConfigManager;
import appeng.client.me.ItemRepo;
import appeng.integration.Integrations;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ME ターミナルの一覧（ItemRepo）の並べ直しを軽くする。クライアント専用（mixins.ae2opti.json の "client"）。
 * ItemRepo を使う画面すべて（ターミナル、クラフト・パターン・ワイヤレスターミナル、ポータブルセル、他の Mod の画面）に効く。
 *
 * <ul>
 *   <li><b>[T-1] 並べ直しの回数を減らす</b>（terminal.resortIntervalMillis）:
 *       GuiMEMonitorable.postUpdate はパケットが届くたびに updateView を呼び、中身が変わっていれば全部を並べ直す。
 *       クラフト中は1秒に何回も届く。そこで「中身が変わった」だけが理由の並べ直しは、前の並べ直しから
 *       指定の時間がたつまで待たせる（changed の印は残るので、updateScreen が毎tick呼ぶ updateView で、
 *       時間がたったら必ず並べ直される）。検索・並べ替え・表示の切り替え（resort）はすぐ並べ直す。</li>
 *   <li><b>[T-2] addIAE の無駄を消す</b>（terminal.fastSearch）: addIAE はアイテム1件ごとに、
 *       設定値の読み込み・検索文字の小文字化・検索語の split をやり直している。並べ直し1回の間は同じ結果なので、使い回す。
 *       正規表現の組み立て（Pattern.compile）は、AE2Enhanced が同じ場所を @Redirect しているので別の mixin
 *       （ae2opti.terminal.mixin.ItemRepoPatternMixin、AE2Enhanced が無いときだけ読み込む）でやる。</li>
 *   <li><b>[T-2] JEI 連動モードで、毎回 JEI に検索文字を送らない</b>（terminal.skipSameJeiText）:
 *       JEI の検索欄がすでに同じ文字（大文字小文字は区別しない。JEI は小文字にして持つ）なら送らない。</li>
 *   <li><b>[T-3] 小文字にした表示名を使い回す</b>（terminal.shareItemNames）: {@link ClientItemNames}。</li>
 * </ul>
 *
 * <p>AE2Enhanced との関係: AE2Enhanced は addIAE の HEAD（検索文字が空のときの近道）、addIAE の Pattern.compile と
 * updateView の List.sort（@Redirect）、GuiMEMonitorable.postUpdate の updateView の前（@Inject で止める）を触っている。
 * ここで触るのは changed の読み出し・getSetting・toLowerCase・split・updateJEI の呼び出しなので、重ならない。</p>
 */
@Mixin(value = ItemRepo.class, remap = false)
public abstract class ItemRepoMixin {

    /** 前に「中身が変わった」で並べ直した時刻（ミリ秒） */
    @Unique
    private long ae2opti$lastResortMillis;

    /** この updateView の間の、検索でツールチップも見るかの設定値。null = まだ読んでいない */
    @Unique
    private Enum<?> ae2opti$tooltipSetting;

    /** 小文字にした検索文字（元の文字と同じオブジェクトのときだけ使う） */
    @Unique
    private String ae2opti$lowerSrc;
    @Unique
    private String ae2opti$lower;

    /** 検索語の split の結果 */
    @Unique
    private String ae2opti$splitSrc;
    @Unique
    private String ae2opti$splitRegex;
    @Unique
    private String[] ae2opti$split;

    @Inject(method = "updateView", at = @At("HEAD"))
    private void ae2opti$beginView(CallbackInfo ci) {
        // 設定は画面から変えられるので、updateView ごとに1回は読み直す
        this.ae2opti$tooltipSetting = null;
    }

    /** [T-1] 「中身が変わった」だけなら、前の並べ直しから resortIntervalMillis たつまで待つ */
    @ModifyExpressionValue(method = "updateView",
            at = @At(value = "FIELD", target = "Lappeng/client/me/ItemRepo;changed:Z", opcode = Opcodes.GETFIELD))
    private boolean ae2opti$throttleResort(boolean changed) {
        if (!changed) {
            return false;
        }
        final int interval = AE2OptiConfig.terminal.resortIntervalMillis;
        if (interval <= 0) {
            return true;
        }
        final long now = Minecraft.getSystemTime();
        if (now - this.ae2opti$lastResortMillis < interval) {
            // 待つ。changed は true のまま残る（resort が true なら、このあとどのみち並べ直される）
            return false;
        }
        this.ae2opti$lastResortMillis = now;
        return true;
    }

    /** [T-2] SEARCH_TOOLTIPS の設定値は、updateView の間は1回だけ読む */
    @WrapOperation(method = "addIAE",
            at = @At(value = "INVOKE", target = "Lappeng/api/util/IConfigManager;getSetting(Lappeng/api/config/Settings;)Ljava/lang/Enum;"))
    private Enum<?> ae2opti$cachedSetting(IConfigManager manager, Settings setting, Operation<Enum<?>> original) {
        if (!AE2OptiConfig.terminal.fastSearch) {
            return original.call(manager, setting);
        }
        Enum<?> value = this.ae2opti$tooltipSetting;
        if (value == null) {
            value = original.call(manager, setting);
            this.ae2opti$tooltipSetting = value;
        }
        return value;
    }

    /** [T-2] 検索文字の小文字化（searchString.toLowerCase()）は、検索文字が変わったときだけ */
    @WrapOperation(method = "addIAE",
            at = @At(value = "INVOKE", target = "Ljava/lang/String;toLowerCase()Ljava/lang/String;", ordinal = 0))
    private String ae2opti$cachedSearchLower(String search, Operation<String> original) {
        if (!AE2OptiConfig.terminal.fastSearch) {
            return original.call(search);
        }
        if (search != this.ae2opti$lowerSrc || this.ae2opti$lower == null) {
            this.ae2opti$lower = original.call(search);
            this.ae2opti$lowerSrc = search;
        }
        return this.ae2opti$lower;
    }

    /** [T-3] 表示名（または Mod ID）の小文字化は、種類ごとに1回だけ */
    @WrapOperation(method = "addIAE",
            at = @At(value = "INVOKE", target = "Ljava/lang/String;toLowerCase()Ljava/lang/String;", ordinal = 1))
    private String ae2opti$cachedNameLower(String name, Operation<String> original,
            @Local(argsOnly = true) IAEItemStack is) {
        if (!AE2OptiConfig.terminal.shareItemNames || is == null) {
            return original.call(name);
        }
        return ClientItemNames.lower(is.getDefinition(), name);
    }

    /** [T-2] 検索語の split は、検索文字が変わったときだけ（結果の配列は読むだけなので使い回せる） */
    @WrapOperation(method = "addIAE",
            at = @At(value = "INVOKE", target = "Ljava/lang/String;split(Ljava/lang/String;)[Ljava/lang/String;"))
    private String[] ae2opti$cachedSplit(String text, String regex, Operation<String[]> original) {
        if (!AE2OptiConfig.terminal.fastSearch) {
            return original.call(text, regex);
        }
        if (this.ae2opti$split == null || !text.equals(this.ae2opti$splitSrc) || !regex.equals(this.ae2opti$splitRegex)) {
            this.ae2opti$split = original.call(text, regex);
            this.ae2opti$splitSrc = text;
            this.ae2opti$splitRegex = regex;
        }
        return this.ae2opti$split;
    }

    /** [T-2] JEI の検索欄がすでに同じ文字なら、送らない */
    @WrapOperation(method = "updateView",
            at = @At(value = "INVOKE", target = "Lappeng/client/me/ItemRepo;updateJEI(Ljava/lang/String;)V"))
    private void ae2opti$skipSameJeiText(ItemRepo self, String filter, Operation<Void> original) {
        if (AE2OptiConfig.terminal.skipSameJeiText && filter != null) {
            final String current = Integrations.jei().getSearchText();
            if (current != null && current.equalsIgnoreCase(filter)) {
                return;
            }
        }
        original.call(self, filter);
    }
}
