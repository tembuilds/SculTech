package dev.scultech.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Saves one player at once. Public is only the way to save all of them. */
@Mixin(PlayerList.class)
public interface PlayerListAccess {
    @Invoker("save")
    void scultech$save(ServerPlayer player);
}
