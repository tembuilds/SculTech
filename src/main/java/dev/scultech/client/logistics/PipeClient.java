package dev.scultech.client.logistics;

import com.mojang.math.Quadrant;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.SculTech;
import dev.scultech.machine.PipeBlockEntity;
import dev.scultech.machine.PipeEnd;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import net.neoforged.neoforge.client.registries.NeoForgeClientRegistries;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/** How the ends of pipes look: one more part in their block state files, "scultech:pipe_ends". What the ends do comes from the block entity. */
public final class PipeClient {
    public static void register(IEventBus modBus) {
        DeferredRegister<MapCodec<? extends CustomUnbakedBlockStateModel>> types = DeferredRegister.create(NeoForgeClientRegistries.Keys.BLOCK_STATE_MODEL_TYPE, SculTech.MODID);
        types.register("pipe_ends", () -> Unbaked.CODEC);
        types.register(modBus);
    }

    /** Three models that look north. Without "in" such an end shows nothing. */
    private record Unbaked(Optional<Identifier> in, Identifier out, Identifier off) implements CustomUnbakedBlockStateModel {
        static final MapCodec<Unbaked> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(Identifier.CODEC.optionalFieldOf("in").forGetter(Unbaked::in),
                Identifier.CODEC.fieldOf("out").forGetter(Unbaked::out), Identifier.CODEC.fieldOf("off").forGetter(Unbaked::off)).apply(i, Unbaked::new));

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return CODEC;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            in.ifPresent(resolver::markDependency);
            resolver.markDependency(out);
            resolver.markDependency(off);
        }

        @Override
        public Ends bake(ModelBaker baker) {
            return new Ends(in.map(model -> turned(baker, model)).orElse(null), turned(baker, out), turned(baker, off));
        }

        private static BlockStateModelPart[] turned(ModelBaker baker, Identifier model) {
            BlockStateModelPart[] parts = new BlockStateModelPart[6];
            for (Direction side : Direction.values()) {
                Variant north = new Variant(model);
                parts[side.ordinal()] = (switch (side) {
                    case NORTH -> north;
                    case EAST -> north.withYRot(Quadrant.R90);
                    case SOUTH -> north.withYRot(Quadrant.R180);
                    case WEST -> north.withYRot(Quadrant.R270);
                    case DOWN -> north.withXRot(Quadrant.R90);
                    case UP -> north.withXRot(Quadrant.R270);
                }).bake(baker);
            }
            return parts;
        }
    }

    private record Ends(BlockStateModelPart @Nullable [] in, BlockStateModelPart[] out, BlockStateModelPart[] off) implements DynamicBlockStateModel {
        private record Key(Ends model, List<BlockStateModelPart> parts) {}

        @Override
        public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
            List<BlockStateModelPart> parts = new ArrayList<>(2);
            collectParts(level, pos, state, random, parts);
            return new Key(this, parts);
        }

        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
            Integer known = level.getModelData(pos).get(PipeBlockEntity.ENDS);
            int ends = known == null ? 0 : known;
            for (Direction side : Direction.values()) {
                PipeEnd end = PipeBlockEntity.end(ends, side);
                BlockStateModelPart[] look = end == PipeEnd.OFF ? off : end == PipeEnd.OUT ? out : in;
                if (look == null) continue;
                if (end != PipeEnd.OFF) { // only where it touches something else than another pipe
                    var joined = PipeBlock.PROPERTY_BY_DIRECTION.get(side);
                    if (!state.hasProperty(joined) || !state.getValue(joined) || level.getBlockState(pos.relative(side)).is(state.getBlock())) continue;
                }
                parts.add(look[side.ordinal()]);
            }
        }

        @Override
        public Material.Baked particleMaterial() {
            return out[0].particleMaterial();
        }

        @Override
        public @BakedQuad.MaterialFlags int materialFlags() {
            return out[0].materialFlags() | off[0].materialFlags() | (in == null ? 0 : in[0].materialFlags());
        }
    }

    private PipeClient() {}
}
