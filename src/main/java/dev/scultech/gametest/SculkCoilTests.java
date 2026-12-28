package dev.scultech.gametest;

import dev.scultech.ModConfig;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.SuitData;
import dev.scultech.form.Wardrobe;
import dev.scultech.gantry.Gantry;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeMenus;
import dev.scultech.logistics.Nodes;
import dev.scultech.logistics.SculkCoil;
import dev.scultech.logistics.SculkCoilBlock;
import dev.scultech.logistics.SculkCoilBlockEntity;
import dev.scultech.logistics.SculkCoilMenu;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** The coil: who gets what, what the source loses for it, and what the block shows. The players are ones that nobody ticks, so a suit uses nothing. */
final class SculkCoilTests {
    private static final BlockPos COIL = new BlockPos(4, 0, 4), SOURCE = new BlockPos(0, 0, 0);
    private static final int FULL = FormType.RIVET.capacity;

    static void add(Tests tests) {
        tests.test("coil_states", 300, SculkCoilTests::states);
        tests.test("coil_shares", 200, SculkCoilTests::shares);
        tests.test("coil_leftovers", 200, SculkCoilTests::leftovers);
        tests.test("coil_suit_first", 200, SculkCoilTests::suitFirst);
        tests.test("coil_rate", 200, SculkCoilTests::rate);
        tests.test("coil_only_from_nodes", 100, SculkCoilTests::onlyFromNodes);
        tests.test("coil_menu_connects", 200, SculkCoilTests::connects);
        tests.test("coil_menu_requests", 40, SculkCoilTests::requests);
        tests.test("coil_upgrade_slots", 40, SculkCoilTests::upgradeSlots);
        tests.test("coil_old_upgrades", 40, SculkCoilTests::oldUpgrades);
        tests.alone("coil_reach", 200, SculkCoilTests::reach);
        tests.alone("coil_far_away_alone", 1_200, SculkCoilTests::farAway);
    }

    /** A coil, a store with this much, and a node on each. */
    private static SimpleEnergyHandler build(GameTestHelper helper, int stored) {
        helper.setBlock(COIL, SculkCoil.BLOCK.get());
        SimpleEnergyHandler store = new SimpleEnergyHandler(10_000_000, 10_000_000, 10_000_000, stored);
        FlowRateTests.STORES.put(helper.absolutePos(SOURCE), store);
        helper.setBlock(SOURCE, Blocks.CHISELED_DEEPSLATE);
        UUID owner = UUID.randomUUID();
        node(helper, COIL, SculkCoil.BLOCK.get(), owner);
        node(helper, SOURCE, Blocks.CHISELED_DEEPSLATE, owner);
        int channel = Networks.of(helper.getLevel().getServer()).addChannel(Networks.of(helper.getLevel().getServer()).get(owner), "coil", DyeColor.CYAN, Kind.ENERGY).id();
        link(helper, COIL, channel, Mode.INSERT);
        link(helper, SOURCE, channel, Mode.EXTRACT);
        return store;
    }

    private static void node(GameTestHelper helper, BlockPos at, Block host, UUID owner) {
        Nodes.put(helper.getLevel(), new Node(helper.absolutePos(at), Direction.UP, host, DyeColor.CYAN, owner, Map.of()));
    }

    private static void link(GameTestHelper helper, BlockPos at, int channel, Mode mode) {
        Nodes.put(helper.getLevel(), Nodes.at(helper.getLevel(), helper.absolutePos(at), Direction.UP).withLink(channel, Link.OFF.withMode(mode)));
    }

    private static ItemStack suit(int energy) {
        ItemStack suit = new ItemStack(Gantry.RIVET_SUIT.get());
        suit.set(ModComponents.SUIT, SuitData.whole(FormType.RIVET).withEnergy(energy));
        return suit;
    }

    /** With a suit on the back. */
    private static ServerPlayer player(GameTestHelper helper, BlockPos at, String name, int energy) {
        ServerPlayer player = Tests.player(helper, at, name);
        ModAttachments.setWardrobe(player, new Wardrobe(suit(energy), List.of()));
        ModAttachments.setForm(player, FormState.NONE.withSuit(suit(energy), true));
        return player;
    }

    private static int packed(ServerPlayer player) {
        return Gantry.data(ModAttachments.wardrobe(player).suit()).energy();
    }

    private static SculkCoil.State state(GameTestHelper helper) {
        return helper.getLevel().getBlockState(helper.absolutePos(COIL)).getValue(SculkCoilBlock.STATE);
    }

    private static void check(GameTestHelper helper, boolean right, String what) {
        helper.assertTrue(right, what);
    }

    private static void states(GameTestHelper helper) {
        SimpleEnergyHandler store = build(helper, 0);
        ServerPlayer[] player = {null};
        helper.runAfterDelay(20, () -> {
            check(helper, state(helper) == SculkCoil.State.DISCONNECTED, "an empty network is no connection: " + state(helper));
            store.set(5_000_000);
        });
        helper.runAfterDelay(75, () -> {
            check(helper, state(helper) == SculkCoil.State.IDLE, "energy, but nobody there: " + state(helper));
            check(helper, store.getAmountAsInt() == 5_000_000, "nothing is drawn for nobody");
            player[0] = player(helper, COIL.east(2), "coil_states", 0);
        });
        helper.runAfterDelay(130, () -> check(helper, state(helper) == SculkCoil.State.ACTIVE, "charging: " + state(helper)));
        helper.runAfterDelay(240, () -> {
            check(helper, packed(player[0]) == FULL, "full: " + packed(player[0]));
            check(helper, store.getAmountAsInt() == 5_000_000 - FULL, "the store lost exactly what the suit got: " + store.getAmountAsInt());
            check(helper, state(helper) == SculkCoil.State.IDLE, "full, so it rests: " + state(helper));
            Nodes.remove(helper.getLevel(), helper.absolutePos(COIL), Direction.UP);
        });
        helper.runAfterDelay(250, () -> {
            check(helper, state(helper) == SculkCoil.State.DISCONNECTED, "the node is gone: " + state(helper));
            Tests.remove(player[0]);
            helper.succeed();
        });
    }

    /** Less than they want: the same for each, worn or folded up. Who is too far away gets nothing. */
    private static void shares(GameTestHelper helper) {
        SimpleEnergyHandler store = build(helper, 9_000);
        ServerPlayer first = player(helper, COIL.east(2), "coil_a", 0), second = player(helper, COIL.west(2), "coil_b", 100), worn = player(helper, COIL.south(2), "coil_c", 0);
        ModAttachments.setForm(worn, FormState.NONE.withSuit(suit(0), false).withWorn(java.util.Optional.of(FormType.RIVET)));
        ModAttachments.setVitals(worn, ModAttachments.vitals(worn).withEnergy(0));
        ServerPlayer far = player(helper, COIL, "coil_far", 0);
        far.setPos(far.position().add(0, ModConfig.SYNCED.coilRange.get() + 3, 0));
        helper.runAfterDelay(100, () -> {
            check(helper, packed(first) == 3_000 && packed(second) == 3_100 && ModAttachments.vitals(worn).energy() == 3_000,
                    "3,000 each: " + packed(first) + ", " + (packed(second) - 100) + ", " + ModAttachments.vitals(worn).energy());
            check(helper, packed(far) == 0, "too far away: " + packed(far));
            check(helper, store.getAmountAsInt() == 0, "all of it: " + store.getAmountAsInt());
            for (ServerPlayer player : new ServerPlayer[] {first, second, worn, far}) Tests.remove(player);
            helper.succeed();
        });
    }

    /** What the nearly full one cannot take goes to the other. */
    private static void leftovers(GameTestHelper helper) {
        SimpleEnergyHandler store = build(helper, 9_000);
        ServerPlayer nearly = player(helper, COIL.east(2), "coil_d", FULL - 500), empty = player(helper, COIL.west(2), "coil_e", 0);
        helper.runAfterDelay(100, () -> {
            check(helper, packed(nearly) == FULL && packed(empty) == 8_500 && store.getAmountAsInt() == 0, packed(nearly) + ", " + packed(empty) + ", left " + store.getAmountAsInt());
            Tests.remove(nearly);
            Tests.remove(empty);
            helper.succeed();
        });
    }

    /** Then the items in the bag, also in the hand. */
    private static void suitFirst(GameTestHelper helper) {
        SimpleEnergyHandler store = build(helper, 7_000);
        ServerPlayer player = player(helper, COIL.east(2), "coil_f", FULL - 5_000);
        player.getInventory().setItem(3, suit(0));
        helper.runAfterDelay(100, () -> {
            int bag = Gantry.data(player.getInventory().getItem(3)).energy();
            check(helper, packed(player) == FULL && bag == 2_000 && store.getAmountAsInt() == 0, packed(player) + ", bag " + bag + ", left " + store.getAmountAsInt());
            Tests.remove(player);
            helper.succeed();
        });
    }

    private static void rate(GameTestHelper helper) {
        SimpleEnergyHandler store = build(helper, 5_000_000);
        ServerPlayer player = player(helper, COIL.east(2), "coil_g", 0);
        int[] then = {0};
        helper.runAfterDelay(30, () -> then[0] = packed(player));
        helper.runAfterDelay(80, () -> {
            int perTick = (packed(player) - then[0]) / 50, wanted = ModConfig.SYNCED.coilRate.get();
            check(helper, perTick == wanted, perTick + " FE per tick, should be " + wanted);
            check(helper, store.getAmountAsInt() == 5_000_000 - packed(player), "nothing lost, nothing made");
            Tests.remove(player);
            helper.succeed();
        });
    }

    private static void onlyFromNodes(GameTestHelper helper) {
        helper.setBlock(COIL, SculkCoil.BLOCK.get());
        ServerPlayer player = player(helper, COIL.east(2), "coil_h", 0);
        EnergyHandler coil = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(COIL), Direction.NORTH);
        try (Transaction all = Transaction.openRoot()) {
            check(helper, coil.insert(1_000, all) == 0 && coil.extract(1_000, all) == 0, "no cable feeds it");
            all.commit();
        }
        check(helper, packed(player) == 0 && Nodes.accepts(helper.getLevel(), helper.absolutePos(COIL), Direction.UP), "but nodes fit on it");
        Tests.remove(player);
        helper.succeed();
    }

    /** One node, on the store. The coil is connected in its screen, and forgets nothing when it is saved. */
    private static void connects(GameTestHelper helper) {
        ServerPlayer player = player(helper, COIL.east(2), "coil_i", 0);
        Networks networks = Networks.of(helper.getLevel().getServer());
        int channel = networks.addChannel(networks.of(player), "coil", DyeColor.CYAN, Kind.ENERGY).id();
        SimpleEnergyHandler store = new SimpleEnergyHandler(10_000_000, 10_000_000, 10_000_000, 5_000_000);
        FlowRateTests.STORES.put(helper.absolutePos(SOURCE), store);
        helper.setBlock(SOURCE, Blocks.CHISELED_DEEPSLATE);
        node(helper, SOURCE, Blocks.CHISELED_DEEPSLATE, player.getUUID());
        link(helper, SOURCE, channel, Mode.EXTRACT);
        helper.setBlock(COIL, SculkCoil.BLOCK.get());
        SculkCoilMenu menu = open(helper, player);
        check(helper, menu.known().channels().size() == 1 && menu.known().joined() == -1 && !menu.known().linked(), "one channel, not connected: " + menu.known());
        check(helper, toggle(player, player.getUUID(), channel), "connects");
        helper.runAfterDelay(60, () -> {
            menu.broadcastChanges();
            check(helper, menu.known().joined() == 0 && menu.known().state() == SculkCoil.State.ACTIVE && menu.known().charged() == 1
                    && menu.known().rate() == ModConfig.SYNCED.coilRate.get(), "charging, and says so: " + menu.known());
            check(helper, packed(player) > 0 && store.getAmountAsInt() == 5_000_000 - packed(player), "the suit has what the store lost");
            // The block entity goes and comes back from what was saved, as with its chunk.
            BlockPos at = helper.absolutePos(COIL);
            var saved = helper.getLevel().getBlockEntity(at).saveWithFullMetadata(helper.getLevel().registryAccess());
            helper.getLevel().removeBlockEntity(at);
            helper.getLevel().setBlockEntity(BlockEntity.loadStatic(at, helper.getLevel().getBlockState(at), saved, helper.getLevel().registryAccess()));
        });
        int[] then = {0};
        helper.runAfterDelay(70, () -> then[0] = packed(player));
        helper.runAfterDelay(100, () -> {
            check(helper, state(helper) == SculkCoil.State.ACTIVE && packed(player) > then[0], "goes on after loading: " + state(helper));
            networks.removeChannel(networks.of(player), channel);
        });
        helper.runAfterDelay(110, () -> {
            check(helper, state(helper) == SculkCoil.State.DISCONNECTED, "the channel is deleted: " + state(helper));
            then[0] = packed(player);
            SculkCoilMenu again = open(helper, player);
            check(helper, again.known().channels().isEmpty() && !again.known().linked(), "gone from the screen: " + again.known());
        });
        helper.runAfterDelay(140, () -> {
            check(helper, packed(player) == then[0], "nothing comes any more");
            Tests.remove(player);
            helper.succeed();
        });
    }

    /** Strangers, other kinds, the second click. */
    private static void requests(GameTestHelper helper) {
        helper.setBlock(COIL, SculkCoil.BLOCK.get());
        ServerPlayer owner = player(helper, COIL.east(2), "coil_j", 0), stranger = player(helper, COIL.west(2), "coil_k", 0);
        Networks networks = Networks.of(helper.getLevel().getServer());
        int energy = networks.addChannel(networks.of(owner), "power", DyeColor.CYAN, Kind.ENERGY).id(), items = networks.addChannel(networks.of(owner), "items", DyeColor.RED, Kind.ITEM).id();
        SculkCoilMenu menu = open(helper, owner), theirs = open(helper, stranger);
        check(helper, menu.known().channels().size() == 1 && theirs.known().channels().isEmpty(), "only energy, only to those who may");
        check(helper, !toggle(owner, owner.getUUID(), items) && !toggle(owner, owner.getUUID(), -5) && !toggle(owner, UUID.randomUUID(), energy), "not an energy channel");
        check(helper, !toggle(stranger, owner.getUUID(), energy), "a stranger connects it to the network of somebody else");
        check(helper, toggle(owner, owner.getUUID(), energy) && !theirs.stillValid(stranger) && menu.stillValid(owner), "now it is the owner's, and closed to the stranger");
        PlayerTeam team = helper.getLevel().getScoreboard().addPlayerTeam("coil_team");
        helper.getLevel().getScoreboard().addPlayerToTeam(owner.getScoreboardName(), team);
        helper.getLevel().getScoreboard().addPlayerToTeam(stranger.getScoreboardName(), team);
        theirs = open(helper, stranger);
        check(helper, theirs.known().channels().size() == 1 && theirs.known().joined() == 0, "one team: " + theirs.known());
        check(helper, toggle(stranger, owner.getUUID(), energy), "a second click disconnects");
        var wire = io.netty.buffer.Unpooled.buffer();
        SculkCoilMenu.Update.CODEC.encode(wire, theirs.known());
        check(helper, SculkCoilMenu.Update.CODEC.decode(wire).equals(theirs.known()) && !wire.isReadable(), "the update survives the wire");
        SculkCoilMenu.Toggle wish = new SculkCoilMenu.Toggle(3, owner.getUUID(), energy);
        SculkCoilMenu.Toggle.CODEC.encode(wire, wish);
        check(helper, SculkCoilMenu.Toggle.CODEC.decode(wire).equals(wish) && !wire.isReadable(), "and so does the click");
        menu.broadcastChanges();
        check(helper, menu.known().joined() == -1 && !menu.known().linked(), "and the other screen hears of it: " + menu.known());
        helper.getLevel().getScoreboard().removePlayerTeam(team);
        Tests.remove(owner);
        Tests.remove(stranger);
        helper.succeed();
    }

    private static SculkCoilBlockEntity coil(GameTestHelper helper) {
        return (SculkCoilBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(COIL));
    }

    private static ItemStack infinite() {
        return new ItemStack(SculkCoil.INFINITE_RANGE_UPGRADE.get());
    }

    private static ItemStack dimensional() {
        return new ItemStack(SculkCoil.DIMENSIONAL_UPGRADE.get());
    }

    /** What the one slot takes, that either upgrade works by itself, and that nothing is lost or made. */
    private static void upgradeSlots(GameTestHelper helper) {
        helper.setBlock(COIL, SculkCoil.BLOCK.get());
        ServerPlayer player = player(helper, COIL.east(2), "coil_l", 0);
        SculkCoilMenu menu = open(helper, player);
        check(helper, menu.slots.size() == 37 && menu.slots.get(0).mayPlace(dimensional()) && menu.slots.get(0).mayPlace(infinite()) && !menu.slots.get(0).mayPlace(new ItemStack(Blocks.STONE)), "one slot for both upgrades");
        ItemStack two = dimensional();
        two.setCount(2);
        player.getInventory().setItem(9, two);
        player.getInventory().setItem(10, infinite());
        menu.quickMoveStack(player, 1);
        menu.broadcastChanges();
        check(helper, menu.upgraded() && player.getInventory().countItem(two.getItem()) == 1 && menu.known().reach() == SculkCoil.Reach.EVERYWHERE, "one goes in and works alone: " + menu.known());
        menu.quickMoveStack(player, 2);
        menu.broadcastChanges();
        check(helper, player.getInventory().countItem(SculkCoil.INFINITE_RANGE_UPGRADE.get()) == 1 && menu.known().reach() == SculkCoil.Reach.EVERYWHERE, "the slot is taken");
        var again = load(helper, save(helper));
        check(helper, SculkCoilMenu.of(again) == SculkCoil.Reach.EVERYWHERE, "saved and loaded");
        menu.quickMoveStack(player, 0);
        menu.broadcastChanges();
        check(helper, !menu.upgraded() && player.getInventory().countItem(two.getItem()) == 2 && menu.known().reach() == SculkCoil.Reach.NEAR, "taken out again");
        put(menu, 0, infinite());
        menu.broadcastChanges();
        check(helper, menu.known().reach() == SculkCoil.Reach.DIMENSION, "the other one: " + menu.known().reach());
        player.getInventory().clearContent();
        helper.getLevel().destroyBlock(helper.absolutePos(COIL), true);
        dropped(helper, 1, 0);
        Tests.remove(player);
        helper.succeed();
    }

    private static void dropped(GameTestHelper helper, int infinite, int dimensional) {
        helper.assertItemEntityCountIs(SculkCoil.INFINITE_RANGE_UPGRADE.get(), COIL, 3, infinite);
        helper.assertItemEntityCountIs(SculkCoil.DIMENSIONAL_UPGRADE.get(), COIL, 3, dimensional);
    }

    private static net.minecraft.nbt.CompoundTag save(GameTestHelper helper) {
        return coil(helper).saveWithFullMetadata(helper.getLevel().registryAccess());
    }

    private static SculkCoilBlockEntity load(GameTestHelper helper, net.minecraft.nbt.CompoundTag saved) {
        return (SculkCoilBlockEntity) BlockEntity.loadStatic(helper.absolutePos(COIL), helper.getBlockState(COIL), saved, helper.getLevel().registryAccess());
    }

    /** A coil as it was saved when it had two slots, the Dimensional Upgrade in the second. Null: empty. */
    private static void old(GameTestHelper helper, @org.jspecify.annotations.Nullable ItemStack first, @org.jspecify.annotations.Nullable ItemStack second) {
        helper.setBlock(COIL, Blocks.AIR);
        helper.setBlock(COIL, SculkCoil.BLOCK.get());
        var saved = save(helper);
        var items = new net.minecraft.nbt.ListTag();
        var ops = helper.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        if (first != null) items.add(net.minecraft.world.ItemStackWithSlot.CODEC.encodeStart(ops, new net.minecraft.world.ItemStackWithSlot(0, first)).getOrThrow());
        if (second != null) items.add(net.minecraft.world.ItemStackWithSlot.CODEC.encodeStart(ops, new net.minecraft.world.ItemStackWithSlot(1, second)).getOrThrow());
        var upgrades = new net.minecraft.nbt.CompoundTag();
        upgrades.put("Items", items);
        saved.put("upgrades", upgrades);
        helper.getLevel().setBlockEntity(load(helper, saved));
    }

    /** The stronger upgrade stays in an old coil, the other one goes to whoever opens it, and nothing is lost or made. */
    private static void oldUpgrades(GameTestHelper helper) {
        ServerPlayer player = player(helper, COIL.east(2), "coil_q", 0);
        old(helper, infinite(), dimensional());
        check(helper, SculkCoilMenu.of(coil(helper)) == SculkCoil.Reach.EVERYWHERE && SculkCoilMenu.of(load(helper, save(helper))) == SculkCoil.Reach.EVERYWHERE, "both: works everywhere, also after the next save");
        for (int i = 0; i < 2; i++) {
            open(helper, player);
            check(helper, player.getInventory().countItem(SculkCoil.INFINITE_RANGE_UPGRADE.get()) == 1 && player.getInventory().countItem(SculkCoil.DIMENSIONAL_UPGRADE.get()) == 0, "the other one comes back once");
            player.closeContainer();
        }
        player.getInventory().clearContent();
        old(helper, infinite(), null);
        check(helper, SculkCoilMenu.of(coil(helper)) == SculkCoil.Reach.DIMENSION, "only the first");
        old(helper, null, dimensional());
        check(helper, SculkCoilMenu.of(coil(helper)) == SculkCoil.Reach.EVERYWHERE, "only the second");
        open(helper, player);
        check(helper, player.getInventory().isEmpty(), "nothing to give back");
        player.closeContainer();
        old(helper, infinite(), dimensional());
        helper.killAllEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class); // from the ones that were taken away
        helper.getLevel().destroyBlock(helper.absolutePos(COIL), true);
        dropped(helper, 1, 1);
        Tests.remove(player);
        helper.succeed();
    }

    private static void put(SculkCoilMenu menu, int slot, ItemStack stack) {
        menu.slots.get(slot).set(stack);
    }

    /** Near, far away, and in the nether, as the upgrades come and go. */
    private static void reach(GameTestHelper helper) {
        build(helper, 9_000_000);
        ServerPlayer opener = player(helper, COIL.east(2), "coil_m", FULL), far = player(helper, COIL, "coil_n", 0), nether = player(helper, COIL, "coil_o", 0);
        far.setPos(far.position().add(5_000, 0, 0));
        var other = helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        check(helper, other != null, "this server has no nether");
        nether.teleportTo(other, 0, 100, 0, java.util.Set.of(), 0, 0, false);
        SculkCoilMenu menu = open(helper, opener);
        int[] then = {0, 0};
        helper.runAfterDelay(30, () -> {
            check(helper, packed(far) == 0 && packed(nether) == 0, "nobody far away without an upgrade");
            put(menu, 0, infinite());
        });
        helper.runAfterDelay(50, () -> {
            check(helper, packed(far) > 0 && packed(nether) == 0, "infinite: " + packed(far) + ", nether " + packed(nether));
            then[0] = packed(far);
            put(menu, 0, dimensional());
        });
        helper.runAfterDelay(75, () -> {
            check(helper, nether.level() == other && packed(nether) > 0 && packed(far) > then[0], "every dimension by itself: " + packed(nether) + ", far " + packed(far));
            then[0] = packed(far);
            then[1] = packed(nether);
            put(menu, 0, ItemStack.EMPTY);
        });
        helper.runAfterDelay(120, () -> {
            check(helper, packed(far) == then[0] && packed(nether) == then[1], "it stops at once: " + (packed(far) - then[0]) + ", " + (packed(nether) - then[1]));
            check(helper, state(helper) == SculkCoil.State.IDLE, "and rests: " + state(helper));
            for (ServerPlayer player : List.of(opener, far, nether)) Tests.remove(player);
            helper.succeed();
        });
    }

    /** Nobody within thousands of blocks: with an upgrade its chunk stays, with the setting off it does not. */
    private static void farAway(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos coil = helper.absolutePos(COIL).offset(4_000, 0, 0), source = coil.west(16);
        level.getChunk(coil);
        level.getChunk(source);
        level.setBlockAndUpdate(coil, SculkCoil.BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(source, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
        SimpleEnergyHandler store = new SimpleEnergyHandler(10_000_000, 10_000_000, 10_000_000, 9_000_000);
        FlowRateTests.STORES.put(source, store);
        UUID owner = UUID.randomUUID();
        Networks networks = Networks.of(level.getServer());
        Node node = new Node(source, Direction.UP, Blocks.CHISELED_DEEPSLATE, DyeColor.CYAN, owner, Map.of());
        Nodes.put(level, node);
        int channel = networks.addChannel(networks.get(owner), "far", DyeColor.CYAN, Kind.ENERGY).id();
        Nodes.put(level, node.withLink(channel, Link.OFF.withMode(Mode.EXTRACT)));
        SculkCoilMenu.upgrade((SculkCoilBlockEntity) level.getBlockEntity(coil), infinite());
        SculkCoilMenu.join((SculkCoilBlockEntity) level.getBlockEntity(coil), owner, channel);
        ServerPlayer player = player(helper, COIL, "coil_p", 0);
        helper.runAfterDelay(400, () -> {
            check(helper, level.shouldTickBlocksAt(coil), "its chunk was unloaded");
            check(helper, packed(player) == FULL && store.getAmountAsInt() == 9_000_000 - FULL, "it charges all the time: " + packed(player));
            ModConfig.SYNCED.coilLoadsChunk.set(false);
        });
        boolean[] gone = {false};
        for (int tick = 420; tick < 1_200; tick += 20) helper.runAfterDelay(tick, () -> {
            if (gone[0] || level.getChunkSource().getChunkNow(coil.getX() >> 4, coil.getZ() >> 4) != null) return;
            gone[0] = true;
            ModConfig.SYNCED.coilLoadsChunk.set(true);
            Tests.remove(player);
            helper.succeed();
        });
    }

    private static SculkCoilMenu open(GameTestHelper helper, ServerPlayer player) {
        NodeMenus.open(player, (SculkCoilBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(COIL)));
        return (SculkCoilMenu) player.containerMenu;
    }

    private static boolean toggle(ServerPlayer player, UUID owner, int channel) {
        return SculkCoilMenu.handle(player, new SculkCoilMenu.Toggle(player.containerMenu.containerId, owner, channel));
    }

    private SculkCoilTests() {}
}
