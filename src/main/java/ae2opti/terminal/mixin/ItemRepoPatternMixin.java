package ae2opti.terminal.mixin;

import ae2opti.AE2OptiConfig;
import appeng.client.me.ItemRepo;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.regex.Pattern;

/**
 * [T-2] ItemRepo.addIAE の正規表現の組み立て（Pattern.compile）を、検索文字が変わったときだけにする（terminal.fastSearch）。
 * クライアント専用。
 *
 * <p>addIAE はアイテム1件ごとに Pattern.compile する（2000種類なら、並べ直すたびに2000回）。
 * 正規表現として正しくない検索文字なら、さらに毎回例外を投げてから Pattern.quote 版を組み立て直している。
 * 呼び出しは2か所（そのまま／quote したもの）あるので、それぞれ最後の結果（例外も）を覚える。</p>
 *
 * <p>AE2Enhanced も同じ Pattern.compile を @Redirect でキャッシュしている。@Redirect と重ねると起動できない
 * おそれがあるので、この mixin は別の設定（mixins.ae2opti.terminal.json）にし、AE2Enhanced が無いときだけ読み込む
 * （{@link ae2opti.AE2OptiMixinLoader}）。</p>
 */
@Mixin(value = ItemRepo.class, remap = false)
public abstract class ItemRepoPatternMixin {

    @Unique
    private String ae2opti$patternSrc0;
    @Unique
    private int ae2opti$patternFlags0;
    @Unique
    private Pattern ae2opti$pattern0;
    @Unique
    private RuntimeException ae2opti$patternError0;

    @Unique
    private String ae2opti$patternSrc1;
    @Unique
    private int ae2opti$patternFlags1;
    @Unique
    private Pattern ae2opti$pattern1;
    @Unique
    private RuntimeException ae2opti$patternError1;

    /** 1つめ: Pattern.compile(innerSearch, CASE_INSENSITIVE) */
    @WrapOperation(method = "addIAE",
            at = @At(value = "INVOKE", target = "Ljava/util/regex/Pattern;compile(Ljava/lang/String;I)Ljava/util/regex/Pattern;", ordinal = 0))
    private Pattern ae2opti$cachedCompile0(String regex, int flags, Operation<Pattern> original) {
        if (!AE2OptiConfig.terminal.fastSearch || regex == null) {
            return original.call(regex, flags);
        }
        if (regex.equals(this.ae2opti$patternSrc0) && flags == this.ae2opti$patternFlags0) {
            if (this.ae2opti$patternError0 != null) {
                throw this.ae2opti$patternError0;
            }
            return this.ae2opti$pattern0;
        }
        this.ae2opti$patternSrc0 = regex;
        this.ae2opti$patternFlags0 = flags;
        try {
            this.ae2opti$pattern0 = original.call(regex, flags);
            this.ae2opti$patternError0 = null;
            return this.ae2opti$pattern0;
        } catch (RuntimeException e) {
            this.ae2opti$pattern0 = null;
            this.ae2opti$patternError0 = e;
            throw e;
        }
    }

    /** 2つめ: 1つめが失敗したときの Pattern.compile(Pattern.quote(innerSearch), CASE_INSENSITIVE) */
    @WrapOperation(method = "addIAE",
            at = @At(value = "INVOKE", target = "Ljava/util/regex/Pattern;compile(Ljava/lang/String;I)Ljava/util/regex/Pattern;", ordinal = 1))
    private Pattern ae2opti$cachedCompile1(String regex, int flags, Operation<Pattern> original) {
        if (!AE2OptiConfig.terminal.fastSearch || regex == null) {
            return original.call(regex, flags);
        }
        if (regex.equals(this.ae2opti$patternSrc1) && flags == this.ae2opti$patternFlags1) {
            if (this.ae2opti$patternError1 != null) {
                throw this.ae2opti$patternError1;
            }
            return this.ae2opti$pattern1;
        }
        this.ae2opti$patternSrc1 = regex;
        this.ae2opti$patternFlags1 = flags;
        try {
            this.ae2opti$pattern1 = original.call(regex, flags);
            this.ae2opti$patternError1 = null;
            return this.ae2opti$pattern1;
        } catch (RuntimeException e) {
            this.ae2opti$pattern1 = null;
            this.ae2opti$patternError1 = e;
            throw e;
        }
    }
}
