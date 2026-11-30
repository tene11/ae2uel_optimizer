package ae2opti;

import appeng.api.networking.crafting.ICraftingMedium;
import appeng.api.networking.crafting.ICraftingPatternDetails;

import java.util.AbstractMap;
import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * クラフトCPUの visitedMediums（パターン → 送り先の順番待ちの列）の代わりに入れる Map。
 * crafting.fairMediumOrder で使う。mixin パッケージの外に置くこと。
 *
 * <p>AE2UEL の executeCrafting は、この Map に対して containsKey / get / put しかしない。
 * 列が空になると、送り先の一覧の1番目から並べた新しい列を put する。そのため次のような偏りがあった。</p>
 * <ul>
 *   <li>列はCPUごと。同じ送り先を使うCPUが複数あると、どのCPUも1番目の送り先から試す。</li>
 *   <li>列を作り直すたびに1番目から。仕事が少ないときは、一覧の最初のほうの送り先ばかり使われる。</li>
 * </ul>
 *
 * <p>この Map は次のようにして、executeCrafting を書き換えずに偏りをなくす。</p>
 * <ul>
 *   <li>CPUが updateCraftingLogic をしている間は、列を網ごとに1つにする（{@link CraftingBudgetHolder#ae2opti$getMediumQueues}）。
 *       どのCPUも「前のCPUの続き」から試す。modern AE2 の CraftingProviderList と同じ考え方。</li>
 *   <li>put で新しい列が来たら、始まりの位置を1つずつずらしてから入れる（1番目、2番目、…の順に先頭になる）。</li>
 * </ul>
 *
 * <p>鍵は同じオブジェクトかどうかで見る（パターンの hashCode / equals を呼ばない）。
 * NBT から読み直したジョブのパターンは別のオブジェクトになるので、そのCPUだけ別の列になる（偏りが少し残るだけで、壊れはしない）。</p>
 *
 * <p>get は、列が無いときも null ではなく空の列を返す。executeCrafting の
 * {@code while (!visitedMediums.get(details).isEmpty())} の途中で網の列が空にされても落ちないようにするため。</p>
 */
public final class MediumQueueMap extends AbstractMap<ICraftingPatternDetails, Queue<ICraftingMedium>> {

    /** 終わったジョブのパターンが残り続けないように、これを超えたら一度空にする */
    private static final int LIMIT = 4096;

    /** 網の外（updateCraftingLogic の外）で呼ばれたときに使う、このCPUだけの列 */
    private final Map<ICraftingPatternDetails, Queue<ICraftingMedium>> localQueues = new IdentityHashMap<>();
    private final Map<ICraftingPatternDetails, int[]> localCursors = new IdentityHashMap<>();

    /** updateCraftingLogic の間だけ持つ、この網の入れ物。null ならこのCPUだけの列を使う */
    private CraftingBudgetHolder holder;

    /** updateCraftingLogic の頭で網を、終わりで null を渡す */
    public void setHolder(CraftingBudgetHolder holder) {
        this.holder = holder;
    }

    /** このCPUだけの列を空にする（網の列には触らない）。ジョブが終わったCPUで使う */
    public void clearLocal() {
        this.localQueues.clear();
        this.localCursors.clear();
    }

    private Map<ICraftingPatternDetails, Queue<ICraftingMedium>> queues() {
        final CraftingBudgetHolder h = this.holder;
        return h != null ? h.ae2opti$getMediumQueues() : this.localQueues;
    }

    private Map<ICraftingPatternDetails, int[]> cursors() {
        final CraftingBudgetHolder h = this.holder;
        return h != null ? h.ae2opti$getMediumCursors() : this.localCursors;
    }

    @Override
    public boolean containsKey(Object key) {
        return this.queues().containsKey(key);
    }

    @Override
    public Queue<ICraftingMedium> get(Object key) {
        final Queue<ICraftingMedium> queue = this.queues().get(key);
        return queue != null ? queue : new ArrayDeque<>(0);
    }

    @Override
    public Queue<ICraftingMedium> put(ICraftingPatternDetails key, Queue<ICraftingMedium> queue) {
        final Map<ICraftingPatternDetails, Queue<ICraftingMedium>> queues = this.queues();
        final Map<ICraftingPatternDetails, int[]> cursors = this.cursors();
        if (queues.size() >= LIMIT && !queues.containsKey(key)) {
            queues.clear();
            cursors.clear();
        }

        final int n = queue == null ? 0 : queue.size();
        if (n > 1 && AE2OptiConfig.crafting.fairMediumOrder) {
            int[] cursor = cursors.get(key);
            if (cursor == null) {
                cursor = new int[1];
                cursors.put(key, cursor);
            }
            // 始まりの位置までの送り先を、列の後ろに回す
            final int shift = cursor[0] % n;
            for (int i = 0; i < shift; i++) {
                queue.add(queue.poll());
            }
            cursor[0] = (shift + 1) % n;
        }
        return queues.put(key, queue);
    }

    @Override
    public Queue<ICraftingMedium> remove(Object key) {
        return this.queues().remove(key);
    }

    @Override
    public int size() {
        return this.queues().size();
    }

    @Override
    public boolean isEmpty() {
        return this.queues().isEmpty();
    }

    /** 網の列を空にしないように、clear はこのCPUだけの列にしか効かない */
    @Override
    public void clear() {
        this.clearLocal();
    }

    @Override
    public Set<Entry<ICraftingPatternDetails, Queue<ICraftingMedium>>> entrySet() {
        return this.queues().entrySet();
    }
}
