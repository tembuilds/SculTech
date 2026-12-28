package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.SculTech;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * The Starling between its home pad and its owner. The item changes place within one tick, and the parts in the air are only drawn, so there is
 * nothing on the way that could get lost. The chunk of the home is asked for and waited for: loading it at once would stop the whole server.
 */
public final class Calling {
    private static final DeferredRegister<TicketType> TICKETS = DeferredRegister.create(Registries.TICKET_TYPE, SculTech.MODID);
    /** Long enough for the wait and for the scene of sending it home. */
    private static final DeferredHolder<TicketType, TicketType> TICKET = TICKETS.register("starling_home", () -> new TicketType(200, TicketType.FLAG_LOADING));
    static final int PATIENCE = 100;
    /** As far away as the parts are ever seen to come from, and how high if nobody can tell the way. */
    private static final double FAR = 40, HIGH = 24;

    /** From now on this pad is where it lives. With a link the link knows, without one it is only the way back. */
    static void settle(ServerPlayer player, BlockPos pad, ItemStack suit) {
        Home home = new Home(player.level().dimension(), pad.immutable(), Gantry.data(suit).id().orElseThrow());
        if (linked(player, suit)) {
            player.setData(ModAttachments.HOME, home);
            player.removeData(ModAttachments.GUEST);
        } else {
            player.setData(ModAttachments.GUEST, home);
        }
    }

    // ---- the link

    /** Their link, or null. */
    static @Nullable Home home(Player player) {
        return player.getExistingDataOrNull(ModAttachments.HOME);
    }

    /** Where this suit belongs, with or without a link. */
    static @Nullable Home home(ServerPlayer player, ItemStack suit) {
        Home home = home(player), guest = player.getExistingDataOrNull(ModAttachments.GUEST);
        return home != null && home.of(suit) ? home : guest != null && guest.of(suit) ? guest : null;
    }

    public static boolean linked(Player player, ItemStack suit) {
        Home home = home(player);
        return home != null && home.of(suit);
    }

    /** With the suit docked here. It gets marked as theirs by the pad. */
    public static void link(ServerPlayer player, BlockPos pad, ItemStack suit) {
        player.setData(ModAttachments.HOME, new Home(player.level().dimension(), pad.immutable(), Gantry.data(suit).id().orElseThrow()));
        linked(player);
    }

    /** With the suit they wear or have with them. */
    public static void link(ServerPlayer player) {
        ItemStack suit = ModAttachments.wardrobe(player).suit();
        if (Gantry.data(suit).kind() != FormType.STARLING || linked(player, suit)) return;
        Home from = home(player, suit);
        if (from == null) { // came to them by command
            Forms.say(player, "starling_link_at_pad");
            return;
        }
        own(player, suit, Optional.of(player.getUUID()));
        player.setData(ModAttachments.HOME, from);
        player.removeData(ModAttachments.GUEST);
        linked(player);
    }

    private static void linked(ServerPlayer player) {
        player.sendOverlayMessage(Component.translatable("message.scultech.starling_linked", Component.keybind("key.scultech.form")));
        player.level().playSound(null, player, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.4F, 1.6F);
    }

    /** Wherever they are. What hangs on a pad is told by the pad itself, as soon as both are there. */
    public static void unlink(ServerPlayer player) {
        Home home = home(player);
        if (home == null) return;
        player.removeData(ModAttachments.HOME);
        Body.of(player).callUntil = -1;
        ItemStack suit = ModAttachments.wardrobe(player).suit();
        if (home.of(suit)) {
            own(player, suit, Optional.empty());
            player.setData(ModAttachments.GUEST, home);
        }
        Forms.say(player, "starling_unlinked");
    }

    private static void own(ServerPlayer player, ItemStack suit, Optional<UUID> owner) {
        ItemStack marked = suit.copy();
        marked.set(ModComponents.SUIT, Gantry.data(marked).withOwner(owner));
        ModAttachments.setWardrobe(player, new Wardrobe(marked, ModAttachments.wardrobe(player).armour()));
    }

    /** Somebody took it as an item, whoever and wherever: there is nothing left to call. */
    public static void taken(ServerLevel level, SuitData suit) {
        ServerPlayer owner = suit.owner().map(level.getServer().getPlayerList()::getPlayer).orElse(null);
        Home home = owner == null ? null : home(owner);
        if (home != null && suit.id().equals(Optional.of(home.suit()))) unlink(owner);
    }

    /** Where the suit they have with them belongs. Without one: where the linked one waits. */
    private static @Nullable Home target(ServerPlayer player) {
        ItemStack suit = ModAttachments.wardrobe(player).suit();
        return Gantry.data(suit).kind() == FormType.STARLING ? home(player, suit) : home(player);
    }

    private static @Nullable ServerLevel level(ServerPlayer player, Home home) {
        return player.level().getServer().getLevel(home.dimension());
    }

    /** Asks for the chunks around the home. They come when they come. */
    static void wake(ServerPlayer player) {
        Home home = target(player);
        ServerLevel level = home == null ? null : level(player, home);
        if (level != null) level.getChunkSource().addTicketWithRadius(TICKET.get(), ChunkPos.containing(home.pad()), 1);
    }

    /** With the chunks its arms stand in, which it looks at. */
    private static boolean loaded(ServerLevel level, BlockPos pad) {
        for (int x = -2; x <= 2; x += 4) {
            for (int z = -2; z <= 2; z += 4) {
                if (level.getChunkSource().getChunkNow(pad.getX() + x >> 4, pad.getZ() + z >> 4) == null) return false;
            }
        }
        return true;
    }

    private static @Nullable SuitDock dock(ServerLevel level, BlockPos pad) {
        return level.getBlockEntity(pad) instanceof SuitDock dock ? dock : null;
    }

    /** The home of this suit, if it is loaded and has room for it. */
    static @Nullable SuitDock free(ServerPlayer player, ItemStack suit) {
        Home home = home(player, suit);
        ServerLevel level = home == null ? null : level(player, home);
        if (level == null || !loaded(level, home.pad())) return null;
        SuitDock dock = dock(level, home.pad());
        return dock != null && dock.canTakeBack(player) ? dock : null;
    }

    /** Its home is known, but the chunks are not there yet. */
    static boolean loading(ServerPlayer player, ItemStack suit) {
        Home home = home(player, suit);
        ServerLevel level = home == null ? null : level(player, home);
        return level != null && !loaded(level, home.pad());
    }

    /** In a hardcore world the dead never come back to call it. The one time it is worth waiting for a chunk. */
    static void load(ServerPlayer player) {
        Home home = target(player);
        ServerLevel level = home == null ? null : level(player, home);
        if (level == null) return;
        for (int x = -2; x <= 2; x += 4) for (int z = -2; z <= 2; z += 4) level.getChunk(home.pad().offset(x, 0, z));
    }

    /** Somebody takes it along as an item, or finds it one day. Whatever still hangs at the old home, after a crash for example, is not to be called any more. */
    static void forget(ServerPlayer player, ItemStack suit) {
        if (linked(player, suit)) unlink(player);
        Home guest = player.getExistingDataOrNull(ModAttachments.GUEST);
        if (guest != null && guest.of(suit)) player.removeData(ModAttachments.GUEST);
    }

    /** It does not leave its dimension to come to somebody. It still flies home from another one. */
    private static boolean reaches(ServerPlayer player, Home home) {
        return home.dimension() == player.level().dimension();
    }

    /** From wherever it is in this dimension to wherever they are. Only with a link. */
    static void call(ServerPlayer player) {
        Body body = Body.of(player);
        if (body.callUntil >= 0) {
            body.callAuto = false; // now they want it themselves
            return;
        }
        Home home = home(player);
        if (home == null) {
            Forms.say(player, player.getExistingDataOrNull(ModAttachments.GUEST) == null ? "nothing" : "starling_no_link");
            return;
        }
        if (!reaches(player, home)) {
            Forms.say(player, "starling_out_of_reach");
            return;
        }
        if (!Forms.mayPutOn(player)) return;
        body.callDrops = !ArmourSwap.hasRoom(player); // they agreed just now
        body.callAuto = false;
        body.callUntil = body.clock + PATIENCE;
        wake(player);
        tick(player, body);
        if (body.callUntil >= 0) Forms.say(player, "starling_called");
    }

    /** They are badly hurt. Only the suit itself knows whether it has a Reflex Beacon, so a loaded home is asked. Never drops armour. */
    static void reflex(ServerPlayer player, Body body) {
        FormState form = ModAttachments.form(player);
        if (form.asleep()) {
            Deploying.reflex(player, body);
            return;
        }
        if (body.clock < body.reflexFrom || body.callUntil >= 0 || player.hasInfiniteMaterials() || form.scene().isPresent() || form.worn().isPresent() || form.host() != Host.EMPTY) return;
        if (form.stowed() ? !form.carries(FormType.STARLING) || !form.modules().contains(SuitModule.REFLEX_BEACON) : home(player) == null || !reaches(player, home(player))) return;
        rest(body);
        if (ArmourSwap.cursed(player) || !ArmourSwap.hasRoom(player)) return;
        body.callAuto = true;
        body.callDrops = false;
        body.callUntil = body.clock + PATIENCE; // goes on in the next tick: armour is not taken off in the middle of a hit
        wake(player);
    }

    /** For a while it does not come by itself. */
    static void rest(Body body) {
        body.reflexFrom = body.clock + 20 * ModConfig.SYNCED.reflexSeconds.get();
    }

    static void tick(ServerPlayer player, Body body) {
        if (body.copyUntil >= 0) findCopy(player, body);
        if (body.callUntil < 0) return;
        FormState form = ModAttachments.form(player);
        if (body.callAuto && form.carries(FormType.STARLING) && form.scene().isEmpty()) {
            body.callUntil = -1;
            unfold(player);
            return;
        }
        Home home = home(player);
        // Much can happen while a chunk loads.
        if (home == null || !reaches(player, home) || form.scene().isPresent() || form.worn().isPresent() || form.stowed() || form.host() != Host.EMPTY) {
            body.callUntil = -1;
            return;
        }
        ServerLevel level = level(player, home);
        if (level != null && !loaded(level, home.pad())) {
            if (body.clock < body.callUntil) return;
            body.callUntil = -1;
            if (!body.callAuto) Forms.say(player, "starling_silent");
            return;
        }
        body.callUntil = -1;
        SuitDock dock = level == null ? null : dock(level, home.pad());
        SuitData data = Gantry.data(dock == null ? ItemStack.EMPTY : dock.docked());
        if (body.callAuto && !data.modules().contains(SuitModule.REFLEX_BEACON)) return;
        if (data.kind() != FormType.STARLING || !data.finished() || !data.id().equals(Optional.of(home.suit())) || !data.owner().equals(Optional.of(player.getUUID()))) {
            player.removeData(ModAttachments.HOME);
            Forms.say(player, "starling_not_home");
            return;
        }
        int price = price(player);
        if (data.energy() < price) {
            Forms.say(player, "starling_no_power");
            return;
        }
        if (ArmourSwap.cursed(player) || !body.callDrops && !ArmourSwap.hasRoom(player)) {
            Forms.say(player, ArmourSwap.cursed(player) ? "cursed" : "armour_full");
            return;
        }
        var armour = ArmourSwap.takeOff(player, null); // first, because it can run code of other mods
        ItemStack suit = dock.recall(player);
        if (suit.isEmpty()) {
            ArmourSwap.putOn(player, armour, null);
            Forms.say(player, "busy");
            return;
        }
        Forms.fly(player, spent(suit, price), armour, from(player, home));
    }

    /** After a crash a copy can hang at home. Looked for once at login, as long as the real one is with its owner: later nobody could tell them apart. */
    static void resume(ServerPlayer player) {
        if (home(player, ModAttachments.wardrobe(player).suit()) == null) return;
        Body body = Body.of(player);
        body.copyUntil = body.clock + PATIENCE;
        wake(player);
    }

    private static void findCopy(ServerPlayer player, Body body) {
        Home home = target(player);
        ServerLevel level = home == null ? null : level(player, home);
        boolean there = level != null && loaded(level, home.pad());
        if (level != null && !there && body.clock < body.copyUntil) return;
        body.copyUntil = -1;
        SuitDock dock = there ? dock(level, home.pad()) : null;
        if (dock != null) dock.docked(); // throws the copy away
    }

    /** It is with them already, only not worn. */
    static void unfold(ServerPlayer player) {
        ItemStack suit = ModAttachments.wardrobe(player).suit();
        int price = price(player);
        if (Gantry.data(suit).energy() < price) {
            Forms.say(player, "starling_no_power");
            return;
        }
        if (!Forms.mayPutOn(player)) return;
        suit = Forms.unstow(player);
        Forms.fly(player, spent(suit, price), ArmourSwap.takeOff(player, null), from(player, target(player)));
    }

    private static int price(ServerPlayer player) {
        return player.hasInfiniteMaterials() ? 0 : (int) Math.round(ModConfig.SYNCED.callingCost.get() * Forms.costFactor(FormType.STARLING));
    }

    private static ItemStack spent(ItemStack suit, int price) {
        SuitData data = Gantry.data(suit);
        suit.set(ModComponents.SUIT, data.withEnergy(data.energy() - price));
        return suit;
    }

    /** Where the parts come from and go to: the direction of home, never the place itself. Everybody who sees the player is told. */
    static Vec3 from(ServerPlayer player) {
        return from(player, target(player));
    }

    static Vec3 from(ServerPlayer player, @Nullable Home home) {
        Vec3 here = player.position();
        if (home == null || home.dimension() != player.level().dimension()) return here.add(0, FAR, 0);
        Vec3 way = Vec3.atBottomCenterOf(home.pad()).subtract(here);
        if (way.length() <= FAR) return here.add(way);
        Vec3 flat = way.multiply(1, 0, 1);
        return flat.length() < 1 ? here.add(0, FAR, 0) : here.add(flat.normalize().scale(FAR)).add(0, HIGH, 0);
    }

    public static void register(IEventBus modBus) {
        TICKETS.register(modBus);
    }

    private Calling() {}
}
