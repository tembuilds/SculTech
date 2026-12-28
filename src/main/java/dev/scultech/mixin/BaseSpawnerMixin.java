package dev.scultech.mixin;

import com.mojang.datafixers.util.Either;
import dev.scultech.cradle.Extraction;
import dev.scultech.machine.Harvester;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a harvester sits on it, a spawner does nothing itself. Neither while someone cuts it loose. There is no event for that before the creature already exists. */
@Mixin(BaseSpawner.class)
abstract class BaseSpawnerMixin {
    @Shadow
    private double spin;
    @Shadow
    private double oSpin;

    @Shadow
    private SpawnData getOrCreateNextSpawnData(@Nullable Level level, RandomSource random, BlockPos pos) {
        throw new AssertionError();
    }

    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private void scultech$harvest(ServerLevel level, BlockPos pos, CallbackInfo info) {
        if (Extraction.busy(level, pos)) {
            info.cancel();
            return;
        }
        Harvester harvester = scultech$harvester();
        if (harvester == null) return;
        harvester.serverTick(level, pos, getOrCreateNextSpawnData(level, level.getRandom(), pos).getEntityToSpawn().getString("id").isPresent());
        info.cancel();
    }

    /** No flames, and the creature turns slowly, whoever is near. */
    @Inject(method = "clientTick", at = @At("HEAD"), cancellable = true)
    private void scultech$harvest(Level level, BlockPos pos, CallbackInfo info) {
        Harvester harvester = scultech$harvester();
        if (harvester == null) return;
        oSpin = spin;
        if (harvester.working()) spin = (spin + 1.2) % 360;
        if (spin < oSpin) oSpin -= 360;
        harvester.clientTick(level, pos);
        info.cancel();
    }

    @Unique
    private @Nullable Harvester scultech$harvester() {
        Either<BlockEntity, Entity> owner = ((BaseSpawner) (Object) this).getOwner();
        return owner == null ? null : Harvester.on(owner.left().orElse(null));
    }
}
