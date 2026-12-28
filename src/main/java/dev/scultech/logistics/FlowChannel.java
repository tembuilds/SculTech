package dev.scultech.logistics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Set;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * One channel of one network in one dimension: its ready lists, and the turn it is in.
 *
 * <p>In a turn every source, higher priority first, offers what it has to the targets, higher priority first. Targets of one priority get
 * equal shares, then whoever still wants more gets the rest. A turn may stop anywhere when the budget is used up and goes on in the next tick.
 */
final class FlowChannel<H, R> {
    /** Work is counted in parts of one attempted pair, so that looking and skipping are not free either. */
    static final int PAIR = 16;
    /** Idle channels wait longer, up to this many ticks. */
    private static final int LONGEST_WAIT = 40;
    /** One pair stops after this much work and goes on later: a store may hold thousands of different items. */
    private static final int LONGEST_PAIR = 512;

    final FlowCargo<H, R> cargo;
    private final int phase;

    private List<FlowEnd<H, R>> sources = List.of();
    /** By priority. */
    private List<List<FlowEnd<H, R>>> targets = List.of();
    private int[] cursors = {};
    /** The highest tier among the targets. */
    private int fastest;

    /** The tick from which the next turn may start. */
    int due;
    boolean queued;
    private int slot, idle;

    // ---- the turn
    private boolean working, movedAny;
    private int turn, sourceAt, groupAt, step, start, last;
    /** What the source had given when this group of targets began. */
    private int before;
    private boolean secondRound;
    private @Nullable FlowEnd<H, R> source;
    private final List<FlowEnd.Good<R>> stock = new ArrayList<>();
    /** Where in the stock this pair goes on. */
    private int goodAt;
    private int places, work, lookedAt;
    private final Map<R, Integer> ids = new HashMap<>();

    // ---- for tests and for finding out what a network costs
    long turns, moved, nanos;

    FlowChannel(FlowCargo<H, R> cargo, int phase, int now) {
        this.cargo = cargo;
        this.phase = phase;
        slot = now - Math.floorMod(now - phase, Flow.interval()); // the first turn comes with the next slot, so channels are spread
        due = slot + Flow.interval();
    }

    /** New lists. Wakes the channel, but never before the normal time after its last turn. A turn that was not finished is over. */
    void accept(List<FlowEnd<H, R>> ends) {
        ends.sort(Comparator.<FlowEnd<H, R>>comparingInt(end -> -end.link.priority()).thenComparing(end -> end.node.pos()).thenComparing(end -> end.node.face()));
        sources = new ArrayList<>();
        targets = new ArrayList<>();
        fastest = 0;
        for (FlowEnd<H, R> end : ends) {
            if (end.link.mode().extracts()) sources.add(end);
            if (!end.link.mode().inserts()) continue;
            if (targets.isEmpty() || targets.getLast().getFirst().link.priority() != end.link.priority()) targets.add(new ArrayList<>());
            targets.getLast().add(end);
            fastest = Math.max(fastest, end.node.tier());
        }
        cursors = new int[targets.size()];
        for (int i = 0; i < cursors.length; i++) cursors[i] = turn % targets.get(i).size();
        rotateSources(turn);
        working = false;
        source = null;
        idle = 0;
        due = slot + Flow.interval();
    }

    boolean hasWork() {
        return !sources.isEmpty() && !targets.isEmpty();
    }

    /** Sources of one priority take turns in being first. */
    private void rotateSources(int by) {
        for (int from = 0, to; from < sources.size(); from = to) {
            int priority = sources.get(from).link.priority();
            for (to = from + 1; to < sources.size() && sources.get(to).link.priority() == priority; ) to++;
            Collections.rotate(sources.subList(from, to), -(by % (to - from)));
        }
    }

    /** Starts a turn or goes on with it. Returns the work done, a little more than allowed at most. */
    int run(int now, int allowed) {
        long began = System.nanoTime();
        int used = 0, again = 0;
        if (!working) {
            working = true;
            movedAny = false;
            turn = turn + 1 & Integer.MAX_VALUE;
            slot = now - Math.floorMod(now - phase, Flow.interval());
            sourceAt = 0;
            ids.clear();
            rotateSources(1);
        } else if (source != null && lookedAt != now) {
            again = look(source); // a tick has passed, there may be something else in it now. Not part of what is allowed, or a huge store would never get further
        }
        lookedAt = now;
        while (used < allowed && working) used += source == null ? nextSource(now) : nextTarget();
        nanos += System.nanoTime() - began;
        return used + again;
    }

    boolean finished() {
        return !working;
    }

    private int nextSource(int now) {
        if (sourceAt >= sources.size()) {
            working = false;
            turns++;
            idle = movedAny ? 0 : Math.min(idle + 1, 10);
            int interval = Flow.interval();
            due = slot + interval * Math.clamp(LONGEST_WAIT / interval, 1, 1 << idle);
            return 0;
        }
        source = sources.get(sourceAt++);
        source.inTurn(turn);
        groupAt = 0;
        startGroup();
        return look(source);
    }

    /** Reads what the source has. */
    private int look(FlowEnd<H, R> end) {
        stock.clear();
        places = 0;
        try {
            H from = end.handler();
            Set<R> found = new LinkedHashSet<>();
            if (from != null) places = cargo.stock(from, found);
            for (R what : found) {
                if (!end.filter.test(what)) continue;
                Integer id = ids.putIfAbsent(what, ids.size());
                stock.add(new FlowEnd.Good<>(what, id == null ? ids.size() - 1 : id));
            }
        } catch (RuntimeException | LinkageError | StackOverflowError problem) {
            stock.clear();
            Flow.broke(end, problem);
        }
        return PAIR + places / 4;
    }

    private void startGroup() {
        step = goodAt = 0;
        last = -1;
        secondRound = false;
        if (groupAt >= targets.size()) return;
        int size = targets.get(groupAt).size();
        start = cursors[groupAt] % size;
        before = source.given;
    }

    private int nextTarget() {
        if (cargo.limit(Math.max(source.node.tier(), fastest)) <= source.given || stock.isEmpty()) {
            endGroup();
            source = null;
            return 1;
        }
        if (groupAt >= targets.size()) {
            source = null;
            return 1;
        }
        List<FlowEnd<H, R>> group = targets.get(groupAt);
        if (step >= group.size()) {
            if (secondRound || last < 0 && cargo.allAmountsAlike()) {
                endGroup();
                groupAt++;
                startGroup();
            } else {
                secondRound = true;
                step = 0;
            }
            return 1;
        }
        int at = step++;
        FlowEnd<H, R> target = group.get((start + at) % group.size());
        target.inTurn(turn);
        // The faster of the two sets the speed, so that an upgrade in one of them is enough.
        int limit = cargo.limit(Math.max(source.node.tier(), target.node.tier())), left = limit - source.given;
        int offer = Math.min(secondRound ? left : Math.min(left, share(limit - before, group.size())), limit - target.taken);
        if (offer <= 0 || target.broken || !source.mayFill(target) || source.sameHost(target)) return 1;
        if (!wantsAny(target, offer)) return 1 + stock.size() / 4;
        work = PAIR;
        int amount = move(source, target, offer);
        if (amount > 0) {
            source.given += amount;
            target.taken += amount;
            moved += amount;
            movedAny = true;
            NodeSigns.moved(source, target);
            last = Math.max(last, at);
            goodAt = 0;
        }
        if (goodAt > 0) step = at; // the same one again, with the rest of the stock
        return work;
    }

    /** Of what a source may still give, for each of so many targets. */
    private int share(int left, int size) {
        return Math.max(Math.ceilDiv(left, size), cargo.smallestShare());
    }

    private boolean wantsAny(FlowEnd<H, R> target, int offer) {
        for (FlowEnd.Good<R> good : stock) if (target.wants(good, offer)) return true;
        return false;
    }

    /** The next source begins with the target after the last one that got something. If all had their chance, the first place moves on by one. */
    private void endGroup() {
        if (groupAt >= targets.size() || last < 0) return;
        int size = targets.get(groupAt).size();
        cursors[groupAt] = (start + (secondRound || last == size - 1 ? 1 : last + 1)) % size;
    }

    /** One transaction: what the target takes leaves the source, or nothing happens at all. */
    private int move(FlowEnd<H, R> from, FlowEnd<H, R> to, int offer) {
        @Nullable FlowEnd<H, R> asked = from;
        int done = 0, first = goodAt;
        goodAt = 0;
        try {
            H source = from.handler();
            if (source == null) {
                stock.clear();
                return 0;
            }
            asked = to;
            H target = to.handler();
            if (target == null || target == source) return 0;
            try (Transaction all = Transaction.openRoot()) {
                for (ListIterator<FlowEnd.Good<R>> each = stock.listIterator(Math.min(first, stock.size())); each.hasNext() && done < offer; ) {
                    if (work > LONGEST_PAIR) {
                        goodAt = each.nextIndex();
                        break;
                    }
                    FlowEnd.Good<R> good = each.next();
                    R what = good.what();
                    int amount = offer - done;
                    if (!to.wants(good, amount)) {
                        work++;
                        continue;
                    }
                    work += 4 + places / 8;
                    asked = from;
                    int there;
                    try (Transaction look = Transaction.open(all)) {
                        there = sane(cargo.extract(source, what, amount, look), amount);
                    }
                    if (there == 0) {
                        if (cargo.allAmountsAlike()) each.remove(); // used up, or not to be taken from this side
                        continue;
                    }
                    try (Transaction one = Transaction.open(all)) {
                        asked = to;
                        int taken = sane(cargo.insert(target, what, there, one), there);
                        if (taken < there) to.refuse(good, there);
                        if (taken == 0) continue;
                        asked = from;
                        if (sane(cargo.extract(source, what, taken, one), taken) != taken) continue; // gives only whole portions: undo
                        one.commit();
                        done += taken;
                    }
                }
                asked = null;
                if (done > 0) all.commit();
            }
            return done;
        } catch (RuntimeException | LinkageError | StackOverflowError problem) {
            if (asked != to) Flow.broke(from, problem);
            if (asked != from) Flow.broke(to, problem);
            stock.clear();
            return 0;
        }
    }

    private static int sane(int answer, int asked) {
        if (answer < 0 || answer > asked) throw new IllegalStateException("asked for " + asked + ", answered " + answer);
        return answer;
    }
}
