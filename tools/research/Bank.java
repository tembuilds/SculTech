
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Packs the dishes that Measure found into the file the mod reads. Laws that were not measured keep the dishes they have there. Not part of the mod. From this folder:
 * java Measure.java 64 8, then java Bank.java out ../../src/main/resources/data/scultech/research/boards.txt
 */
public class Bank {
    /** Names of the laws in the mod, and the letters of dev.scultech.research.Dish. */
    static final String[][] LAWS = {{"REAVER", "together"}, {"STALKER", "in_order"}, {"SONIC", "on_the_beat"}, {"INFESTATION", "broods"}, {"GRAPPLER", "anchors"}};
    static final String CELLS = ".#@~emh", ORGANS = ".bc^>v<";

    public static void main(String[] args) throws Exception {
        List<String> lines = new ArrayList<>();
        for (String[] law : LAWS) {
            if (Files.notExists(Path.of(args[0], law[0] + ".tsv"))) {
                Files.readAllLines(Path.of(args[1])).stream().filter(line -> line.startsWith(law[1] + " ")).forEach(lines::add);
                continue;
            }
            for (String line : Files.readAllLines(Path.of(args[0], law[0] + ".tsv"))) {
                String[] part = line.split("\t");
                lines.add(law[1] + " " + part[2] + " " + part[3] + " " + letters(part[8], CELLS) + " " + letters(part[9], "0123456789abcdefghijklmnopqrstuvwxyz") + " " + letters(part[10], ORGANS));
            }
        }
        Files.write(Path.of(args[1]), lines);
        System.out.println(lines.size() + " dishes");
    }

    static String letters(String numbers, String alphabet) {
        StringBuilder out = new StringBuilder();
        for (String number : numbers.split(",")) out.append(alphabet.charAt(Integer.parseInt(number.trim())));
        return out.toString();
    }
}
