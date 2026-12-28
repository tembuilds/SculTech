package dev.scultech.gametest;

import dev.scultech.ModConfig;
import dev.scultech.form.Strain;
import dev.scultech.research.Boards;
import dev.scultech.research.Boards.Board;
import dev.scultech.research.Dish;
import dev.scultech.research.Law;
import dev.scultech.research.Research;
import dev.scultech.research.Researcher;
import dev.scultech.research.ResearcherBlock;
import dev.scultech.research.ResearcherBlockEntity;
import dev.scultech.research.ResearcherMenu;
import io.netty.buffer.Unpooled;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The rules of the dish, the bank of dishes, and the block that judges them. */
final class ResearchTests {
    private static final BlockPos AT = new BlockPos(4, 0, 4);
    private static final int MIDDLE = 24;

    static void add(Tests tests) {
        tests.test("research_every_dish_can_be_solved", 100, ResearchTests::bank);
        tests.test("research_rules_of_growth", 20, ResearchTests::growth);
        tests.test("research_laws", 20, ResearchTests::laws);
        tests.test("research_refuses_wrong_moves", 20, ResearchTests::moves);
        tests.test("research_from_vial_to_sample", 20, ResearchTests::whole);
        tests.test("research_progress_is_in_the_vial", 40, ResearchTests::progress);
        tests.test("research_two_players_one_dish", 20, ResearchTests::together);
        tests.test("research_hints", 20, ResearchTests::hints);
        tests.test("research_old_vials", 20, ResearchTests::old);
    }

    private static void bank(GameTestHelper helper) {
        for (Law law : Law.values()) {
            List<Board> boards = Boards.all().stream().filter(board -> board.dish().law() == law).toList();
            helper.assertTrue(boards.size() >= 64, law + " has only " + boards.size() + " dishes");
            Set<Dish> different = new HashSet<>();
            for (Board board : boards) for (int way = 0; way < 8; way++) {
                Dish dish = board.dish().turned(way);
                if (way == 0) helper.assertTrue(different.add(dish), "the same dish twice: " + dish);
                String solution = board.turned(way).solution();
                helper.assertTrue(dish.holds(solution) && Dish.cost(solution) <= dish.marrow(), "not allowed or too dear: " + dish + " " + solution);
                helper.assertTrue(dish.wrong(dish.pulse(solution)).isEmpty(), "no solution: " + dish + " " + solution);
                helper.assertFalse(dish.wrong(dish.pulse(Dish.BARE)).isEmpty(), "solved without doing anything: " + dish);
            }
        }
        helper.succeed();
    }

    /** A dish with the catalyst in the middle and what is said in pairs of cell and letter. */
    private static Dish dish(Law law, String numbers, Object... pairs) {
        StringBuilder cells = new StringBuilder(Dish.BARE);
        cells.setCharAt(MIDDLE, Dish.CATALYST);
        StringBuilder digits = new StringBuilder("0".repeat(Dish.CELLS));
        for (int i = 0; i < pairs.length; i += 2) {
            cells.setCharAt((Integer) pairs[i], (Character) pairs[i + 1]);
            digits.setCharAt((Integer) pairs[i], numbers.charAt(i / 2));
        }
        return new Dish(law, 20, 6, cells.toString(), digits.toString());
    }

    private static String layout(Object... pairs) {
        StringBuilder layout = new StringBuilder(Dish.BARE);
        for (int i = 0; i < pairs.length; i += 2) layout.setCharAt((Integer) pairs[i], (Character) pairs[i + 1]);
        return layout.toString();
    }

    private static void growth(GameTestHelper helper) {
        Dish open = dish(Law.TOGETHER, "");
        int[] beat = open.pulse(Dish.BARE).beat();
        for (int i = 0; i < Dish.CELLS; i++) helper.assertValueEqual(beat[i], Math.abs(i % 7 - 3) + Math.abs(i / 7 - 3), "beat of cell " + i);
        beat = open.pulse(layout(25, 'b', 23, 'c')).beat();
        helper.assertTrue(beat[25] == -1 && beat[26] == 4, "around the bone: " + beat[25] + ", " + beat[26]);
        helper.assertTrue(beat[23] == 2 && beat[22] == 3, "a beat later through the cyst: " + beat[23] + ", " + beat[22]);

        // Right of the catalyst a throat, then a hollow column, then flesh: sound crosses, flesh does not.
        Dish split = dish(Law.TOGETHER, "0000000", 5, '~', 12, '~', 19, '~', 26, '~', 33, '~', 40, '~', 47, '~');
        helper.assertValueEqual(split.pulse(Dish.BARE).beat()[27], -1, "nothing crosses a hollow");
        Dish.Pulse sent = split.pulse(layout(25, '>'));
        helper.assertTrue(sent.beat()[25] == 1 && sent.beat()[26] == -1 && sent.beat()[27] == 2 && sent.beat()[20] == 3, "the throat crosses it");
        helper.assertValueEqual(sent.from()[27], 25, "where it came from");
        helper.succeed();
    }

    private static void laws(GameTestHelper helper) {
        Dish claws = dish(Law.TOGETHER, "00", 26, 'm', 23, 'm');
        helper.assertValueEqual(claws.wrong(claws.pulse(Dish.BARE)).toString(), "{23}", "the early claw is wrong");
        helper.assertTrue(claws.wrong(claws.pulse(layout())).cardinality() == 1 && !claws.holds(layout(26, 'b')), "no organs on a claw");
        Dish prey = dish(Law.IN_ORDER, "120", 25, 'm', 22, 'm', 21, 'e');
        helper.assertTrue(prey.wrong(prey.pulse(Dish.BARE)).isEmpty(), "in order, and the ear comes last");
        Dish swapped = dish(Law.IN_ORDER, "210", 25, 'm', 22, 'm', 10, 'e');
        helper.assertValueEqual(swapped.wrong(swapped.pulse(Dish.BARE)).toString(), "{10, 25}", "the second too early, and an ear that heard");
        Dish bells = dish(Law.ON_THE_BEAT, "23", 25, 'm', 21, 'm');
        helper.assertValueEqual(bells.wrong(bells.pulse(Dish.BARE)).toString(), "{25}", "a bell rung too early");
        Dish broods = dish(Law.BROODS, "1122", 25, 'h', 27, 'm', 23, 'h', 21, 'm');
        helper.assertTrue(broods.wrong(broods.pulse(Dish.BARE)).isEmpty(), "each host reaches its own corpse");
        Dish strangers = dish(Law.BROODS, "1221", 25, 'h', 27, 'm', 23, 'h', 21, 'm');
        helper.assertValueEqual(strangers.wrong(strangers.pulse(Dish.BARE)).toString(), "{21, 27}", "corpses of the wrong host");
        // 25 is reached from the left, 30 from the right and from above at once.
        Dish anchors = dish(Law.ANCHORS, "3", 25, 'm');
        helper.assertTrue(anchors.wrong(anchors.pulse(Dish.BARE)).isEmpty(), "an anchor reached from the side of its arrow");
        Dish turned = dish(Law.ANCHORS, "1", 25, 'm');
        helper.assertValueEqual(turned.wrong(turned.pulse(Dish.BARE)).toString(), "{25}", "an anchor reached from behind");
        Dish both = dish(Law.ANCHORS, "0", 30, 'm');
        helper.assertValueEqual(both.wrong(both.pulse(Dish.BARE)).toString(), "{30}", "an anchor reached from two sides at once");
        helper.assertTrue(both.wrong(both.pulse(layout(31, 'b'))).isEmpty(), "and only from above");
        helper.succeed();
    }

    // ---- the block

    private static ResearcherBlockEntity place(GameTestHelper helper) {
        helper.setBlock(AT, Researcher.BLOCK.get());
        return helper.getBlockEntity(AT, ResearcherBlockEntity.class);
    }

    private static ItemStack vial() {
        return new ItemStack(Researcher.GENE_VIAL.get());
    }

    private static ItemStack vial(Strain strain, boolean solved) {
        Board board = board(strain);
        ItemStack vial = vial();
        vial.set(Researcher.RESEARCH, new Research(strain, board.dish(), solved ? board.solution() : Dish.BARE, Dish.BARE));
        return vial;
    }

    private static Board board(Strain strain) {
        return Boards.all().stream().filter(b -> b.dish().law() == Law.of(strain)).findFirst().orElseThrow();
    }

    /** Hints are paid once, never without need, stay, and lead to the solution. */
    private static void hints(GameTestHelper helper) {
        int price = ModConfig.SYNCED.researchHint.getAsInt();
        for (Strain strain : Strain.values()) {
            ResearcherBlockEntity researcher = place(helper);
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            ResearcherMenu menu = open(player, researcher);
            player.setExperienceLevels(100);
            helper.assertFalse(menu.clickMenuButton(player, ResearcherMenu.HINT), "no hint without a vial");
            researcher.insert(vial());
            helper.assertFalse(menu.clickMenuButton(player, ResearcherMenu.HINT), "nor before a strand is chosen");
            menu.clickMenuButton(player, ResearcherMenu.START + strain.ordinal());
            player.setExperienceLevels(price - 1);
            helper.assertFalse(menu.clickMenuButton(player, ResearcherMenu.HINT), "too poor");
            helper.assertTrue(player.experienceLevel == price - 1 && researcher.research().hints().equals(Dish.BARE), "and nothing taken or shown");
            player.setExperienceLevels(100);
            int steps = menu.hintsLeft();
            helper.assertTrue(steps > 0, "a dish needs steps");
            for (int i = 1; i <= steps; i++) {
                helper.assertTrue(menu.clickMenuButton(player, ResearcherMenu.HINT), "hint " + i);
                helper.assertValueEqual(player.experienceLevel, 100 - i * price, "levels after hint " + i);
                helper.assertValueEqual(Dish.BARE.length() - researcher.research().hints().replace(".", "").length(), Dish.BARE.length() - i, "steps shown");
                helper.assertValueEqual(menu.hintsLeft(), steps - i, "steps left");
            }
            helper.assertFalse(menu.clickMenuButton(player, ResearcherMenu.HINT), "nothing left");
            helper.assertValueEqual(player.experienceLevel, 100 - steps * price, "so nothing taken");
            String shown = researcher.research().hints();
            player.closeContainer();
            menu = open(player, researcher);
            helper.assertTrue(menu.research().hints().equals(shown), "still shown after opening it again");
            helper.assertTrue(menu.clickMenuButton(player, ResearcherMenu.CLEAR) == false && researcher.research().hints().equals(shown), "and after clearing");
            for (int cell = 0; cell < Dish.CELLS; cell++) if (Dish.organ(shown, cell) != Dish.NONE) researcher.place(cell, Dish.organ(shown, cell));
            helper.assertTrue(!Researcher.learned(player, strain) && researcher.research().solved(), "the steps shown solve it");
            helper.assertTrue(menu.clickMenuButton(player, ResearcherMenu.PULSE) && Researcher.learned(player, strain), "researched");
            researcher.vial().setCount(0);
            Tests.remove(player);
        }
        // Solved without help: nothing to sell.
        ResearcherBlockEntity researcher = place(helper);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        player.setExperienceLevels(50);
        researcher.insert(vial(Strain.REAVER, true));
        helper.assertTrue(!open(player, researcher).clickMenuButton(player, ResearcherMenu.HINT) && player.experienceLevel == 50, "no charge on a solved dish");
        Tests.remove(player);
        helper.succeed();
    }

    /** A vial from the version with two dishes and harder ones. */
    private static void old(GameTestHelper helper) {
        ResearcherBlockEntity researcher = place(helper);
        ItemStack vial = vial();
        Dish hard = dish(Law.IN_ORDER, "120", 25, 'm', 22, 'm', 21, 'e');
        var saved = Research.CODEC.encodeStart(NbtOps.INSTANCE, new Research(Strain.STALKER, hard, Dish.BARE, Dish.BARE)).getOrThrow();
        ((net.minecraft.nbt.CompoundTag) saved).putInt("stage", 1);
        vial.set(Researcher.RESEARCH, Research.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        helper.assertTrue(researcher.insert(vial), "goes in");
        Research now = researcher.research();
        helper.assertTrue(now.strain() == Strain.STALKER && !now.dish().equals(hard) && now.hintsLeft() > 0, "the same strand on one of today's dishes: " + now);
        helper.succeed();
    }

    private static void moves(GameTestHelper helper) {
        ResearcherBlockEntity researcher = place(helper);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        helper.assertFalse(researcher.start(Strain.REAVER) || researcher.pulse(player) || researcher.place(0, 1) || researcher.clear(), "nothing without a vial");
        helper.assertFalse(researcher.insert(new ItemStack(Items.GLASS_BOTTLE)), "no bottles");
        helper.assertTrue(researcher.insert(vial()) && researcher.start(Strain.STALKER), "begins");
        helper.assertFalse(researcher.start(Strain.REAVER), "the strand is chosen");
        Research begun = researcher.research();
        Dish dish = begun.dish();
        for (int cell = 0; cell < Dish.CELLS; cell++) {
            if (dish.cell(cell) != Dish.FLESH) helper.assertFalse(researcher.place(cell, Dish.BONE), "an organ on " + dish.cell(cell));
        }
        ResearcherMenu menu = open(player, researcher);
        for (int button : new int[] {-1, 4, 9, 14, 99, ResearcherMenu.PLACE + Dish.CELLS * ResearcherMenu.ORGANS, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
            helper.assertFalse(menu.clickMenuButton(player, button), "button " + button);
        }
        int cell = dish.cells().indexOf(Dish.FLESH);
        helper.assertFalse(researcher.place(cell, Dish.THROAT), "no throats on a dish of the stalker");
        helper.assertTrue(begun.equals(researcher.research()), "all that changed nothing");
        int placed = 0;
        for (int i = 0; i < Dish.CELLS; i++) if (researcher.place(i, Dish.BONE)) placed++;
        helper.assertValueEqual(placed, begun.marrow(), "bones that can be paid for");
        helper.assertValueEqual(researcher.research().left(), 0, "marrow left");
        helper.assertTrue(researcher.place(cell, Dish.NONE) && researcher.research().left() == 1, "taking one off gives it back");
        helper.assertTrue(researcher.clear() && researcher.research().equals(begun), "cleared");
        helper.assertFalse(researcher.pulse(player), "a bare dish is never solved");
        helper.assertTrue(researcher.research().equals(begun), "and a failed pulse costs nothing");
        Tests.remove(player);
        helper.succeed();
    }

    private static ResearcherMenu open(ServerPlayer player, ResearcherBlockEntity researcher) {
        player.openMenu(researcher);
        return (ResearcherMenu) player.containerMenu;
    }

    private static void whole(GameTestHelper helper) {
        for (Strain strain : Strain.values()) {
            ResearcherBlockEntity researcher = place(helper);
            ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
            helper.assertTrue(researcher.insert(vial(strain, true)), "vial in");
            helper.assertTrue(helper.getBlockState(AT).getValue(ResearcherBlock.LIT), "it glows");
            ResearcherMenu menu = open(player, researcher);
            helper.assertTrue(menu.clickMenuButton(player, ResearcherMenu.PULSE), strain + " is solved with one dish");
            helper.assertTrue(researcher.vial().is(Researcher.DNA_SAMPLE) && researcher.vial().get(Researcher.STRAND) == strain, "a sample: " + researcher.vial());
            helper.assertFalse(menu.clickMenuButton(player, ResearcherMenu.PULSE), "one is all there is");
            menu.quickMoveStack(player, 0);
            helper.assertTrue(researcher.vial().isEmpty() && !helper.getBlockState(AT).getValue(ResearcherBlock.LIT), "taken out");
            helper.assertValueEqual(player.getInventory().countItem(Researcher.DNA_SAMPLE.get()), 1, "samples");
            Tests.remove(player);
        }
        helper.succeed();
    }

    private static void progress(GameTestHelper helper) {
        ResearcherBlockEntity researcher = place(helper);
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Researcher.GENE_VIAL.get(), 3));
        BlockPos pos = helper.absolutePos(AT);
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        helper.assertTrue(player.getMainHandItem().getCount() == 2 && player.containerMenu instanceof ResearcherMenu, "one vial goes in by hand and the screen opens");
        player.containerMenu.clickMenuButton(player, ResearcherMenu.START + Strain.REAVER.ordinal());
        int cell = researcher.research().dish().cells().indexOf(Dish.FLESH);
        helper.assertTrue(player.containerMenu.clickMenuButton(player, ResearcherMenu.PLACE + cell * ResearcherMenu.ORGANS + Dish.BONE), "an organ through the menu");
        player.closeContainer();
        Research begun = researcher.research();
        helper.assertTrue(Dish.organ(begun.layout(), cell) == Dish.BONE, "still there with the screen closed");

        var registries = helper.getLevel().registryAccess();
        BlockEntity copy = BlockEntity.loadStatic(pos, researcher.getBlockState(), researcher.saveWithFullMetadata(registries), registries);
        helper.assertTrue(copy instanceof ResearcherBlockEntity loaded && begun.equals(loaded.research()), "same after loading");
        helper.assertTrue(begun.equals(Research.CODEC.parse(NbtOps.INSTANCE, Research.CODEC.encodeStart(NbtOps.INSTANCE, begun).getOrThrow()).getOrThrow()), "same after saving");
        var buffer = Unpooled.buffer();
        Research.STREAM_CODEC.encode(buffer, begun);
        helper.assertTrue(begun.equals(Research.STREAM_CODEC.decode(buffer)), "same on the other side");

        helper.getLevel().destroyBlock(pos, false);
        helper.runAfterDelay(5, () -> {
            List<ItemStack> dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3), entity -> entity.getItem().is(Researcher.GENE_VIAL)).stream()
                    .map(ItemEntity::getItem).toList();
            helper.assertTrue(dropped.size() == 1 && begun.equals(dropped.getFirst().get(Researcher.RESEARCH)), "the vial drops with its research: " + dropped);
            Tests.remove(player);
            helper.succeed();
        });
    }

    private static void together(GameTestHelper helper) {
        ResearcherBlockEntity researcher = place(helper);
        ServerPlayer clicker = Tests.player(helper, new BlockPos(6, 0, 2), "clicker");
        clicker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Researcher.GENE_VIAL.get(), 5));
        ResearcherMenu menu = open(clicker, researcher);
        menu.clicked(28 + clicker.getInventory().getSelectedSlot(), 0, ContainerInput.QUICK_MOVE, clicker);
        helper.assertTrue(researcher.vial().getCount() == 1 && clicker.getMainHandItem().getCount() == 4, "one goes in, the rest stays in the hand");
        menu.quickMoveStack(clicker, 0);
        Tests.remove(clicker);
        researcher.insert(vial(Strain.REAVER, true));
        ServerPlayer one = Tests.player(helper, new BlockPos(4, 0, 2), "one"), two = Tests.player(helper, new BlockPos(4, 0, 6), "two");
        ResearcherMenu first = open(one, researcher), second = open(two, researcher);
        helper.assertTrue(first.research().equals(second.research()), "both see the same dish");
        helper.assertTrue(first.clickMenuButton(one, ResearcherMenu.PULSE), "solved");
        helper.assertFalse(second.clickMenuButton(two, ResearcherMenu.PULSE), "not twice");
        first.quickMoveStack(one, 0);
        second.quickMoveStack(two, 0);
        int samples = one.getInventory().countItem(Researcher.DNA_SAMPLE.get()) + two.getInventory().countItem(Researcher.DNA_SAMPLE.get());
        helper.assertValueEqual(samples, 1, "samples from one vial");
        Tests.remove(one);
        Tests.remove(two);
        helper.succeed();
    }

    private ResearchTests() {}
}
