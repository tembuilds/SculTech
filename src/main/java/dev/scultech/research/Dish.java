package dev.scultech.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One dish of the research puzzle and all its rules. Growth leaves the catalyst and takes one cell per beat in four directions; organs shape it.
 * Pure and without chance: the server judges with it, the client only draws with it.
 *
 * @param marrow  what the organs may cost together
 * @param organs  the highest organ that may be used: {@link #BONE}, {@link #CYST} or {@link #THROAT} + 3
 * @param cells   {@link #SIZE} rows of {@link #SIZE} letters, see {@link #KINDS}
 * @param numbers one digit in base 36 for each cell: order of the prey, beat of a bell, brood of a host or corpse, the side an anchor must be reached from: 0 up, 1 right, 2 down, 3 left
 */
public record Dish(Law law, int marrow, int organs, String cells, String numbers) {
    public static final int SIZE = 7, CELLS = SIZE * SIZE;

    public static final char FLESH = '.', STONE = '#', CATALYST = '@', HOLLOW = '~', EAR = 'e', MARK = 'm', HOST = 'h';
    private static final String KINDS = "" + FLESH + STONE + CATALYST + HOLLOW + EAR + MARK + HOST;

    /** Organs by number, as they are written in a layout. A throat faces up, right, down or left. */
    public static final String ORGANS = ".bc^>v<";
    public static final int NONE = 0, BONE = 1, CYST = 2, THROAT = 3;
    public static final String BARE = ".".repeat(CELLS);
    private static final int[] DX = {0, 1, 0, -1}, DY = {-1, 0, 1, 0};

    /** Owner of a cell that two broods reached on the same beat: it belongs to nobody and spreads no further. Also of an anchor reached from two sides. */
    public static final int SCAR = -1;

    public static final Codec<Dish> CODEC = RecordCodecBuilder.<Raw>create(i -> i.group(
            Law.CODEC.fieldOf("law").forGetter(Raw::law),
            Codec.intRange(0, 99).fieldOf("marrow").forGetter(Raw::marrow),
            Codec.INT.fieldOf("organs").forGetter(Raw::organs),
            Codec.STRING.fieldOf("cells").forGetter(Raw::cells),
            Codec.STRING.fieldOf("numbers").forGetter(Raw::numbers)
    ).apply(i, Raw::new)).comapFlatMap(Raw::checked, dish -> new Raw(dish.law, dish.marrow, dish.organs, dish.cells, dish.numbers));

    public static final StreamCodec<ByteBuf, Dish> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Law.values()[Math.floorMod(i, Law.values().length)], Law::ordinal), Dish::law,
            ByteBufCodecs.VAR_INT, Dish::marrow,
            ByteBufCodecs.VAR_INT, Dish::organs,
            ByteBufCodecs.stringUtf8(CELLS), Dish::cells,
            ByteBufCodecs.stringUtf8(CELLS), Dish::numbers,
            Dish::new);

    /** As it is written in a file, before anybody has looked at it. */
    private record Raw(Law law, int marrow, int organs, String cells, String numbers) {
        DataResult<Dish> checked() {
            try {
                return DataResult.success(new Dish(law, marrow, organs, cells, numbers));
            } catch (IllegalArgumentException e) {
                return DataResult.error(e::getMessage);
            }
        }
    }

    public Dish {
        if (cells.length() != CELLS || cells.chars().anyMatch(c -> KINDS.indexOf(c) < 0) || cells.chars().filter(c -> c == CATALYST).count() != 1) {
            throw new IllegalArgumentException("not a dish: " + cells);
        }
        if (numbers.length() != CELLS || numbers.chars().anyMatch(c -> Character.digit(c, 36) < 0)) throw new IllegalArgumentException("not the numbers of a dish: " + numbers);
        if (organs < BONE || organs >= ORGANS.length()) throw new IllegalArgumentException("no such organ: " + organs);
    }

    public char cell(int at) {
        return cells.charAt(at);
    }

    public int number(int at) {
        return Character.digit(numbers.charAt(at), 36);
    }

    public static int organ(String layout, int at) {
        return ORGANS.indexOf(layout.charAt(at));
    }

    public static int cost(int organ) {
        return Math.min(organ, THROAT);
    }

    public static int cost(String layout) {
        int sum = 0;
        for (int i = 0; i < layout.length(); i++) sum += cost(organ(layout, i));
        return sum;
    }

    /** Only organs, and only on flesh. */
    public boolean holds(String layout) {
        if (layout.length() != CELLS) return false;
        for (int i = 0; i < CELLS; i++) {
            int organ = organ(layout, i);
            if (organ < 0 || organ > organs || organ != NONE && cell(i) != FLESH) return false;
        }
        return true;
    }

    /** One of eight ways to lay the same dish down: four turns, each also mirrored. Growth has no favourite direction, so all are equally hard. */
    public Dish turned(int way) {
        String moved = turned(numbers, way);
        if (law == Law.ANCHORS) {
            StringBuilder arrows = new StringBuilder(moved);
            for (int i = 0; i < CELLS; i++) arrows.setCharAt(i, (char) ('0' + turnedWay(moved.charAt(i) - '0' & 3, way)));
            // Only arrows turn: everything else stays 0.
            String kinds = turned(cells, way);
            for (int i = 0; i < CELLS; i++) if (kinds.charAt(i) != MARK) arrows.setCharAt(i, '0');
            moved = arrows.toString();
        }
        return new Dish(law, marrow, organs, turned(cells, way), moved);
    }

    private static String turned(String from, int way) {
        StringBuilder to = new StringBuilder(CELLS);
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
            int fromX = (way & 1) == 0 ? x : SIZE - 1 - x, fromY = (way & 2) == 0 ? y : SIZE - 1 - y;
            to.append(from.charAt((way & 4) == 0 ? fromY * SIZE + fromX : fromX * SIZE + fromY));
        }
        return to.toString();
    }

    /** The layout that belongs to the dish turned that way: throats turn with it. */
    static String turnedLayout(String layout, int way) {
        String moved = turned(layout, way);
        StringBuilder to = new StringBuilder(CELLS);
        for (int i = 0; i < CELLS; i++) {
            int organ = organ(moved, i);
            to.append(ORGANS.charAt(organ >= THROAT ? THROAT + turnedWay(organ - THROAT, way) : organ));
        }
        return to.toString();
    }

    /** Where up, right, down or left points to after {@link #turned}. */
    private static int turnedWay(int direction, int way) {
        int x = DX[direction], y = DY[direction];
        // The way back of what turned() does to a cell: first the swap, then the flips.
        if ((way & 4) != 0) {
            int swap = x;
            x = y;
            y = swap;
        }
        if ((way & 1) != 0) x = -x;
        if ((way & 2) != 0) y = -y;
        for (int d = 0; d < 4; d++) if (DX[d] == x && DY[d] == y) return d;
        throw new IllegalStateException();
    }

    /** The side of a cell that growth from another one in the same row or column comes in at. */
    private static int side(int cell, int from) {
        int x = Integer.signum(from % SIZE - cell % SIZE), y = Integer.signum(from / SIZE - cell / SIZE);
        for (int d = 0; d < 4; d++) if (DX[d] == x && DY[d] == y) return d;
        throw new IllegalStateException();
    }

    // ---- the pulse

    /**
     * What one pulse did, for each cell.
     *
     * @param beat  when it was reached, -1 = never
     * @param owner whose growth it is: 0 = the catalyst's, otherwise the number of a host, or {@link #SCAR}
     * @param from  the cell the growth came from, -1 = none
     */
    public record Pulse(int[] beat, int[] owner, int[] from) {
        public int last() {
            return Arrays.stream(beat).max().orElse(0);
        }
    }

    private record Arrival(int cell, int owner, int from) {}

    /** Runs to its end. All arrivals of one beat count at the same time, so no direction comes first. */
    public Pulse pulse(String layout) {
        int[] beat = new int[CELLS], owner = new int[CELLS], from = new int[CELLS];
        Arrays.fill(beat, -1);
        Arrays.fill(from, -1);
        List<List<Arrival>> beats = new ArrayList<>();
        int start = cells.indexOf(CATALYST);
        beat[start] = 0;
        reach(layout, beat, start, 0, 0, beats);
        for (int now = 1; now < beats.size(); now++) {
            List<Integer> fresh = new ArrayList<>();
            for (Arrival arrival : beats.get(now)) {
                int cell = arrival.cell;
                if (beat[cell] < 0) {
                    beat[cell] = now;
                    owner[cell] = arrival.owner;
                    from[cell] = arrival.from;
                    fresh.add(cell);
                } else if (beat[cell] == now && (owner[cell] != arrival.owner || law == Law.ANCHORS && cell(cell) == MARK && side(cell, from[cell]) != side(cell, arrival.from))) {
                    owner[cell] = SCAR;
                }
            }
            for (int cell : fresh) {
                if (cell(cell) == HOST) owner[cell] = number(cell); // wakes, whoever touched it
                if (owner[cell] != SCAR && cell(cell) != MARK && cell(cell) != EAR) reach(layout, beat, cell, owner[cell], now, beats);
            }
        }
        return new Pulse(beat, owner, from);
    }

    /** A cell that was just reached reaches out: to its four neighbours, or as a throat along one line. */
    private void reach(String layout, int[] beat, int cell, int owner, int now, List<List<Arrival>> beats) {
        int x = cell % SIZE, y = cell / SIZE, organ = organ(layout, cell);
        if (organ < THROAT) {
            for (int way = 0; way < 4; way++) {
                int to = at(x + DX[way], y + DY[way]);
                if (to >= 0 && cell(to) != HOLLOW && open(layout, to)) arrive(layout, beat, new Arrival(to, owner, cell), now, beats);
            }
            return;
        }
        int way = organ - THROAT;
        for (int to = at(x += DX[way], y += DY[way]); to >= 0; to = at(x += DX[way], y += DY[way])) {
            if (cell(to) == HOLLOW) continue; // sound crosses it, flesh does not
            if (!open(layout, to)) return;
            arrive(layout, beat, new Arrival(to, owner, cell), now, beats);
            if (cell(to) != FLESH || organ(layout, to) >= THROAT) return;
        }
    }

    private static int at(int x, int y) {
        return x < 0 || y < 0 || x >= SIZE || y >= SIZE ? -1 : y * SIZE + x;
    }

    private boolean open(String layout, int cell) {
        return cell(cell) != STONE && cell(cell) != CATALYST && organ(layout, cell) != BONE;
    }

    private static void arrive(String layout, int[] beat, Arrival arrival, int now, List<List<Arrival>> beats) {
        if (beat[arrival.cell] >= 0) return;
        int when = now + (organ(layout, arrival.cell) == CYST ? 2 : 1);
        while (beats.size() <= when) beats.add(new ArrayList<>());
        beats.get(when).add(arrival);
    }

    // ---- the law

    /** The marks, ears and hosts that broke the law. None: solved. */
    public BitSet wrong(Pulse pulse) {
        BitSet wrong = new BitSet(CELLS);
        int[] beat = pulse.beat;
        switch (law) {
            case TOGETHER -> {
                int last = 0;
                for (int i = 0; i < CELLS; i++) if (cell(i) == MARK) last = Math.max(last, beat[i]);
                for (int i = 0; i < CELLS; i++) if (cell(i) == MARK && beat[i] != last) wrong.set(i);
            }
            case IN_ORDER -> {
                int latest = 0;
                for (int number = 1; number < 36; number++) for (int i = 0; i < CELLS; i++) {
                    if (cell(i) != MARK || number(i) != number) continue;
                    if (beat[i] <= latest) wrong.set(i);
                    latest = beat[i] < 0 ? Integer.MAX_VALUE : Math.max(latest, beat[i]);
                }
                for (int i = 0; i < CELLS; i++) if (cell(i) == EAR && beat[i] >= 0 && beat[i] <= latest) wrong.set(i);
            }
            case ON_THE_BEAT -> {
                for (int i = 0; i < CELLS; i++) if (cell(i) == MARK && beat[i] != number(i)) wrong.set(i);
            }
            case BROODS -> {
                for (int i = 0; i < CELLS; i++) if ((cell(i) == MARK || cell(i) == HOST) && (beat[i] < 0 || pulse.owner[i] != number(i))) wrong.set(i);
            }
            case ANCHORS -> {
                for (int i = 0; i < CELLS; i++) if (cell(i) == MARK && (beat[i] < 0 || pulse.owner[i] == SCAR || side(i, pulse.from[i]) != number(i))) wrong.set(i);
            }
        }
        return wrong;
    }
}
