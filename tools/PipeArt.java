/** Item pipe, fluid pipe and flux conduit with their ends. The light in the conduit is painted by MachineArt. Run with: bash tools/pipe_art.sh */
public final class PipeArt {
    private static final String ASSETS = "src/main/resources/assets/scultech/";
    private static final int[] BRASS = {0x3E2C14, 0x5E4420, 0x80602C, 0xA07A3A, 0xBF9850, 0xDCC07E};
    private static final int[] TEAL = {0x0C3034, 0x124A4F, 0x1A666A, 0x258784, 0x3FA79D, 0x78D0C2};
    private static final int[] COPPER = MachineKit.Mat.COPPER.colours, IRON = MachineKit.Mat.IRON.colours, DARK = MachineKit.Mat.DARK.colours;

    public static void main(String[] args) throws Exception {
        CasedPipe.write("item_pipe", BRASS, IRON, false);
        CasedPipe.write("fluid_pipe", COPPER, TEAL, false);
        CasedPipe.write("flux_conduit", DARK, COPPER, true);
    }

    /** The block state file and the item of a pipe with the models _node, _x, _y, _z, one for each side (glowing pipes: each with _0, _1 and _2), _item, _in, _out and _off. */
    static void blockstate(String name, boolean glows) throws Exception {
        StringBuilder parts = new StringBuilder();
        String node = MachineArt.nodeCondition(), model = "\"scultech:block/" + name + "_";
        for (int flow = 0; flow < (glows ? 3 : 1); flow++) {
            String when = glows ? "\"flow\": \"" + flow + "\", " : "", end = (glows ? "_" + flow : "") + "\"}},\n";
            parts.append("    {\"when\": ").append(glows ? "{\"AND\": [{\"flow\": \"" + flow + "\"}, " + node + "]}" : node).append(", \"apply\": {\"model\": ").append(model).append("node").append(end);
            for (String[] line : new String[][] {{"x", "west", "east"}, {"y", "down", "up"}, {"z", "north", "south"}}) {
                parts.append("    {\"when\": {").append(when).append(MachineArt.exactly(line[1], line[2]).substring(2)).append("}, \"apply\": {\"model\": ").append(model).append(line[0]).append(end);
            }
            for (String side : MachineArt.SIDES) {
                parts.append("    {\"when\": {\"AND\": [{").append(when).append("\"").append(side).append("\": \"true\"}, ").append(node).append("]}, \"apply\": {\"model\": ").append(model).append(side).append(end);
            }
        }
        parts.append("    {\"apply\": {\"type\": \"scultech:pipe_ends\", \"in\": ").append(model).append("in\", \"out\": ").append(model).append("out\", \"off\": ").append(model).append("off\"}}\n");
        MachineKit.write(ASSETS + "blockstates/" + name + ".json", "{\n  \"multipart\": [\n" + parts + "  ]\n}\n");
        MachineKit.write(ASSETS + "models/item/" + name + ".json", "{\n  \"parent\": \"scultech:block/" + name + "_item\",\n  \"display\": {\n"
                + "    \"gui\": {\"rotation\": [30, 225, 0], \"translation\": [0, 0, 0], \"scale\": [0.85, 0.85, 0.85]}\n  }\n}\n");
        MachineArt.item(name, "item/" + name);
    }
}
