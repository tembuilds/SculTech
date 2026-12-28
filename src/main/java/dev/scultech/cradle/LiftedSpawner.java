package dev.scultech.cradle;

import com.google.common.hash.Hashing;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.scultech.SculTech;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Everything a spawner knew when the probe lifted it.
 * <p>
 * Players in creative mode send their items to the server, and a spawner can hold anything, command blocks included. So vanilla lets only operators
 * place spawners with data. Ours carry a seal that only this world can make: without it they are not placed.
 *
 * @param data as the block entity saves itself, never changed
 */
public record LiftedSpawner(CompoundTag data, long seal) {
    public static final Codec<LiftedSpawner> CODEC = RecordCodecBuilder.create(i -> i.group(CompoundTag.CODEC.fieldOf("data").forGetter(LiftedSpawner::data),
            Codec.LONG.fieldOf("seal").forGetter(LiftedSpawner::seal)).apply(i, LiftedSpawner::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, LiftedSpawner> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.TRUSTED_COMPOUND_TAG, LiftedSpawner::data,
            ByteBufCodecs.LONG, LiftedSpawner::seal, LiftedSpawner::new);

    static LiftedSpawner of(MinecraftServer server, CompoundTag data) {
        return new LiftedSpawner(data, Key.of(server).seal(data));
    }

    boolean genuine(MinecraftServer server) {
        return seal == Key.of(server).seal(data);
    }

    /** What it spawns next. Empty: nothing, or a creature of a mod that is gone. */
    public Optional<EntityType<?>> mob() {
        return type(data.getCompoundOrEmpty("SpawnData")).or(() -> mobs().stream().findFirst());
    }

    /** All it may choose from, each once. */
    public List<EntityType<?>> mobs() {
        Set<EntityType<?>> all = new LinkedHashSet<>();
        type(data.getCompoundOrEmpty("SpawnData")).ifPresent(all::add);
        data.getListOrEmpty("SpawnPotentials").compoundStream().forEach(entry -> type(entry.getCompoundOrEmpty("data")).ifPresent(all::add));
        return List.copyOf(all);
    }

    private static Optional<EntityType<?>> type(CompoundTag spawn) {
        return spawn.getCompoundOrEmpty("entity").getString("id").map(Identifier::tryParse).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional);
    }

    /** The secret of this world. Never sent to anybody. */
    private static final class Key extends SavedData {
        private static final Codec<Key> CODEC = Codec.STRING.fieldOf("key").codec().xmap(Key::new, key -> key.secret);
        private static final SavedDataType<Key> TYPE = new SavedDataType<>(SculTech.id("spawner_key"), Key::random, CODEC);

        private final String secret;

        private Key(String secret) {
            this.secret = secret;
        }

        private static Key random() {
            byte[] bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            Key key = new Key(java.util.HexFormat.of().formatHex(bytes));
            key.setDirty();
            return key;
        }

        static Key of(MinecraftServer server) {
            return server.getDataStorage().computeIfAbsent(TYPE);
        }

        /** The text of a tag has its keys in order, so it is the same after saving and sending. */
        long seal(CompoundTag data) {
            return ByteBuffer.wrap(Hashing.hmacSha256(secret.getBytes(StandardCharsets.UTF_8)).hashString(data.toString(), StandardCharsets.UTF_8).asBytes()).getLong();
        }
    }
}
