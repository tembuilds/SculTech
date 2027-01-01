package dev.scultech.form;

import dev.scultech.ModConfig;
import dev.scultech.gantry.Gantry;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Prediction;
import org.jspecify.annotations.Nullable;

/**
 * The SILT or the SculTech suit on its way between its machine and the player it lives in. While they are held there nothing has changed yet: parts, FE and
 * implant change places in one step in the last tick, so whatever ends it earlier costs nothing. Then both sides are written to disk at once,
 * the one that gives last: a crash in between can leave a second one, which the table throws away, but never none.
 */
public final class Implanting {
    /** Whether someone can lie down now, and if not, why. In the order in which it is checked. */
    public enum Answer {
        READY, BUSY, HOSTING, DEPLOYED, SUITED, FULL, MISSING, NO_POWER, NO_ROOM, FUSED, SILT, BROKEN;

        /** Under "message.scultech.MACHINE." and "gui.scultech.MACHINE.status.". */
        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private Implanting() {}

    /** Both sides: a SILT lives in them. */
    public static boolean hosts(Player player) {
        return ModAttachments.form(player).host() == Host.NANITES;
    }

    /** One that this table works with lives in them. */
    private static boolean hosts(Player player, ImplantTable table) {
        return ModAttachments.form(player).host() == table.kind().host();
    }

    /** What the table would do with this player: take theirs out, or put one in. */
    public static SceneType next(Player player, ImplantTable table) {
        boolean out = hosts(player, table);
        return table.kind() == FormType.SILT ? out ? SceneType.EXTRACT : SceneType.IMPLANT : out ? SceneType.SCULTECH_PART : SceneType.SCULTECH_JOIN;
    }

    public static Answer answer(ServerPlayer player, ImplantTable table) {
        FormState form = ModAttachments.form(player);
        if (!table.intact()) return Answer.BROKEN;
        if (form.scene().isPresent() || table.taken(player)) return Answer.BUSY;
        if (form.host() == Host.SYMBIOTE) return Answer.HOSTING;
        if (form.host().implanted() && !hosts(player, table)) return form.host() == Host.FUSED ? Answer.FUSED : Answer.SILT;
        if (form.wears(table.kind())) return Answer.DEPLOYED;
        if (form.worn().isPresent() || form.stowed()) return Answer.SUITED;
        if (hosts(player, table)) return table.holdsImplant() ? Answer.FULL : room(player, table);
        if (!table.holdsImplant() && !table.stocked()) return Answer.MISSING;
        return table.powered(player) ? room(player, table) : Answer.NO_POWER;
    }

    /** They have to be able to stand up again. */
    private static Answer room(ServerPlayer player, ImplantTable table) {
        AABB standing = player.getDimensions(Pose.STANDING).makeBoundingBox(table.anchor()).deflate(1.0E-4);
        return player.level().noCollision(player, standing) ? Answer.READY : Answer.NO_ROOM;
    }

    /** From the button in the table's screen: down onto it, or told why not. */
    public static boolean lieDown(ServerPlayer player, BlockPos pos, ImplantTable table) {
        if (!player.isAlive() || player.isSpectator() || player.isSleeping()) return false;
        Answer answer = answer(player, table);
        if (answer != Answer.READY) {
            Forms.say(player, table.key() + "." + answer.key());
            return false;
        }
        player.closeContainer();
        SceneType type = next(player, table);
        lay(player, type, pos, table);
        if (type == SceneType.IMPLANT && table.holdsImplant()) { // nothing to make: twice as fast
            Scene scene = ModAttachments.form(player).scene().orElseThrow();
            Forms.setScene(player, scene.withRate(player.level().getGameTime(), scene.rate() * 2F));
        }
        return true;
    }

    private static void lay(ServerPlayer player, SceneType type, BlockPos pos, ImplantTable table) {
        player.stopRiding();
        player.teleportTo(table.anchor().x, table.anchor().y, table.anchor().z);
        Forms.start(player, ModAttachments.form(player), type, pos.immutable(), table.anchor(), table.yaw());
    }

    private static @Nullable ImplantTable tableAt(ServerPlayer player, Scene scene) {
        return scene.machine().isPresent() && player.level().getBlockEntity(scene.machine().get()) instanceof ImplantTable table ? table : null;
    }

    /** Asked every tick. */
    static boolean held(ServerPlayer player, Scene scene) {
        ImplantTable table = tableAt(player, scene);
        return table != null && table.intact() && (scene.rate() == 0F || !scene.type().entering() || table.powered(player));
    }

    /** Lying down, and up again as soon as it is over. Sneaking stops it, once the key was up: they may have come sneaking. */
    static void tick(ServerPlayer player, Body body) {
        if (!Gantry.data(ModAttachments.implant(player).item()).returns().isEmpty()) {
            ItemStack implant = current(player);
            giveBack(player, implant);
            change(player, implant);
        }
        Scene scene = ModAttachments.form(player).scene().filter(running -> running.type().surgical()).orElse(null);
        if (scene == null) {
            if (body.lying) {
                player.setForcedPose(null);
                player.setPose(Pose.STANDING); // or they stay flat where nothing fits, see Player.updatePlayerPose
            }
            body.lying = false;
            return;
        }
        if (!body.lying) body.sneakReleased = false;
        body.lying = true;
        if (scene.type().lies()) player.setForcedPose(Pose.SLEEPING);
        if (!player.isShiftKeyDown()) body.sneakReleased = true;
        else if (body.sneakReleased) Forms.interrupt(player);
    }

    /** Nothing has happened, and that is all there is to say. */
    static void interrupted(ServerPlayer player, SceneType type) {
        Forms.say(player, (type.lies() ? "fabricator" : "chamber") + (type.entering() ? ".stopped" : ".stopped_out"));
    }

    /** The last tick. The scene is over already. */
    static void finish(ServerPlayer player, Scene scene) {
        ImplantTable table = tableAt(player, scene);
        if (table == null || !table.intact()) return;
        if (scene.type().entering()) {
            ItemStack implant = ModAttachments.form(player).host() == Host.EMPTY ? table.assemble(player) : ItemStack.EMPTY;
            if (implant.isEmpty()) {
                interrupted(player, scene.type());
                return;
            }
            put(player, implant);
            Forms.save(player);
            table.save();
            Forms.say(player, table.key() + ".done");
            Forms.award(player, table.kind() == FormType.SILT ? "grain_by_grain" : "concord");
        } else {
            ItemStack implant = packed(player);
            if (implant.isEmpty() || !table.receive(implant)) {
                interrupted(player, scene.type());
                return;
            }
            take(player);
            table.save();
            Forms.save(player);
            Forms.say(player, table.key() + ".out");
        }
    }

    // ---- what lives in them

    /** Right-clicked in creative: at once, out of this stack. False if something else lives in them, or a suit is in the way. */
    public static boolean settle(ServerPlayer player, ItemStack implant) {
        FormState form = ModAttachments.form(player);
        if (form.host() != Host.EMPTY || form.worn().isPresent() || form.stowed() || form.scene().isPresent()) return false;
        put(player, implant.split(1));
        return true;
    }

    /** Moves in. Only where nothing lives yet. */
    static void put(ServerPlayer player, ItemStack implant) {
        SuitData data = Gantry.data(implant);
        if (data.id().isEmpty()) implant.set(ModComponents.SUIT, data.withSections(0)); // gets its id
        if (data.kind() == FormType.SILT) ModAttachments.setVitals(player, ModAttachments.vitals(player).withNanobots(Nanobots.in(implant)));
        implant.remove(ModComponents.NANOBOTS);
        ModAttachments.setImplant(player, new Implant(implant, Map.of()));
        ModAttachments.setForm(player, ModAttachments.form(player).withHost(data.kind().host(), Optional.empty()).withSuit(implant, false));
    }

    /** Moves out: forgotten here first, then handed over. Empty if there is none. Whoever wears it is bare again, with their armour on. */
    static ItemStack take(ServerPlayer player) {
        if (ModAttachments.form(player).deployed()) Deploying.in(player);
        ItemStack implant = packed(player);
        ModAttachments.setForm(player, ModAttachments.form(player).withHost(Host.EMPTY, Optional.empty()).withSuit(ItemStack.EMPTY, false).withSwarm(FormState.WHOLE));
        ModAttachments.setImplant(player, Implant.EMPTY);
        ModAttachments.setVitals(player, ModAttachments.vitals(player).withNanobots(0));
        return implant;
    }

    /** As the item it would be outside of them. */
    private static ItemStack packed(ServerPlayer player) {
        ItemStack implant = current(player);
        if (Gantry.data(implant).kind() == FormType.SILT) Nanobots.pack(implant, ModAttachments.vitals(player).nanobots());
        return implant;
    }

    /** What lives in them, with the energy it has now, deployed or not. A copy. */
    public static ItemStack current(ServerPlayer player) {
        ItemStack implant = ModAttachments.implant(player).item().copy();
        if (ModAttachments.form(player).deployed()) implant.set(ModComponents.SUIT, Gantry.data(implant).withEnergy(ModAttachments.vitals(player).energy()));
        return implant;
    }

    /** The same one with other modules, colours or energy: {@link #current}, changed. */
    public static void change(ServerPlayer player, ItemStack implant) {
        if (!ModAttachments.form(player).host().implanted() || implant.isEmpty()) return;
        if (ModAttachments.form(player).deployed()) {
            implant = implant.copy();
            SuitData data = Gantry.data(implant);
            ModAttachments.setVitals(player, ModAttachments.vitals(player).withEnergy(data.energy()));
            implant.set(ModComponents.SUIT, data.withEnergy(0));
        }
        ModAttachments.setImplant(player, ModAttachments.implant(player).withItem(implant));
        ModAttachments.setForm(player, ModAttachments.form(player).withSuit(implant, false));
    }

    /** Modules that no longer fit since an update go to whoever has it. Changes this stack. */
    public static void giveBack(ServerPlayer player, ItemStack implant) {
        SuitData data = Gantry.data(implant);
        if (data.returns().isEmpty()) return;
        implant.set(ModComponents.SUIT, data.withoutReturns());
        for (SuitModule module : data.returns()) {
            ItemStack item = new ItemStack(Gantry.MODULES.get(module).get());
            player.sendSystemMessage(Component.translatable("message.scultech.module_returned", item.getHoverName()));
            if (!player.getInventory().add(item)) player.drop(item, false, Prediction.SERVER_ONLY);
        }
    }

    /** FE for a new one, or for one that was taken out. */
    public static int price(boolean again) {
        return (again ? ModConfig.SYNCED.implantAgainCost : ModConfig.SYNCED.implantCost).get();
    }

    // ---- for commands

    /** Plays it on the nearest table, whatever is in there. False without one, or if a suit or a symbiote is in the way. */
    static boolean rehearse(ServerPlayer player, SceneType type) {
        FormState form = ModAttachments.form(player);
        FormType kind = type.lies() ? FormType.SILT : FormType.SCULTECH;
        if (form.wears(kind)) Deploying.in(player);
        else if (form.host() != Host.EMPTY && form.host() != kind.host() || form.worn().isPresent() || form.stowed()) return false;
        BlockPos feet = player.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-4, -2, -4), feet.offset(4, 2, 4))) {
            if (!(player.level().getBlockEntity(pos) instanceof ImplantTable table) || table.kind() != kind) continue;
            if (table.taken(player)) return false;
            lay(player, type, pos, table);
            return true;
        }
        return false;
    }
}
