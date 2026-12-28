package dev.scultech.research;

import dev.scultech.SculTech;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.util.RandomSource;

/**
 * The bank of dishes, made and proven solvable by tools/research. Only the server reads it: a vial carries its own dish, so a bank that changes later
 * does not touch research that has begun, and no client ever sees a solution.
 */
public final class Boards {
    private static final String FILE = "/data/scultech/research/boards.txt";

    /** @param solution a layout that solves it for the least marrow */
    public record Board(Dish dish, String solution) {
        public Board turned(int way) {
            return new Board(dish.turned(way), Dish.turnedLayout(solution, way));
        }
    }

    private static final class Loaded {
        static final List<Board> ALL = load();
    }

    private static List<Board> load() {
        try (var in = Objects.requireNonNull(Boards.class.getResourceAsStream(FILE), FILE); var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return reader.lines().filter(line -> !line.isBlank()).map(line -> {
                String[] part = line.trim().split(" ");
                Dish dish = new Dish(Law.valueOf(part[0].toUpperCase(java.util.Locale.ROOT)), Integer.parseInt(part[1]), Integer.parseInt(part[2]), part[3], part[4]);
                return new Board(dish, part[5]);
            }).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static List<Board> all() {
        return Loaded.ALL;
    }

    /** Any dish of this law, laid down in any way. */
    static Dish pick(Law law, RandomSource random) {
        List<Board> fit = all().stream().filter(board -> board.dish.law() == law).toList();
        if (fit.isEmpty()) throw new IllegalStateException(SculTech.MODID + " has no dish for " + law);
        return fit.get(random.nextInt(fit.size())).dish.turned(random.nextInt(8));
    }

    /** The layout that solves this dish. Empty: it comes from an older bank. */
    static Optional<String> solution(Dish dish) {
        for (Board board : all()) {
            if (board.dish.law() != dish.law()) continue;
            for (int way = 0; way < 8; way++) if (board.dish.turned(way).equals(dish)) return Optional.of(Dish.turnedLayout(board.solution, way));
        }
        return Optional.empty();
    }

    private Boards() {}
}
