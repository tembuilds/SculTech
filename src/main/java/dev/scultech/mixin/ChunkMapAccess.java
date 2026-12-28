package dev.scultech.mixin;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Saves one chunk at once. Public is only the way to save all of them. */
@Mixin(ChunkMap.class)
public interface ChunkMapAccess {
    @Invoker("save")
    boolean scultech$save(ChunkAccess chunk);
}
