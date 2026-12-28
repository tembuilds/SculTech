package dev.scultech.gametest;

import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlock;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.creative.CreativeSources;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.machine.DiePressBlockEntity;
import dev.scultech.machine.Machines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

final class CreativeTests {
    static void add(Tests tests) {
        tests.test("creative_energy_fills_what_it_touches", 160, CreativeTests::energy);
        tests.test("creative_energy_through_conduits", 60, CreativeTests::conduits);
        tests.test("creative_energy_can_be_pulled", 20, CreativeTests::pulled);
        tests.test("creative_ichor_fills_cradles", 60, CreativeTests::ichor);
        tests.test("creative_sources_survive_lost_neighbours", 60, CreativeTests::neighbourGone);
    }

    private static DiePressBlockEntity press(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Machines.DIE_PRESS.get());
        return helper.getBlockEntity(pos, DiePressBlockEntity.class);
    }

    private static CradleBlockEntity cradle(GameTestHelper helper, BlockPos pos) {
        BlockState state = Cradle.INCUBATION_CRADLE.get().defaultBlockState();
        helper.getLevel().setBlock(helper.absolutePos(pos), state, 2 | 16);
        helper.getLevel().setBlock(helper.absolutePos(pos.above()), state.setValue(CradleBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        return helper.getBlockEntity(pos, CradleBlockEntity.class);
    }

    private static void energy(GameTestHelper helper) {
        BlockPos source = new BlockPos(4, 1, 4);
        DiePressBlockEntity press = press(helper, source.east());
        helper.setBlock(source.above(), Gantry.PAD.get());
        GantryPadBlockEntity pad = helper.getBlockEntity(source.above(), GantryPadBlockEntity.class);
        helper.setBlock(source.west(), CreativeSources.ENERGY.get()); // two next to each other leave each other alone
        helper.setBlock(source, CreativeSources.ENERGY.get());
        helper.succeedWhen(() -> {
            helper.assertTrue(press.energy.getAmountAsInt() == DiePressBlockEntity.CAPACITY, "press has " + press.energy.getAmountAsInt());
            helper.assertTrue(pad.energy.getAmountAsInt() == GantryPadBlockEntity.CAPACITY, "pad has " + pad.energy.getAmountAsInt());
        });
    }

    private static void conduits(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 0, 4), CreativeSources.ENERGY.get());
        for (int x = 2; x < 6; x++) helper.setBlock(new BlockPos(x, 0, 4), Machines.FLUX_CONDUIT.get());
        DiePressBlockEntity end = press(helper, new BlockPos(6, 0, 4)), middle = press(helper, new BlockPos(3, 0, 5));
        helper.succeedWhen(() -> helper.assertTrue(end.energy.getAmountAsInt() == DiePressBlockEntity.CAPACITY
                && middle.energy.getAmountAsInt() == DiePressBlockEntity.CAPACITY, "presses have " + end.energy.getAmountAsInt() + " and " + middle.energy.getAmountAsInt()));
    }

    private static void pulled(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 0, 4);
        helper.setBlock(pos, CreativeSources.ENERGY.get());
        EnergyHandler energy = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(energy != null, "offers no energy");
        for (int i = 0; i < 3; i++) {
            try (Transaction transaction = Transaction.openRoot()) {
                helper.assertTrue(energy.extract(1_000_000_000, transaction) == 1_000_000_000, "ran dry");
                transaction.commit();
            }
        }
        helper.succeed();
    }

    private static void ichor(GameTestHelper helper) {
        BlockPos below = new BlockPos(2, 1, 2), beside = new BlockPos(6, 0, 6), apart = new BlockPos(2, 0, 6);
        CradleBlockEntity first = cradle(helper, below), second = cradle(helper, beside), third = cradle(helper, apart);
        helper.setBlock(below.below(), CreativeSources.ICHOR.get());
        helper.setBlock(beside.above().west(), CreativeSources.ICHOR.get()); // touches only the glass
        helper.setBlock(apart.offset(1, 0, 1), CreativeSources.ICHOR.get()); // only across the corner
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(first.ichor() == CradleBlockEntity.CAPACITY, "from below: " + first.ichor());
            helper.assertTrue(second.ichor() == CradleBlockEntity.CAPACITY, "beside the glass: " + second.ichor());
            helper.assertTrue(third.ichor() == 0, "filled without touching: " + third.ichor());
            helper.succeed();
        });
    }

    private static void neighbourGone(GameTestHelper helper) {
        BlockPos energy = new BlockPos(2, 0, 2), ichor = new BlockPos(6, 1, 6);
        helper.setBlock(energy, CreativeSources.ENERGY.get());
        helper.setBlock(ichor, CreativeSources.ICHOR.get());
        press(helper, energy.east());
        cradle(helper, ichor.west().below());
        helper.runAfterDelay(5, () -> {
            helper.setBlock(energy.east(), Blocks.AIR);
            helper.setBlock(ichor.west().below(), Blocks.AIR); // the glass goes with it
        });
        helper.runAfterDelay(15, () -> {
            DiePressBlockEntity press = press(helper, energy.east());
            CradleBlockEntity cradle = cradle(helper, ichor.west());
            helper.runAfterDelay(20, () -> {
                helper.assertTrue(press.energy.getAmountAsInt() == DiePressBlockEntity.CAPACITY, "the new press has " + press.energy.getAmountAsInt());
                helper.assertTrue(cradle.ichor() == CradleBlockEntity.CAPACITY, "the new cradle has " + cradle.ichor());
                helper.succeed();
            });
        });
    }

    private CreativeTests() {}
}
