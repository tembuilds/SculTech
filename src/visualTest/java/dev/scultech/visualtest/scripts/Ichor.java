package dev.scultech.visualtest.scripts;

import dev.scultech.cradle.CradleBlockEntity;
import dev.scultech.visualtest.Script;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Ichor in the world by day and by night, from inside, in the bucket, and going into a cradle. */
public final class Ichor {
    private static final BlockPos CRADLE = new BlockPos(112, -60, 104);

    private static ItemStack bucket() {
        return new ItemStack(dev.scultech.logistics.Ichor.BUCKET.get());
    }

    public static Script create() {
        Script s = new Script().hud(false).command("gamemode creative").command("tp @s 103 -57 98").ticks(20)
                .command("fill 96 -61 98 116 -61 112 smooth_stone").command("fill 97 -64 101 104 -62 108 deepslate_tiles")
                .command("fill 98 -63 102 103 -61 107 scultech:ichor")
                .command("fill 105 -60 105 109 -57 109 deepslate_tiles").command("setblock 107 -56 107 scultech:ichor")
                .command("setblock 112 -60 104 scultech:incubation_cradle[facing=north,half=lower]")
                .command("setblock 112 -59 104 scultech:incubation_cradle[facing=north,half=upper]")
                .command("tp @s 103.5 -58 97.5").ticks(200);
        s.firstPerson(0, 25).ticks(10).shot("day");
        s.film("anim", 3, 12);
        s.command("tp @s 101 -60 100.3").firstPerson(0, 50).ticks(10).shot("day_close");
        s.command("tp @s 107.5 -60 100.5").firstPerson(0, -5).ticks(10).shot("day_fall");
        s.command("time set midnight").command("tp @s 103.5 -58 97.5").firstPerson(0, 25).ticks(20).shot("night");
        s.command("tp @s 100.5 -63 104.5").firstPerson(200, -10).ticks(20).shot("inside_night");
        s.command("time set noon").ticks(20).shot("inside_day").look(200, -80).ticks(5).shot("inside_up");
        s.command("gamemode survival").command("tp @s 100.5 -61 103.5").orbit(120, 15, 4).ticks(20).shot("person");
        s.hud(true).command("tp @s 112.5 -60 101.8").firstPerson(0, 15)
                .server("bucket in hand", player -> player.setItemInHand(InteractionHand.MAIN_HAND, bucket())).ticks(20).shot("bucket");
        for (int i = 0; i < 6; i++) {
            s.server("pour", player -> {
                player.setItemInHand(InteractionHand.MAIN_HAND, bucket());
                player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(CRADLE), Direction.NORTH, CRADLE, false));
                if (!player.getMainHandItem().is(Items.BUCKET)) throw new IllegalStateException("not poured: " + player.getMainHandItem());
            }).ticks(8).shot("cradle_" + i);
        }
        s.check("the client knows", () -> net.minecraft.client.Minecraft.getInstance().level.getBlockEntity(CRADLE) instanceof CradleBlockEntity cradle && cradle.ichor() == 6_000);
        return s;
    }
}
