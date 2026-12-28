package dev.scultech.visualtest.scripts;

import dev.scultech.cradle.Cradle;
import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.form.FormType;
import dev.scultech.form.Forms;
import dev.scultech.form.Strain;
import dev.scultech.form.SuitData;
import dev.scultech.form.TogglePayload;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryArmBlock;
import dev.scultech.gantry.GantryPadBlock;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.visualtest.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Both paths from beginning to end at the real machines, as a survival player who presses V. */
public final class FormsReal {
    private static BlockPos pad, cradle;
    private static Vec3 anchor = Vec3.ZERO;

    public static Script create() {
        return new Script().hud(true)
                .server("build", player -> {
                    player.setGameMode(GameType.SURVIVAL);
                    pad = player.blockPosition().offset(0, 0, 4);
                    cradle = player.blockPosition().offset(6, 0, 0);
                    var level = player.level();
                    level.setBlockAndUpdate(pad, Gantry.PAD.get().defaultBlockState());
                    for (boolean left : new boolean[] {true, false}) {
                        BlockPos arm = GantryPadBlock.armPos(pad, level.getBlockState(pad), left);
                        for (int part = 0; part < 3; part++) {
                            level.setBlock(arm.above(part), Gantry.ARM.get().defaultBlockState().setValue(GantryArmBlock.PART, part), 2 | 16);
                        }
                    }
                    level.setBlockAndUpdate(cradle, Cradle.INCUBATION_CRADLE.get().defaultBlockState());
                    ItemStack suit = new ItemStack(Gantry.RIVET_SUIT.get());
                    suit.set(ModComponents.SUIT, SuitData.whole(FormType.RIVET).withEnergy(150_000));
                    dock(player).dock(suit);
                    dock(player).energy.set(100_000);
                    anchor = dock(player).anchor();
                    player.teleportTo(anchor.x + 0.4, anchor.y, anchor.z - 0.4);
                }).ticks(25).shot("before")
                .step("V", d -> v()).ticks(20).shot("dress_020").ticks(30).shot("dress_050").ticks(20)
                .check("stands on the spot", () -> player().position().distanceTo(anchor) < 0.05)
                .server("a hit", player -> player.hurtServer(player.level(), player.damageSources().mobAttack(player), 4F)).ticks(5)
                .check("still there", () -> player().position().distanceTo(anchor) < 0.05)
                .ticks(12).shot("dress_087").step("V", d -> v()).ticks(10).shot("undone_067").step("V", d -> v()).ticks(35).shot("dress_102").ticks(25)
                .check("dressed", () -> ModAttachments.form(player()).ready() && ModAttachments.form(player()).worn().get() == FormType.RIVET)
                .ticks(4).shot("dressed")
                .step("V", d -> v()).ticks(30).shot("undress_030").ticks(38)
                .check("undressed", () -> ModAttachments.form(player()).worn().isEmpty())
                .server("the suit hangs again", player -> require(!dock(player).suit().isEmpty(), "no suit on the pad"))

                .server("to the cradle", player -> {
                    glass(player).fill(8_000);
                    glass(player).receive(new dev.scultech.form.SymbioteData(new dev.scultech.form.Genome(Strain.REAVER, 1, 0x29DFEB), 1000));
                    player.teleportTo(cradle.getX() + 0.5, cradle.getY(), cradle.getZ() + 2.5);
                }).look(180, 10).ticks(10)
                .server("bond", player -> require(glass(player).bond(player, Strain.REAVER), "no bond")).ticks(8).shot("bond_008").ticks(12).shot("bond_020")
                .ticks(44).shot("bond_064").ticks(20)
                .check("bonded", () -> ModAttachments.form(player()).ready())
                .server("back to the pad", player -> player.teleportTo(anchor.x, anchor.y, anchor.z)).ticks(5)
                .step("V", d -> v()).ticks(30).check("inside", () -> ModAttachments.form(player()).worn().isEmpty())
                .step("V", d -> v()).ticks(22).shot("refused_022").ticks(5).shot("refused_027").ticks(12)
                .check("it stays", () -> ModAttachments.form(player()).genome().isPresent() && ModAttachments.form(player()).scene().isEmpty())
                .server("to the cradle", player -> {
                    glass(player).fill(8_000);
                    player.teleportTo(cradle.getX() + 0.5, cradle.getY(), cradle.getZ() + 1.8);
                }).ticks(5)
                .server("let go", player -> require(Forms.sever(player, cradle), "no severance")).ticks(60).shot("severance_060").ticks(30).shot("severance_090").ticks(15)
                .check("empty", () -> ModAttachments.form(player()).genome().isEmpty())
                .server("it is in the glass", player -> require(glass(player).symbiote() != null, "lost"));
    }

    private static GantryPadBlockEntity dock(ServerPlayer player) {
        return (GantryPadBlockEntity) player.level().getBlockEntity(pad);
    }

    private static CradleBlockEntity glass(ServerPlayer player) {
        return (CradleBlockEntity) player.level().getBlockEntity(cradle);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static boolean v() {
        ClientPacketDistributor.sendToServer(TogglePayload.INSTANCE);
        return true;
    }

    private static net.minecraft.client.player.LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    private FormsReal() {}
}
