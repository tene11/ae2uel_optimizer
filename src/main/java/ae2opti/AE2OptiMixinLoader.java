package ae2opti;

import zone.rong.mixinbooter.Context;
import zone.rong.mixinbooter.ILateMixinLoader;

import java.util.Arrays;
import java.util.List;

/**
 * AE2 のクラスを対象にするので late mixin として読み込む。
 * このクラスは mixin パッケージの外に置くこと（中に置くと MixinBooter 11 でクラッシュする）。
 *
 * <p>他の Mod 向けの mixin 設定は、その Mod が入っているときだけ読み込む。
 * 任意の Mod なので、無いときに読み込むと対象クラスが見つからずに起動できなくなるため。</p>
 * <ul>
 *     <li>mixins.ae2opti.betterp2p.json … Better P2P（betterp2p）</li>
 *     <li>mixins.ae2opti.draconic.json … Draconic Evolution（draconicevolution）</li>
 *     <li>mixins.ae2opti.packageddraconic.json … PackagedDraconic（packageddraconic）</li>
 *     <li>mixins.ae2opti.gregtech.json … GregTech CEu（gregtech）の ME ハッチ・バス</li>
 * </ul>
 *
 * <p>mixins.ae2opti.terminal.json（ItemRepo の Pattern.compile のキャッシュ）は逆に、AE2Enhanced（ae2enhanced）が
 * <b>無い</b>ときだけ読み込む。AE2Enhanced が同じ呼び出しを @Redirect していて、重ねると起動できないおそれがあるため。</p>
 *
 * <p>mixins.ae2opti.platform.json（Platform の電力つき出し入れ、storage.directPoweredTransfer）も、AE2Enhanced が
 * <b>無い</b>ときだけ読み込む。AE2Enhanced 1.7.5 の late mixin ローダーは、getMixinConfigs の中で appeng.util.Platform を
 * 読み込んでしまう。そのため Platform への mixin は「読み込まれるのが早すぎる」と言われて適用できず、
 * 本体の設定（mixins.ae2opti.json）に入れていたときは、本体の mixin がまるごと適用されなくなっていた。
 * 別の設定に分けておけば、ほかの理由で失敗しても止まるのはこの1つだけになる。
 * NAE2（1.6.4）の late mixin ローダーも、設定を読むついでに Platform を早く読み込む（Nomifactory CEu で -verbose:class により確認）ので、
 * この設定は "required": false にしてある。早く読み込まれた環境では警告を出してこの軽量化だけを飛ばし、起動は止めない。
 * NAE2 はたいていのパックに入っているので、mixins.platform は既定でオフにしてある（オフなら設定ごと読み込まない）。</p>
 */
public class AE2OptiMixinLoader implements ILateMixinLoader {

    private static final String MAIN_CONFIG = "mixins.ae2opti.json";
    private static final String BETTER_P2P_CONFIG = "mixins.ae2opti.betterp2p.json";
    private static final String DRACONIC_CONFIG = "mixins.ae2opti.draconic.json";
    private static final String PACKAGED_DRACONIC_CONFIG = "mixins.ae2opti.packageddraconic.json";
    private static final String TERMINAL_CONFIG = "mixins.ae2opti.terminal.json";
    private static final String PLATFORM_CONFIG = "mixins.ae2opti.platform.json";
    private static final String GREGTECH_CONFIG = "mixins.ae2opti.gregtech.json";

    @Override
    public List<String> getMixinConfigs() {
        return Arrays.asList(MAIN_CONFIG, TERMINAL_CONFIG, PLATFORM_CONFIG, BETTER_P2P_CONFIG, DRACONIC_CONFIG, PACKAGED_DRACONIC_CONFIG, GREGTECH_CONFIG);
    }

    @Override
    public boolean shouldMixinConfigQueue(Context context) {
        switch (context.mixinConfig()) {
            case BETTER_P2P_CONFIG:
                return context.isModPresent("betterp2p");
            case DRACONIC_CONFIG:
                return context.isModPresent("draconicevolution");
            case PACKAGED_DRACONIC_CONFIG:
                return context.isModPresent("packageddraconic");
            case GREGTECH_CONFIG:
                return context.isModPresent("gregtech");
            case TERMINAL_CONFIG:
                return !context.isModPresent("ae2enhanced");
            case PLATFORM_CONFIG:
                // 既定でオフ（mixins.platform）。オフのときは設定ごと読み込まないので、「早すぎる」のエラーもログに出ない。
                return !context.isModPresent("ae2enhanced")
                        && AE2OptiMixinPlugin.readEnabled().getOrDefault("platform", AE2OptiMixinPlugin.defaultFor("platform"));
            default:
                return true;
        }
    }
}
