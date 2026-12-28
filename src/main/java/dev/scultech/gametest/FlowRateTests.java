package dev.scultech.gametest;

import dev.scultech.SculTech;
import dev.scultech.logistics.Ichor;
import dev.scultech.logistics.Kind;
import dev.scultech.logistics.Link;
import dev.scultech.logistics.Mode;
import dev.scultech.logistics.Networks;
import dev.scultech.logistics.Node;
import dev.scultech.logistics.NodeMenu;
import dev.scultech.logistics.Nodes;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

/** How fast nodes really are: every resource with every upgrade, in one end, in the other and in both. The log says what was measured ("flow_rate"). */
@EventBusSubscriber(modid = SculTech.MODID)
final class FlowRateTests {
    private static final int TICKS = 100;
    static final Map<BlockPos, Object> STORES = new HashMap<>();

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.Energy.BLOCK, (level, pos, state, entity, side) -> STORES.get(pos) instanceof SimpleEnergyHandler store ? store : null, Blocks.CHISELED_DEEPSLATE);
        event.registerBlock(Capabilities.Fluid.BLOCK, (level, pos, state, entity, side) -> STORES.get(pos) instanceof FluidStacksResourceHandler store ? store : null, Blocks.CHISELED_DEEPSLATE);
        event.registerBlock(Capabilities.Item.BLOCK, (level, pos, state, entity, side) -> STORES.get(pos) instanceof ItemStacksResourceHandler store ? store : null, Blocks.CHISELED_DEEPSLATE);
    }

    static void add(Tests tests) {
        for (Kind kind : Kind.values()) tests.test("flow_rate_" + kind.getSerializedName(), 200, helper -> rates(helper, kind));
    }

    /** One pair for each tier and place of the upgrade, all at the same time, each in a network of its own. */
    private static void rates(GameTestHelper helper, Kind kind) {
        LongSupplier[][] moved = new LongSupplier[Node.TIERS + 1][3];
        long[][] then = new long[Node.TIERS + 1][3];
        for (int tier = 0; tier <= Node.TIERS; tier++) {
            for (int where = 0; where < 3; where++) moved[tier][where] = pair(helper, kind, tier * 2, where * 3, where == 1 ? 0 : tier, where == 0 ? 0 : tier);
        }
        helper.runAfterDelay(25, () -> {
            for (int tier = 0; tier <= Node.TIERS; tier++) for (int where = 0; where < 3; where++) then[tier][where] = moved[tier][where].getAsLong();
        });
        helper.runAfterDelay(25 + TICKS, () -> {
            StringBuilder wrong = new StringBuilder();
            for (int tier = 0; tier <= Node.TIERS; tier++) {
                long promised = NodeMenu.rate(kind, tier) * (kind == Kind.ENERGY ? 20 : 1);
                for (int where = 0; where < 3; where++) {
                    long perSecond = (moved[tier][where].getAsLong() - then[tier][where]) * 20 / TICKS;
                    String line = String.format(Locale.ROOT, "%s, tier %d in %s: %,d per second, promised %,d", kind.getSerializedName(), tier,
                            new String[] {"the giving end", "the taking end", "both ends"}[where], perSecond, promised);
                    SculTech.LOGGER.info("flow_rate: {}", line);
                    if (perSecond != promised) wrong.append(line).append("; ");
                }
            }
            helper.assertTrue(wrong.isEmpty(), wrong.toString());
            helper.succeed();
        });
    }

    /** Returns how much has arrived. */
    private static LongSupplier pair(GameTestHelper helper, Kind kind, int x, int z, int giving, int taking) {
        BlockPos from = helper.absolutePos(new BlockPos(x, 0, z)), to = helper.absolutePos(new BlockPos(x, 2, z));
        LongSupplier arrived = switch (kind) {
            case ITEM -> {
                ItemStacksResourceHandler full = new ItemStacksResourceHandler(200), empty = new ItemStacksResourceHandler(200);
                for (int i = 0; i < full.size(); i++) full.set(i, ItemResource.of(Items.COBBLESTONE), 64);
                yield stores(from, to, full, empty);
            }
            case FLUID, ICHOR -> {
                FluidStacksResourceHandler full = new FluidStacksResourceHandler(1, 1_000_000), empty = new FluidStacksResourceHandler(1, 1_000_000);
                full.set(0, kind == Kind.ICHOR ? Ichor.resource() : FluidResource.of(Fluids.WATER), 1_000_000);
                yield stores(from, to, full, empty);
            }
            case ENERGY -> {
                int most = 2_000_000_000;
                SimpleEnergyHandler full = new SimpleEnergyHandler(most, most, most, most), empty = new SimpleEnergyHandler(most, most, most, 0);
                STORES.put(from, full);
                STORES.put(to, empty);
                yield empty::getAmountAsLong;
            }
        };
        UUID owner = UUID.randomUUID();
        for (BlockPos pos : new BlockPos[] {from, to}) {
            Block host = Blocks.CHISELED_DEEPSLATE;
            helper.getLevel().setBlockAndUpdate(pos, host.defaultBlockState());
            Nodes.put(helper.getLevel(), new Node(pos, Direction.UP, host, DyeColor.CYAN, owner, Map.of(), pos == from ? giving : taking));
        }
        Networks networks = Networks.of(helper.getLevel().getServer());
        int channel = networks.addChannel(networks.get(owner), "rate", DyeColor.CYAN, kind).id();
        for (BlockPos pos : new BlockPos[] {from, to}) {
            Nodes.put(helper.getLevel(), Nodes.at(helper.getLevel(), pos, Direction.UP).withLink(channel, Link.OFF.withMode(pos == from ? Mode.EXTRACT : Mode.INSERT)));
        }
        return arrived;
    }

    private static LongSupplier stores(BlockPos from, BlockPos to, ResourceHandler<?> full, ResourceHandler<?> empty) {
        STORES.put(from, full);
        STORES.put(to, empty);
        return () -> {
            long sum = 0;
            for (int i = 0; i < empty.size(); i++) sum += empty.getAmountAsLong(i);
            return sum;
        };
    }

    private FlowRateTests() {}
}
