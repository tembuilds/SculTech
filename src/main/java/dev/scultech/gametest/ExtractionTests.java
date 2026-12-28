package dev.scultech.gametest;

import dev.scultech.ModConfig;
import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.Extraction;
import dev.scultech.cradle.ExtractionPayloads.Round;
import dev.scultech.cradle.ProbeItem;
import dev.scultech.machine.Harvester;
import dev.scultech.machine.Machines;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.phys.AABB;

/** The game of skill about a spawner: who wins, who loses, and what must never cost anything. */
final class ExtractionTests {
    private static final BlockPos AT = new BlockPos(4, 1, 4);

    /** A perfect player does not wait: the clock of the tests jumps ahead. */
    private static long clock;

    private static long now() {
        return clock = Math.max(clock, Util.getMillis());
    }

    static void add(Tests tests) {
        tests.test("extraction_fail_destroys", 20, ExtractionTests::fail);
        tests.test("extraction_closing", 20, ExtractionTests::closing);
        tests.test("extraction_disconnect_and_death", 20, ExtractionTests::gone);
        tests.test("extraction_two_players", 20, ExtractionTests::two);
        tests.test("extraction_judge", 20, ExtractionTests::judge);
        tests.test("extraction_every_round_is_fair", 20, ExtractionTests::fair);
        tests.test("extraction_spawner_sleeps", 20, ExtractionTests::sleeps);
        tests.test("extraction_no_room_at_the_end", 20, ExtractionTests::full);
    }

    /** Offered, begun and won, as a perfect player would. */
    static void win(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        start(helper, player, pos);
        while (Extraction.round(player) != null) cut(player, light(Extraction.round(player)));
    }

    private static void start(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        offer(helper, player, pos, ProbeItem.Result.OFFERED);
        helper.assertTrue(Extraction.round(player) == null, "it began before the player said so");
        Extraction.begin(player, now());
        helper.assertTrue(Extraction.round(player) != null, "it did not begin");
    }

    private static void offer(GameTestHelper helper, ServerPlayer player, BlockPos pos, ProbeItem.Result expected) {
        ProbeItem.Result result = ProbeItem.probe(player, helper.absolutePos(pos), InteractionHand.MAIN_HAND, false);
        helper.assertTrue(result == expected, "probe: " + result + " instead of " + expected);
    }

    /** ms after which the pulse is in the middle of the light. */
    private static int light(Round round) {
        for (int at = 0; at < round.limit(); at++) if (round.hits(at)) return at + Math.round(round.width() / 2F / Math.abs(round.speed()));
        return -1;
    }

    private static void cut(ServerPlayer player, int at) {
        Round round = Extraction.round(player);
        clock = now() + round.lead() + at + 40;
        Extraction.cut(player, round.number(), at, clock);
    }

    private static void miss(ServerPlayer player) {
        cut(player, 1); // the light is never right in front of the pulse
    }

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = Tests.player(helper, new BlockPos(4, 0, 2));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Cradle.BIOPSY_PROBE.get()));
        return player;
    }

    private static int dropped(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(AT)).inflate(3), drop -> drop.getItem().is(item)).size();
    }

    private static void fail(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.setBlock(AT, Blocks.SPAWNER);
        Harvester.attach(helper.getLevel(), helper.getBlockEntity(AT, SpawnerBlockEntity.class));
        start(helper, player, AT);
        for (int i = 0; i < ModConfig.SYNCED.extractMisses.get(); i++) miss(player);
        helper.assertBlockPresent(Blocks.SPAWNER, AT);
        miss(player);
        helper.assertBlockPresent(Blocks.AIR, AT);
        helper.assertTrue(player.getInventory().countItem(Cradle.LIFTED_SPAWNER.get()) + dropped(helper, Cradle.LIFTED_SPAWNER.get()) + dropped(helper, Items.SPAWNER) == 0, "the loser got a spawner");
        helper.assertTrue(dropped(helper, Machines.SPAWNER_HARVESTER.get()) == 1, "the harvester is lost");
        helper.assertTrue(Extraction.round(player) == null, "it goes on");
        Tests.remove(player);
        helper.succeed();
    }

    private static void closing(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.setBlock(AT, Blocks.SPAWNER);
        offer(helper, player, AT, ProbeItem.Result.OFFERED);
        Extraction.leave(player);
        helper.assertBlockPresent(Blocks.SPAWNER, AT);
        Extraction.begin(player, now());
        helper.assertTrue(Extraction.round(player) == null, "begun without an offer");
        start(helper, player, AT);
        Extraction.leave(player);
        helper.assertBlockPresent(Blocks.AIR, AT);
        Tests.remove(player);
        helper.succeed();
    }

    private static void gone(GameTestHelper helper) {
        helper.setBlock(AT, Blocks.SPAWNER);
        ServerPlayer player = player(helper);
        start(helper, player, AT);
        Tests.remove(player);
        helper.assertBlockPresent(Blocks.SPAWNER, AT);
        helper.assertFalse(Extraction.busy(helper.getLevel(), helper.absolutePos(AT)), "still locked after a disconnect");
        ServerPlayer dying = player(helper);
        start(helper, dying, AT);
        dying.setHealth(0F);
        Extraction.tick(now());
        helper.assertTrue(Extraction.round(dying) == null, "the dead play on");
        Extraction.leave(dying);
        helper.assertBlockPresent(Blocks.SPAWNER, AT);
        Tests.remove(dying);
        ServerPlayer taken = player(helper);
        start(helper, taken, AT);
        taken.snapTo(taken.getX(), taken.getY() + 60, taken.getZ());
        Extraction.tick(now());
        helper.assertTrue(Extraction.round(taken) == null, "it goes on from far away");
        helper.assertBlockPresent(Blocks.SPAWNER, AT);
        Tests.remove(taken);
        helper.succeed();
    }

    private static void two(GameTestHelper helper) {
        helper.setBlock(AT, Blocks.SPAWNER);
        ServerPlayer first = player(helper), second = player(helper), third = player(helper);
        offer(helper, second, AT, ProbeItem.Result.OFFERED);
        start(helper, first, AT);
        Extraction.begin(second, now());
        helper.assertTrue(Extraction.round(second) == null, "two at the same spawner");
        offer(helper, third, AT, ProbeItem.Result.BUSY);
        Extraction.leave(second);
        helper.assertBlockPresent(Blocks.SPAWNER, AT);
        while (Extraction.round(first) != null) cut(first, light(Extraction.round(first)));
        int all = 0;
        for (ServerPlayer player : new ServerPlayer[] {first, second, third}) all += player.getInventory().countItem(Cradle.LIFTED_SPAWNER.get());
        helper.assertTrue(all == 1 && first.getInventory().countItem(Cradle.LIFTED_SPAWNER.get()) == 1, all + " spawners for one");
        // Mined by somebody else in the middle of it.
        helper.setBlock(AT, Blocks.SPAWNER);
        start(helper, second, AT);
        helper.getLevel().destroyBlock(helper.absolutePos(AT), false);
        Extraction.tick(now());
        helper.assertTrue(Extraction.round(second) == null && second.getInventory().countItem(Cradle.LIFTED_SPAWNER.get()) == 0, "cut loose what is gone");
        for (ServerPlayer player : new ServerPlayer[] {first, second, third}) Tests.remove(player);
        helper.succeed();
    }

    private static void judge(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.setBlock(AT, Blocks.SPAWNER);
        start(helper, player, AT);
        Round round = Extraction.round(player);
        Extraction.cut(player, round.number() + 1, light(round), now() + 60_000);
        Extraction.cut(player, round.number(), -5, now() + 60_000);
        helper.assertTrue(Extraction.round(player) == round, "a message about another round counted");
        // Says it hit the light long before the pulse can be there.
        clock = now() + round.lead();
        Extraction.cut(player, round.number(), light(round), clock);
        helper.assertTrue(Extraction.round(player).misses() == 1 && Extraction.round(player).cut() == 0, "hit before the pulse was there");
        round = Extraction.round(player);
        cut(player, light(round));
        helper.assertTrue(Extraction.round(player).cut() == 1 && Extraction.round(player).number() == round.number() + 1, "a hit did not count");
        // Never answers.
        round = Extraction.round(player);
        Extraction.tick(now() + round.lead() + round.limit() + 1_000);
        helper.assertTrue(Extraction.round(player) == round, "judged before a slow message could come");
        Extraction.tick(now() + round.lead() + round.limit() + 10_000);
        helper.assertBlockPresent(Blocks.AIR, AT);
        Tests.remove(player);
        helper.succeed();
    }

    private static void fair(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        for (int i = 0; i < 40; i++) {
            helper.setBlock(AT, Blocks.SPAWNER);
            start(helper, player, AT);
            while (Extraction.round(player) != null) {
                Round round = Extraction.round(player);
                int at = light(round), first = 0;
                while (first < round.limit() && !round.hits(first)) first++;
                helper.assertTrue(first >= 250 && round.hits(at) && at + round.width() / 2F / Math.abs(round.speed()) < round.limit() / 2F, "the light is out of reach or too near: " + first + " " + round);
                cut(player, at);
            }
            helper.assertBlockPresent(Blocks.AIR, AT);
            helper.assertTrue(player.getInventory().countItem(Cradle.LIFTED_SPAWNER.get()) == 1, "a perfect player lost");
            player.getInventory().clearContent();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Cradle.BIOPSY_PROBE.get()));
        }
        Tests.remove(player);
        helper.succeed();
    }

    private static void sleeps(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.setBlock(AT, Blocks.SPAWNER);
        SpawnerBlockEntity spawner = helper.getBlockEntity(AT, SpawnerBlockEntity.class);
        start(helper, player, AT);
        var registries = helper.getLevel().registryAccess();
        var before = spawner.saveWithoutMetadata(registries);
        for (int i = 0; i < 50; i++) SpawnerBlockEntity.serverTick(helper.getLevel(), spawner.getBlockPos(), spawner.getBlockState(), spawner);
        helper.assertTrue(spawner.saveWithoutMetadata(registries).equals(before), "it goes on spawning: " + spawner.saveWithoutMetadata(registries));
        Tests.remove(player);
        helper.succeed();
    }

    private static void full(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.setBlock(AT, Blocks.SPAWNER);
        start(helper, player, AT);
        for (int i = 0; i < 36; i++) if (player.getInventory().getItem(i).isEmpty()) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        while (Extraction.round(player) != null) cut(player, light(Extraction.round(player)));
        helper.assertBlockPresent(Blocks.AIR, AT);
        helper.assertTrue(dropped(helper, Cradle.LIFTED_SPAWNER.get()) == 1, "the spawner is lost");
        Tests.remove(player);
        helper.succeed();
    }

    private ExtractionTests() {}
}
