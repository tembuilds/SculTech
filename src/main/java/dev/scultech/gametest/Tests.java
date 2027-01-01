package dev.scultech.gametest;

import com.mojang.authlib.GameProfile;
import dev.scultech.SculTech;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Runs with "bash tests.sh". Each part of the mod has its own class with a static method add(Tests). Not in the released jar.
 * The box is 9x6x9 and empty, its floor is a barrier layer at y = -1, so a player at (4, 0, 4) stands on it. Nobody ticks the mock player:
 * call player.doTick() for every tick that should happen to them.
 */
@EventBusSubscriber(modid = SculTech.MODID)
public final class Tests {
    private static final Identifier EMPTY = SculTech.id("gametest/empty");

    private record Test(Consumer<GameTestHelper> body, int maxTicks, int padding, boolean alone) {}

    private final Map<Identifier, Test> all = new LinkedHashMap<>();

    /** Called by the suites. The name must be unique in the whole mod: start it with the name of the suite. */
    public void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        if (all.put(SculTech.id(name), new Test(body, maxTicks, 0, false)) != null) throw new IllegalStateException("two tests named " + name);
    }

    /** For what looks at its surroundings: this many blocks to the next test. */
    public void apart(String name, int maxTicks, int padding, Consumer<GameTestHelper> body) {
        test(name, maxTicks, body);
        all.put(SculTech.id(name), new Test(body, maxTicks, padding, false));
    }

    /** For what reaches every player: runs while no other test does. */
    public void alone(String name, int maxTicks, Consumer<GameTestHelper> body) {
        test(name, maxTicks, body);
        all.put(SculTech.id(name), new Test(body, maxTicks, 0, true));
    }

    private static final Tests TESTS = new Tests();

    static {
        List.<Consumer<Tests>>of(FormTests::add, GantryTests::add, MachineTests::add, CradleTests::add, ResearchTests::add, ModelTests::add, AbilityTests::add, RepulsorTests::add, ModuleTests::add, AbilityCardTests::add, StarlingTests::add, StarlingFlightTests::add, UpgradeTests::add, StrandTests::add, GrapplerTests::add, DataTests::add, PeaceTests::add,
                        ComponentTests::add, CreativeTests::add, GuideTests::add, FlowTests::add, FlowRateTests::add, SculkCoilTests::add, SiltTests::add, SiltSuitTests::add, SiltModuleTests::add, SiltCostTests::add, FusionTests::add, ScultechTests::add, ScultechAbilityTests::add, ScultechUpgradeTests::add, NodeTests::add, NodeMenuTests::add,
                        PipeTests::add, IchorTests::add, PhaseSixTests::add, HarvesterTests::add, ExtractionTests::add,
                        FlowAttackTests::add, PipesAttackTests::add, ServerAttackTests::add, ClientAttackTests::add)
                .forEach(suite -> suite.accept(TESTS));
    }

    /** By default a worn symbiote costs no ichor. Here it does, so that the accounting is tested too; "form_ichor_is_free" looks at the default. */
    @SubscribeEvent
    static void costs(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        dev.scultech.ModConfig.SYNCED.wornIchorCost.set(1.0);
        // Or the coils of one test would charge the players of the next.
        if (event.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) dev.scultech.ModConfig.SYNCED.coilRange.set(4.0);
    }

    @SubscribeEvent
    static void functions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> TESTS.all.forEach((id, test) -> helper.register(id, test.body)));
    }

    @SubscribeEvent
    static void instances(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(SculTech.id("default"));
        // all.sh starts several servers: this one takes its share, the slow ones shared evenly. Without the setting it takes all.
        int part = Integer.getInteger("scultech.test.part", -1), parts = Integer.getInteger("scultech.test.parts", 2), number = 0;
        if (part >= 0) SculTech.LOGGER.info("Test share {} of {}, {} tests in all", part, parts, TESTS.all.size()); // all.sh checks that every share really ran
        for (var entry : TESTS.all.entrySet().stream().sorted(Comparator.comparingInt(test -> -test.getValue().maxTicks)).toList()) {
            if (part >= 0 && number++ % parts != part) continue;
            event.registerTest(entry.getKey(), new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, entry.getKey()), new TestData<>(entry.getValue().alone ? event.registerEnvironment(entry.getKey()) : environment, net.minecraft.world.level.Level.OVERWORLD, EMPTY, entry.getValue().maxTicks, 0, true, net.minecraft.world.level.block.Rotation.NONE,
                            false, 1, 1, false, entry.getValue().padding)));
        }
    }

    /** A real ServerPlayer with a dummy connection, in survival, that can be hurt. Remove it with {@link #remove}. */
    public static ServerPlayer player(GameTestHelper helper, BlockPos feet) {
        return player(helper, feet, "test-player");
    }

    public static ServerPlayer player(GameTestHelper helper, BlockPos feet, String name) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection); // gives the connection a channel, so packets have somewhere to go
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.connection.markClientLoaded(); // otherwise invulnerable for the first 60 ticks
        Vec3 pos = helper.absoluteVec(Vec3.atBottomCenterOf(feet));
        player.snapTo(pos.x, pos.y, pos.z, 0F, 0F);
        return player;
    }

    public static void remove(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }
}
