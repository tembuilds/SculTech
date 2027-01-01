package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.SculTech;
import dev.scultech.ability.Abilities;
import dev.scultech.gantry.Gantry;
import dev.scultech.mixin.PlayerListAccess;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The one place that changes what a player wears or hosts. Server only, apart from {@link #ready}.
 * Everything else (keys, gantry, cradle, abilities, commands) goes through here, so the rule "never both at once" has one keeper.
 */
public final class Forms {
    /** Leaving the anchor of a clamped scene by more than this ends it. */
    private static final double LEASH = 1.2;
    /** From this tick of the severance on the symbiote is in the glass. */
    public static final int SEVERED = 80;
    /** A symbiote in shock (its host died) keeps this share of its ichor, a SILT at most this share of its nanobots. */
    private static final float SHOCK = 0.2F;
    /** Below this share of its ichor a symbiote does nothing for you. */
    static final float HUNGRY = 0.1F;
    private static final int VENT_TICKS = 60;
    private static final int CONFIRM_TICKS = 60;

    private Forms() {}

    /** Worn, powered or fed, no scene running, abilities not locked, alive and not a spectator.
     * On both sides, but a client only knows it about its own player: nobody else's energy or ichor is sent. */
    public static boolean ready(Player player) {
        FormState form = ModAttachments.form(player);
        if (!form.ready() || !player.isAlive() || player.isSpectator()) return false;
        Vitals vitals = ModAttachments.vitals(player);
        return vitals.lockedUntil() <= player.level().getGameTime() && (player.hasInfiniteMaterials() || !exhausted(form.worn().get(), vitals));
    }

    /** No energy left, or a symbiote too hungry to help. */
    static boolean exhausted(FormType worn, Vitals vitals) {
        return worn.isTech() ? vitals.energy() <= 0 : vitals.ichor() < worn.capacity * HUNGRY;
    }

    // ---- the form key ----

    /** The form key was held: take off, get dressed, let the symbiote out, or say why not. Section 7 of the design. */
    public static void toggle(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.isSleeping()) return;
        FormState form = ModAttachments.form(player);
        if (form.scene().isPresent()) {
            turnAround(player, form.scene().get());
            return;
        }
        BlockPos pad = padUnder(player);
        SuitDock dock = pad == null ? null : dockAt(player, pad);
        if (form.worn().isPresent()) {
            if (!form.worn().get().isTech()) start(player, form, SceneType.SYMBIOTE_RETRACT, null);
            else if (form.deployed()) Deploying.retract(player);
            else if (form.wears(FormType.STARLING)) leave(player, form, pad, dock);
            else if (dock != null && dock.canTakeBack(player)) startAt(player, form, SceneType.RIVET_UNDRESS, pad, dock);
            else start(player, form, SceneType.RIVET_EJECT, null);
            return;
        }
        if (form.stowed()) {
            if (dock != null && dock.canTakeBack(player)) hangUp(player, pad, dock);
            else if (player.isShiftKeyDown()) setDown(player);
            else if (form.host().implanted()) say(player, first(form));
            else if (form.carries(FormType.STARLING)) Calling.unfold(player);
            else unfold(player, form);
            return;
        }
        if (form.host().implanted()) { // the key means what lives in them now, on a pad too
            Deploying.deploy(player);
            return;
        }
        SuitDock.Answer answer = dock == null ? SuitDock.Answer.NO_SUIT : dock.canDress(player);
        boolean hosting = form.host() == Host.SYMBIOTE;
        switch (answer) {
            case READY -> {
                if (hosting) startAt(player, form, SceneType.REFUSE_SUIT, pad, dock);
                else dress(player, form, pad, dock);
            }
            case NO_SUIT, UNFINISHED -> {
                if (hosting) manifest(player, form);
                else if (answer == SuitDock.Answer.NO_SUIT && (dock == null || Calling.home(player) != null)) Calling.call(player);
                else say(player, answer.message);
            }
            default -> say(player, answer.message);
        }
    }

    /** From the pad itself, stepped on or by the button in its screen: dressed, or told why not. Nobody gets slapped for just walking over it. */
    public static void dressAt(ServerPlayer player, BlockPos pad, SuitDock dock) {
        FormState form = ModAttachments.form(player);
        if (!player.isAlive() || player.isSpectator() || form.scene().isPresent() || form.worn().isPresent()) return;
        if (form.stowed()) {
            packFirst(player);
            return;
        }
        SuitDock.Answer answer = dock.canDress(player);
        if (answer != SuitDock.Answer.READY) say(player, answer.message);
        else if (form.host() != Host.EMPTY) say(player, form.host() == Host.SYMBIOTE ? "let_go_first" : first(form));
        else dress(player, form, pad, dock);
    }

    /** Another suit is with them already. */
    public static void packFirst(ServerPlayer player) {
        say(player, ModAttachments.form(player).carries(FormType.STARLING) ? "starling_first" : "pack_first");
    }

    private static void turnAround(ServerPlayer player, Scene scene) {
        long now = player.level().getGameTime();
        if (scene.rate() == 0F) return;
        if (scene.type().reversible()) {
            if (scene.type().suit() == FormType.STARLING) Calling.wake(player); // it may be going home now
            Calling.rest(Body.of(player));
            setScene(player, scene.withRate(now, scene.rate() > 0F ? -2F * speed() : speed(ModAttachments.form(player), scene.type())));
        } else if (scene.type() == SceneType.SEVERANCE && scene.frame(now, 0F) < SEVERED) {
            interrupt(player);
        }
    }

    private static void dress(ServerPlayer player, FormState form, BlockPos pad, SuitDock dock) {
        if (ArmourSwap.cursed(player)) {
            say(player, "cursed");
            return;
        }
        ItemStack suit = dock.release(player);
        if (suit.isEmpty()) {
            say(player, "busy");
            return;
        }
        List<ItemStack> armour = ArmourSwap.takeOff(player, dock);
        player.closeContainer(); // the pad may have been told from its screen
        if (Gantry.data(suit).kind() == FormType.STARLING) {
            Calling.settle(player, pad, suit);
            putIn(player, suit, armour);
            startAt(player, form.withWorn(Optional.of(FormType.STARLING)).withSuit(suit, false), SceneType.STARLING_DRESS, pad, dock);
            save(player);
            return;
        }
        putIn(player, suit, armour);
        startAt(player, form.withWorn(Optional.of(FormType.RIVET)).withSuit(suit, false), SceneType.RIVET_DRESS, pad, dock);
    }

    /** The Starling is with the player from now on; that its parts are still on the way is only a scene. */
    static void fly(ServerPlayer player, ItemStack suit, List<ItemStack> armour, Vec3 from) {
        putIn(player, suit, armour);
        start(player, ModAttachments.form(player).withWorn(Optional.of(FormType.STARLING)).withSuit(suit, false), SceneType.STARLING_CALL, null, from, player.getYRot());
        save(player);
    }

    /** The pad's chunk may be on disk any moment, the player only minutes later. A crash in between would lose the suit; now it can at worst leave a second one, see Gantry. */
    static void save(ServerPlayer player) {
        if (player.connection != null) ((PlayerListAccess) player.level().getServer().getPlayerList()).scultech$save(player);
    }

    /** Off, and home: to the pad they stand on if it is free, else to the one it came from. */
    private static void leave(ServerPlayer player, FormState form, @Nullable BlockPos pad, @Nullable SuitDock dock) {
        if (Flight.aloft(player)) {
            say(player, "land_first");
            return;
        }
        ItemStack suit = ModAttachments.wardrobe(player).suit();
        if (dock != null && dock.canTakeBack(player) && !suit.isEmpty()) {
            Calling.settle(player, pad, suit);
        }
        Calling.wake(player);
        Calling.rest(Body.of(player));
        start(player, form, SceneType.STARLING_LEAVE, null, Calling.from(player), player.getYRot());
    }

    /** The suit item goes into the wardrobe, its energy into the vitals. */
    private static void putIn(ServerPlayer player, ItemStack suit, List<ItemStack> armour) {
        ModAttachments.setWardrobe(player, new Wardrobe(suit, armour));
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(Gantry.data(suit).energy()).withHeat(0F));
    }

    private static void manifest(ServerPlayer player, FormState form) {
        if (ModAttachments.vitals(player).ichor() == 0 && player.getHealth() <= Upkeep.LETS_GO_AT && !player.hasInfiniteMaterials()) {
            say(player, "too_weak");
            return;
        }
        if (ArmourSwap.cursed(player)) {
            say(player, "cursed");
            return;
        }
        if (!mayDrop(player)) return;
        ModAttachments.setWardrobe(player, new Wardrobe(ItemStack.EMPTY, ArmourSwap.takeOff(player, null)));
        start(player, form.withWorn(Optional.of(form.genome().orElseThrow().strain().form())), SceneType.SYMBIOTE_MANIFEST, null);
    }

    /** Nothing cursed in the way, and the armour can go somewhere. Says why not. */
    static boolean mayPutOn(ServerPlayer player) {
        if (!ArmourSwap.cursed(player)) return mayDrop(player);
        say(player, "cursed");
        return false;
    }

    /** Room for the armour, or asked a second time and so agreed to drop it. */
    private static boolean mayDrop(ServerPlayer player) {
        Body body = Body.of(player);
        if (!ArmourSwap.hasRoom(player) && body.clock > body.dropArmourUntil) {
            body.dropArmourUntil = body.clock + CONFIRM_TICKS;
            say(player, "armour_full");
            return false;
        }
        body.dropArmourUntil = -1;
        return true;
    }

    // ---- The suit as a pack on the back ----

    private static void stow(ServerPlayer player, ItemStack suit) {
        ModAttachments.setWardrobe(player, new Wardrobe(suit, List.of()));
        ModAttachments.setForm(player, ModAttachments.form(player).withSuit(suit, true));
    }

    /** Takes the pack off the back and forgets it there. Empty if there is none. */
    static ItemStack unstow(ServerPlayer player) {
        FormState form = ModAttachments.form(player);
        if (!form.stowed()) return ItemStack.EMPTY;
        ItemStack suit = ModAttachments.wardrobe(player).suit().copy();
        ModAttachments.setForm(player, form.withSuit(ItemStack.EMPTY, false));
        ModAttachments.setWardrobe(player, Wardrobe.EMPTY);
        return suit;
    }

    private static void unfold(ServerPlayer player, FormState form) {
        if (ArmourSwap.cursed(player)) {
            say(player, "cursed");
            return;
        }
        if (!mayDrop(player)) return;
        ItemStack suit = unstow(player);
        putIn(player, suit, ArmourSwap.takeOff(player, null));
        start(player, form.withWorn(Optional.of(FormType.RIVET)).withSuit(suit, false), SceneType.RIVET_UNFOLD, null);
    }

    private static void hangUp(ServerPlayer player, BlockPos pad, SuitDock dock) {
        ItemStack suit = unstow(player);
        if (Gantry.data(suit).kind() == FormType.STARLING) Calling.settle(player, pad, suit);
        if (dock.comeHome(suit)) clunk(player);
        else stow(player, suit);
    }

    /** Whatever suit is with them, as an item. Nobody calls an item. */
    private static void handOut(ServerPlayer player) {
        ItemStack suit = unstow(player);
        Calling.forget(player, suit);
        ArmourSwap.give(player, suit);
    }

    /** As an item, to put it away or give it to someone. */
    private static void setDown(ServerPlayer player) {
        handOut(player);
        clunk(player);
    }

    private static void clunk(ServerPlayer player) {
        player.level().playSound(null, player, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.8F, 0.8F);
    }

    /** The symbiote goes inside, because it wants to or because it has to. */
    static void retract(ServerPlayer player) {
        start(player, ModAttachments.form(player), SceneType.SYMBIOTE_RETRACT, null);
    }

    // ---- Cradle ----

    /** From a cradle: the symbiote jumps at the player. False, with the refusal scene, if they wear or carry a suit or host something. */
    public static boolean bond(ServerPlayer player, Genome genome, int ichor, BlockPos cradle) {
        FormState form = ModAttachments.form(player);
        if (form.scene().isPresent() || !player.isAlive() || player.isSpectator()) return false;
        if (form.host() != Host.EMPTY || form.worn().isPresent() || form.stowed()) {
            start(player, form, SceneType.REFUSE_SYMBIOTE, cradle);
            say(player, form.host() == Host.SYMBIOTE ? "one_is_enough" : form.host().implanted() ? first(form) : "symbiote_refused");
            award(player, "it_will_not_share");
            return false;
        }
        if (ArmourSwap.cursed(player)) {
            say(player, "cursed");
            return false;
        }
        ModAttachments.setWardrobe(player, new Wardrobe(ItemStack.EMPTY, ArmourSwap.takeOff(player, null)));
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withAmount(genome.strain().form(), ichor));
        start(player, form.withHost(Host.SYMBIOTE, Optional.of(genome)).withWorn(Optional.of(genome.strain().form())), SceneType.SYMBIOTE_FIRST_BOND, cradle);
        return true;
    }

    /** Starts letting go at a {@link SymbioteVessel}. False if there is nothing to let go or the vessel cannot take it. */
    public static boolean sever(ServerPlayer player, BlockPos cradle) {
        FormState form = ModAttachments.form(player);
        if (form.host() != Host.SYMBIOTE || form.scene().isPresent() || !player.isAlive() || player.isSpectator()) return false;
        if (form.worn().isPresent()) {
            say(player, "call_it_back");
            return false;
        }
        if (!(player.level().getBlockEntity(cradle) instanceof SymbioteVessel vessel) || !vessel.canReceive(player)) {
            say(player, "vessel_full");
            return false;
        }
        player.stopRiding();
        start(player, form, SceneType.SEVERANCE, cradle);
        return true;
    }

    /** The moment it lets go: from the player into the glass, or, if the glass will not have it, nothing at all. */
    private static void letGo(ServerPlayer player, FormState form, BlockPos cradle) {
        Genome genome = form.genome().orElse(null);
        if (genome == null) return;
        int ichor = ModAttachments.vitals(player).ichor();
        if (player.level().getBlockEntity(cradle) instanceof SymbioteVessel vessel && vessel.receive(new SymbioteData(genome, ichor))) {
            moveOut(player);
        } else {
            interrupt(player);
            say(player, "vessel_full");
        }
    }

    /** Nobody lives here any more: genome, ichor, and what its abilities still had running. The severance and the commands end here. */
    private static void moveOut(ServerPlayer player) {
        ModAttachments.setForm(player, ModAttachments.form(player).withHost(Host.EMPTY, Optional.empty()));
        Vitals vitals = ModAttachments.vitals(player);
        ModAttachments.setVitals(player, new Vitals(vitals.energy(), 0, vitals.heat(), 0L, Map.of(), vitals.nanobots()));
        FormAttributes.update(player);
    }

    // ---- Scenes ----

    private static float speed() {
        return (float) ModConfig.SYNCED.sceneSpeed.getAsDouble();
    }

    /** A suit that comes to its wearer is twice as fast with a Reflex Beacon. */
    private static float speed(FormState form, SceneType type) {
        boolean comes = type == SceneType.STARLING_CALL || type.comesOut();
        return speed() * (comes && form.modules().contains(SuitModule.REFLEX_BEACON) ? 2F : 1F);
    }

    static void setScene(ServerPlayer player, Scene scene) {
        ModAttachments.setForm(player, ModAttachments.form(player).withScene(Optional.of(scene)));
    }

    /** Where the player stands. With a cradle that holds them they turn towards it, otherwise they keep looking where they look. */
    private static void start(ServerPlayer player, FormState form, SceneType type, @Nullable BlockPos machine) {
        float yaw = player.getYRot();
        if (machine != null && type.clamped) {
            Vec3 way = Vec3.atCenterOf(machine).subtract(player.position());
            yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90F;
        }
        start(player, form, type, machine, player.position(), yaw);
    }

    private static void startAt(ServerPlayer player, FormState form, SceneType type, BlockPos pad, SuitDock dock) {
        player.stopRiding();
        start(player, form, type, pad, dock.anchor(), dock.yaw());
    }

    static void start(ServerPlayer player, FormState form, SceneType type, @Nullable BlockPos machine, Vec3 anchor, float yaw) {
        ModAttachments.setForm(player, form.withScene(Optional.of(new Scene(type, player.level().getGameTime(), 0F, speed(form, type), anchor, Mth.wrapDegrees(yaw),
                Optional.ofNullable(machine), player.getRandom().nextInt()))));
    }

    /** Ends whatever runs, as if interrupted: unfinished means not worn. Nothing is ever lost. */
    public static void interrupt(ServerPlayer player) {
        Body.of(player).callUntil = -1;
        FormState form = ModAttachments.form(player);
        if (form.scene().isEmpty()) return;
        SceneType type = form.scene().get().type();
        if (type.kind == SceneType.Kind.NEUTRAL) {
            ModAttachments.setForm(player, form.withScene(Optional.empty()));
            if (type.surgical()) Implanting.interrupted(player, type);
        }
        else if (type == SceneType.STARLING_DRESS) bare(player, Calling.free(player, ModAttachments.wardrobe(player).suit())); // back onto its hooks, if they are still there
        else bare(player, null);
    }

    private static void finish(ServerPlayer player, FormState form, Scene scene) {
        boolean forwards = scene.rate() > 0F;
        if (scene.type().kind == SceneType.Kind.NEUTRAL || forwards == (scene.type().kind == SceneType.Kind.ON)) {
            ModAttachments.setForm(player, form.withScene(Optional.empty()));
            if (scene.type().surgical()) Implanting.finish(player, scene);
            if (scene.type() == SceneType.RIVET_DRESS && scene.machine().isPresent()) award(player, "riveted");
            if (scene.type() == SceneType.SYMBIOTE_FIRST_BOND && scene.machine().isPresent()) award(player, "second_skin");
            if (scene.type().suit() == FormType.STARLING && !ModAttachments.wardrobe(player).suit().isEmpty()) award(player, "murmuration");
            if (scene.type().suit() == FormType.STARLING && player.getExistingDataOrNull(ModAttachments.GUEST) != null) {
                player.sendOverlayMessage(Component.translatable("message.scultech.starling_link_hint", Component.keybind("key.scultech.upgrades")));
            }
        } else if (scene.type().suit() == FormType.STARLING) {
            ItemStack suit = ModAttachments.wardrobe(player).suit();
            if (player.level().getGameTime() - scene.start() < Calling.PATIENCE && Calling.loading(player, suit)) return; // the scene stays at its last frame and is asked again
            bare(player, Calling.free(player, suit));
            if (ModAttachments.form(player).stowed()) say(player, "starling_stays");
        } else {
            bare(player, scene.machine().map(pad -> dockAt(player, pad)).orElse(null));
        }
    }

    /** Takes off whatever is worn, at once. The suit goes to the dock if there is one, else it is folded up on the player's back. */
    private static void bare(ServerPlayer player, @Nullable SuitDock dock) {
        if (ModAttachments.form(player).deployed()) {
            Deploying.in(player);
            return;
        }
        Wardrobe wardrobe = ModAttachments.wardrobe(player);
        Vitals vitals = ModAttachments.vitals(player);
        // First forget, then hand over: whatever happens in between, there is never a second one.
        ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.empty()).withScene(Optional.empty()).withSuit(ItemStack.EMPTY, false));
        ModAttachments.setWardrobe(player, Wardrobe.EMPTY);
        ModAttachments.setVitals(player, vitals.withEnergy(0).withHeat(0F));
        ItemStack suit = wardrobe.suit().copy();
        if (!suit.isEmpty()) {
            suit.set(ModComponents.SUIT, Gantry.data(suit).withEnergy(vitals.energy()));
            if (dock == null || !dock.comeHome(suit)) stow(player, suit);
        }
        ArmourSwap.putOn(player, wardrobe.armour(), dock);
    }

    /** The pad in the player's feet block or the one below, or null. Not while jumping high above it: the scene would end at once. */
    private static @Nullable BlockPos padUnder(ServerPlayer player) {
        BlockPos feet = player.blockPosition();
        for (BlockPos pos : new BlockPos[] {feet, feet.below()}) {
            SuitDock dock = dockAt(player, pos);
            if (dock != null && player.position().closerThan(dock.anchor(), LEASH)) return pos;
        }
        return null;
    }

    private static @Nullable SuitDock dockAt(ServerPlayer player, BlockPos pos) {
        return player.level().getBlockEntity(pos) instanceof SuitDock dock ? dock : null;
    }

    /** Still held by the machine that is doing this? */
    private static boolean held(ServerPlayer player, Scene scene) {
        if (player.position().distanceToSqr(scene.anchor()) > LEASH * LEASH) return false;
        if (scene.type().surgical()) return Implanting.held(player, scene);
        if (scene.machine().isEmpty()) return true; // from the command
        BlockPos machine = scene.machine().get();
        return scene.type() == SceneType.SEVERANCE ? player.level().getBlockEntity(machine) instanceof SymbioteVessel
                : dockAt(player, machine) instanceof SuitDock dock && dock.intact();
    }

    // ---- Every tick ----

    /** Every server tick, every player. */
    static void tick(ServerPlayer player) {
        Implanting.tick(player, Body.of(player));
        if (!player.isAlive() || player.isSpectator()) {
            ModAttachments.setForm(player, ModAttachments.form(player).withFlight(FlightMode.NONE).withCutting(false).withShield(false));
            return;
        }
        Body body = Body.of(player);
        body.clock++;
        ModAttachments.form(player).scene().ifPresent(scene -> play(player, scene, body));
        Calling.tick(player, body);
        Deploying.tick(player, body);
        Flight.tick(player, body);
        Upkeep.tick(player, body);
        Nanobots.tick(player, body);
        FormAttributes.update(player);
    }

    private static void play(ServerPlayer player, Scene scene, Body body) {
        long now = player.level().getGameTime();
        body.follow(scene, now);
        if (scene.type().clamped && !held(player, scene)) {
            interrupt(player);
            return;
        }
        switch (scene.type()) {
            case SYMBIOTE_FIRST_BOND -> {
                for (int tick = 12; tick <= 27; tick += 5) {
                    if (body.passed(scene, tick)) hurt(player, 2F, 4F);
                }
            }
            case REFUSE_SUIT -> {
                if (body.passed(scene, 24)) {
                    say(player, "suit_refused");
                    if (scene.machine().isPresent()) award(player, "it_will_not_share");
                    hurt(player, 4F, 1F);
                }
            }
            case SEVERANCE -> {
                if (body.passed(scene, SEVERED)) scene.machine().ifPresent(cradle -> letGo(player, ModAttachments.form(player), cradle));
            }
            default -> {}
        }
        FormState form = ModAttachments.form(player); // the step above may have ended it
        if (scene.finished(now) && form.scene().isPresent()) finish(player, form, scene);
    }

    /** Damage that goes past armour but leaves at least this much health. */
    static void hurt(ServerPlayer player, float amount, float leave) {
        float damage = Math.min(amount, player.getHealth() - leave);
        if (damage <= 0F) return;
        player.damageCooldownTime = 0;
        player.hurtServer(player.level(), player.damageSources().starve(), damage);
    }

    // ---- Resources ----

    /** Pays for an ability in FE or mB, with the config factor. Free in creative. False, and nothing taken, if it is not affordable. */
    public static boolean spend(ServerPlayer player, int amount) {
        FormType worn = ModAttachments.form(player).worn().orElse(null);
        if (worn == null) return false;
        if (player.hasInfiniteMaterials()) return true;
        int price = (int) Math.round(amount * costFactor(worn));
        Vitals vitals = ModAttachments.vitals(player);
        if (vitals.amount(worn) < price) return false;
        ModAttachments.setVitals(player, vitals.withAmount(worn, vitals.amount(worn) - price));
        return true;
    }

    static double costFactor(FormType worn) {
        return (worn.isTech() ? ModConfig.SYNCED.energyCost : ModConfig.SYNCED.wornIchorCost).getAsDouble();
    }

    /** FE that fit into the suit this player wears, carries folded up or has inside. */
    public static int room(ServerPlayer player) {
        FormState form = ModAttachments.form(player);
        if (form.asleep()) {
            SuitData implant = Gantry.data(ModAttachments.implant(player).item());
            return Math.max(0, implant.capacity() - implant.energy());
        }
        if (!form.stowed() && form.worn().filter(FormType::isTech).isEmpty()) return 0;
        int energy = form.stowed() ? Gantry.data(ModAttachments.wardrobe(player).suit()).energy() : ModAttachments.vitals(player).energy();
        return Math.max(0, form.capacity(form.stowed() ? form.suit() : form.worn().orElseThrow()) - energy);
    }

    /** Into that suit. Not more than there is {@link #room} for. */
    public static void charge(ServerPlayer player, int amount) {
        amount = Math.min(amount, room(player));
        if (amount <= 0) return;
        FormState form = ModAttachments.form(player);
        if (form.asleep()) {
            Implanting.change(player, charged(ModAttachments.implant(player).item(), amount));
        } else if (form.stowed()) {
            Wardrobe wardrobe = ModAttachments.wardrobe(player);
            ModAttachments.setWardrobe(player, new Wardrobe(charged(wardrobe.suit(), amount), wardrobe.armour()));
        } else {
            Vitals vitals = ModAttachments.vitals(player);
            ModAttachments.setVitals(player, vitals.withEnergy(vitals.energy() + amount));
        }
    }

    private static ItemStack charged(ItemStack suit, int amount) {
        ItemStack fuller = suit.copy();
        SuitData data = Gantry.data(fuller);
        fuller.set(ModComponents.SUIT, data.withEnergy(data.energy() + amount));
        return fuller;
    }

    /** Gives the hosted symbiote ichor. Returns what did not fit. */
    public static int feed(ServerPlayer player, int amount) {
        Genome genome = ModAttachments.form(player).genome().orElse(null);
        if (genome == null) return amount;
        Vitals vitals = ModAttachments.vitals(player);
        int room = Math.clamp(genome.strain().form().capacity - vitals.ichor(), 0, amount);
        ModAttachments.setVitals(player, vitals.withIchor(vitals.ichor() + room));
        return amount - room;
    }

    /** Ichor for the reserve that buys upgrades. False if nothing lives here that could learn. */
    public static boolean nourish(ServerPlayer player, int mb) {
        FormState form = ModAttachments.form(player);
        if (form.genome().isEmpty() && form.host() != Host.FUSED) return false;
        Growth growth = ModAttachments.growth(player);
        learned(player, growth.withReserve((long) growth.reserve() + mb), 0);
        return true;
    }

    /** The symbiote or the sculk half of the suit learns this, or uses this one of its last upgrades from now on. False if it cannot. Free in creative. */
    public static boolean grow(ServerPlayer player, Upgrade upgrade) {
        FormState form = ModAttachments.form(player);
        if (!upgrade.fits(form) || !player.isAlive() || player.isSpectator()) return false;
        Growth growth = ModAttachments.growth(player);
        int power = 0;
        if (growth.learned().contains(upgrade)) {
            if (growth.has(upgrade)) return false;
            growth = growth.withActive(upgrade);
        } else {
            boolean free = player.hasInfiniteMaterials();
            int price = free ? 0 : upgrade.price();
            power = free ? 0 : upgrade.power();
            if (!growth.open(upgrade) || growth.reserve() < price) return false;
            if (upgrade.module != null && !form.modules().contains(upgrade.module) || power > 0 && Gantry.data(Implanting.current(player)).energy() < power) return false;
            growth = growth.withReserve(growth.reserve() - price).withLearned(upgrade);
            player.level().playSound(null, player, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.PLAYERS, 1F, 0.8F);
            player.level().sendParticles(ParticleTypes.SCULK_SOUL, player.getX(), player.getY(0.6), player.getZ(), 8, 0.35, 0.4, 0.35, 0.03);
        }
        learned(player, growth, power);
        return true;
    }

    /**  power FE that it costs the suit */
    private static void learned(ServerPlayer player, Growth growth, int power) {
        FormState form = ModAttachments.form(player);
        if (form.host() == Host.FUSED) {
            ItemStack suit = Implanting.current(player);
            suit.set(ModComponents.GROWTH, growth);
            SuitData data = Gantry.data(suit);
            suit.set(ModComponents.SUIT, data.withEnergy(data.energy() - power));
            Implanting.change(player, suit);
        } else {
            ModAttachments.setForm(player, form.withHost(form.host(), form.genome().map(genome -> genome.withGrowth(growth))));
        }
    }

    /** Tech only. At 100 the vents open and abilities lock for 60 ticks. Free in creative. */
    public static void heat(ServerPlayer player, float amount) {
        if (player.hasInfiniteMaterials() || !ModAttachments.form(player).worn().map(FormType::isTech).orElse(false)) return;
        Vitals vitals = ModAttachments.vitals(player).withHeat(ModAttachments.vitals(player).heat() + amount);
        ModAttachments.setVitals(player, vitals);
        if (vitals.heat() < 100F) return;
        if (ModAttachments.form(player).flies()) { // only the laser: nobody falls out of the sky for shooting
            ModAttachments.setVitals(player, vitals.withHeat(0F).withCooldown(Abilities.CUTTER, player.level().getGameTime(), Abilities.cooldown(player, Abilities.CUTTER)));
        } else {
            lock(player, VENT_TICKS);
        }
        player.level().playSound(null, player, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8F, 0.8F);
        player.level().sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(0.7), player.getZ(), 24, 0.35, 0.25, 0.35, 0.05);
    }

    /** No abilities for this long (power cut, open vents). */
    public static void lock(ServerPlayer player, int ticks) {
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withLock(player.level().getGameTime() + ticks));
    }

    // ---- Life and death ----

    /** Before the drops. A suit, worn or folded up, is treated like armour: dropped with everything else, or kept on with keepInventory. The Starling flies home or stays with its owner.
     * What lives in them goes back inside, before the armour it kept is dropped, and stays there, unless nobody will ever come back for it. */
    static void died(ServerPlayer player) {
        interrupt(player);
        FormState form = ModAttachments.form(player).withFlight(FlightMode.NONE).withCutting(false).withShield(false);
        ModAttachments.setForm(player, form);
        boolean suited = form.worn().map(FormType::isTech).orElse(false), keep = player.level().getGameRules().get(GameRules.KEEP_INVENTORY);
        if (form.worn().isPresent() && (!(suited && keep) || form.deployed())) bare(player, null);
        if (!keep && !stays(player)) handOut(player);
        if (form.host().implanted() && player.level().getServer().isHardcore()) ArmourSwap.give(player, Implanting.take(player));
        form = ModAttachments.form(player);
        Vitals vitals = ModAttachments.vitals(player);
        int ichor = 0;
        if (form.host() == Host.SYMBIOTE) {
            if (ModConfig.SYNCED.loseSymbioteOnDeath.getAsBoolean()) ModAttachments.setForm(player, form.withHost(Host.EMPTY, Optional.empty()));
            else ichor = Math.round(form.genome().orElseThrow().strain().form().capacity * SHOCK);
        }
        ModAttachments.setVitals(player, new Vitals(vitals.energy(), ichor, 0F, 0L, Map.of(), Math.min(vitals.nanobots(), Math.round(Nanobots.most(player) * SHOCK))));
    }

    /** The Starling of someone who just died: home if it is loaded and free, else it waits for them. False if it is no Starling, or nobody will ever come back for it. */
    private static boolean stays(ServerPlayer player) {
        if (!ModAttachments.form(player).carries(FormType.STARLING)) return false;
        boolean last = player.level().getServer().isHardcore();
        if (last) Calling.load(player);
        SuitDock home = Calling.free(player, ModAttachments.wardrobe(player).suit());
        if (home == null) return !last;
        ItemStack suit = unstow(player);
        if (!home.comeHome(suit)) stow(player, suit);
        return true;
    }

    // ---- For commands and tests ----

    /** Wears this at once, without a scene; null = nothing, and a real suit goes to the inventory. A suit that is not carried is made from nothing, a symbiote moves in if nobody lives there. False if refused. */
    public static boolean wear(ServerPlayer player, @Nullable FormType type) {
        interrupt(player);
        FormState form = ModAttachments.form(player);
        if (type == null) {
            if (form.worn().isPresent()) bare(player, null);
            handOut(player);
            return true;
        }
        if (form.worn().equals(Optional.of(type))) return true;
        if (type.implanted()) {
            if (!host(player, type, 0)) return false;
            Deploying.out(player, Gantry.data(ModAttachments.implant(player).item()).energy());
            return true;
        }
        if (type.isTech() ? form.host() != Host.EMPTY : form.host().implanted() || suited(form)) return false;
        if (!type.isTech() && !host(player, type, form.genome().map(Genome::colour).orElse(Genome.DEFAULT_COLOUR))) return false;
        if (ArmourSwap.cursed(player)) return false;
        if (form.worn().isPresent()) bare(player, null);
        List<ItemStack> armour = ArmourSwap.takeOff(player, null);
        if (type.isTech()) {
            ItemStack suit = carried(player, type);
            if (suit.isEmpty()) suit = Gantry.charged(type);
            putIn(player, suit, armour);
            ModAttachments.setForm(player, ModAttachments.form(player).withSuit(suit, false));
        } else {
            ModAttachments.setWardrobe(player, new Wardrobe(ItemStack.EMPTY, armour));
        }
        ModAttachments.setForm(player, ModAttachments.form(player).withWorn(Optional.of(type)));
        return true;
    }

    /** The suit of this kind that is with them. Another one is given to them as an item. */
    private static ItemStack carried(ServerPlayer player, FormType kind) {
        ItemStack suit = unstow(player);
        if (suit.isEmpty() || Gantry.data(suit).kind() == kind) return suit;
        Calling.forget(player, suit);
        ArmourSwap.give(player, suit);
        return ItemStack.EMPTY;
    }

    /** What to get rid of first. */
    private static String first(FormState form) {
        return form.host() == Host.FUSED ? "scultech_first" : "silt_first";
    }

    /** Worn or carried: either way no symbiote comes near. */
    private static boolean suited(FormState form) {
        return form.stowed() || form.worn().map(FormType::isTech).orElse(false);
    }

    /** Puts a well-fed symbiote into the player, or changes the one that is there, or puts in a charged SILT or SculTech suit. Null: whatever it is moves out, and such a suit is given to them. False if another one is in the way. */
    public static boolean host(ServerPlayer player, @Nullable FormType symbiote, int colour) {
        interrupt(player);
        FormState form = ModAttachments.form(player);
        boolean suited = suited(form);
        if (symbiote != null && symbiote.implanted()) {
            if (form.host() == symbiote.host()) return true;
            if (suited || form.host() != Host.EMPTY) return false;
            Implanting.put(player, Gantry.charged(symbiote));
            return true;
        }
        if (symbiote != null && (suited || symbiote.isTech() || form.host().implanted())) return false;
        if (form.worn().isPresent() && !suited) bare(player, null);
        form = ModAttachments.form(player);
        if (symbiote == null) {
            if (form.host() == Host.SYMBIOTE) moveOut(player);
            if (form.host().implanted()) ArmourSwap.give(player, Implanting.take(player));
            return true;
        }
        Strain strain = Strain.of(symbiote);
        if (form.host() == Host.EMPTY) ModAttachments.setVitals(player, ModAttachments.vitals(player).withIchor(symbiote.capacity));
        Genome genome = form.genome().filter(known -> known.strain() == strain).map(known -> known.withColour(colour)).orElseGet(() -> new Genome(strain, 1, colour));
        ModAttachments.setForm(player, form.withHost(Host.SYMBIOTE, Optional.of(genome)));
        return true;
    }

    /** Ends whatever is worn and whoever lives in the player, at once. A real suit goes to the player; a symbiote without a glass to go to is gone. */
    public static void clear(ServerPlayer player) {
        wear(player, null);
        host(player, null, 0);
    }

    /**
     * Plays any scene from any frame; rate 0 freezes it there. What it needs and is not there is only a prop: a suit seen in such a scene
     * vanishes with it. Uses the pad under the player or a cradle nearby if there is one. False if the one-form rule forbids it.
     */
    public static boolean rehearse(ServerPlayer player, SceneType type, float frame, float rate) {
        if (type.surgical()) {
            interrupt(player);
            return Implanting.rehearse(player, type) && rehearse(player, frame, rate);
        }
        if (type.suit() != null && type.suit().implanted()) {
            if (!wear(player, type.suit())) return false;
            start(player, ModAttachments.form(player), type, null);
            return rehearse(player, frame, rate);
        }
        FormState form = ModAttachments.form(player);
        boolean suited = suited(form);
        boolean tech = type.suit() != null;
        if (tech ? form.host() != Host.EMPTY : suited && type != SceneType.REFUSE_SYMBIOTE) return false;
        if (!tech && type != SceneType.REFUSE_SYMBIOTE && form.host().implanted()) return false;
        if (!tech && type != SceneType.REFUSE_SYMBIOTE && form.host() == Host.EMPTY) {
            host(player, FormType.REAVER, Genome.DEFAULT_COLOUR);
        }
        if (type.kind == SceneType.Kind.NEUTRAL && type != SceneType.REFUSE_SYMBIOTE) wear(player, null);
        if (tech && ModAttachments.form(player).worn().filter(worn -> worn != type.suit()).isPresent()) wear(player, null);
        form = ModAttachments.form(player);
        if (type.kind != SceneType.Kind.NEUTRAL && form.worn().isEmpty()) {
            if (ArmourSwap.cursed(player)) return false;
            FormType worn = tech ? type.suit() : form.genome().orElseThrow().strain().form();
            ItemStack carried = tech ? carried(player, worn) : unstow(player);
            List<ItemStack> armour = ArmourSwap.takeOff(player, null);
            if (carried.isEmpty()) {
                ModAttachments.setWardrobe(player, new Wardrobe(ItemStack.EMPTY, armour));
                if (tech) ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(worn.capacity));
            } else {
                putIn(player, carried, armour); // a real one is no prop
            }
            form = form.withSuit(carried, false);
            form = form.withWorn(Optional.of(worn));
        }
        BlockPos pad = padUnder(player);
        if (pad != null && type.clamped && type != SceneType.SEVERANCE) {
            startAt(player, form, type, pad, dockAt(player, pad));
        } else if (type.suit() == FormType.STARLING) {
            start(player, form, type, null, Calling.from(player, null).add(Vec3.directionFromRotation(0F, player.getYRot() + 40F).scale(24)), player.getYRot());
        } else {
            start(player, form, type, type.clamped && type != SceneType.SEVERANCE ? null : cradleNear(player));
        }
        return rehearse(player, frame, rate);
    }

    /** What was just started, from this frame on. */
    private static boolean rehearse(ServerPlayer player, float frame, float rate) {
        long now = player.level().getGameTime();
        Scene started = ModAttachments.form(player).scene().orElseThrow(), scene = started.frozenAt(now, Math.clamp(frame, 0F, started.type().length));
        setScene(player, rate == 0F ? scene : scene.withRate(now, rate * speed()));
        return true;
    }

    private static @Nullable BlockPos cradleNear(ServerPlayer player) {
        BlockPos feet = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-4, -1, -4), feet.offset(4, 1, 4))) {
            if (player.level().getBlockEntity(pos) instanceof SymbioteVessel) return pos.immutable();
        }
        return null;
    }

    // ---- Words ----

    public static void say(ServerPlayer player, String message) {
        player.sendOverlayMessage(Component.translatable("message.scultech." + message));
    }

    /** Grants everything that is missing for the advancement scultech:NAME. Does nothing if there is none. */
    public static void award(ServerPlayer player, String advancement) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(SculTech.id(advancement));
        if (holder == null) return;
        for (String criterion : player.getAdvancements().getOrStartProgress(holder).getRemainingCriteria()) {
            player.getAdvancements().award(holder, criterion);
        }
    }
}
