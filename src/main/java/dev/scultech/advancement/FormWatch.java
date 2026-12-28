package dev.scultech.advancement;

import dev.scultech.SculTech;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.form.Scene;
import dev.scultech.form.SceneType;
import dev.scultech.gantry.Gantry;
import dev.scultech.gantry.GantryPadBlockEntity;
import dev.scultech.registry.ModAttachments;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Watches the state of every player, so that no other part of the mod has to know about advancements. Scenes started by command have no machine and do not count. */
@EventBusSubscriber(modid = SculTech.MODID)
final class FormWatch {
    /** From how far away one can call a suit one's own work. */
    private static final double WORKSHOP = 16;
    private static final Map<ServerPlayer, Scene> LAST = new WeakHashMap<>();

    /** Before the rules of the forms, which may end a scene in the same tick. Without a priority the order would depend on the operating system. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        FormState form = ModAttachments.form(player);
        Scene now = form.scene().filter(scene -> scene.machine().isPresent()).orElse(null);
        Scene before = now == null ? LAST.remove(player) : LAST.put(player, now);
        if (now != null) {
            boolean refused = now.type() == SceneType.REFUSE_SYMBIOTE || now.type() == SceneType.REFUSE_SUIT && now.frame(player.level().getGameTime(), 0F) >= 24F;
            if (refused && (before == null || before.type() == now.type())) ModTriggers.refused(player);
        } else if (before != null && form.ready()) { // an interrupted one ends bare
            boolean tech = form.worn().filter(FormType::isTech).isPresent();
            if (before.type() == SceneType.RIVET_DRESS && tech) ModTriggers.dressed(player);
            if (before.type() == SceneType.SYMBIOTE_FIRST_BOND && !tech) ModTriggers.bonded(player);
        }
        if (player.tickCount % 20 == 0 && !done(player, "some_assembly_required") && finishedSuitNear(player)) ModTriggers.finishedSuit(player);
    }

    private static boolean done(ServerPlayer player, String advancement) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(SculTech.id(advancement));
        return holder == null || player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** In the inventory, or still hanging on its pad. */
    private static boolean finishedSuitNear(ServerPlayer player) {
        for (ItemStack stack : player.getInventory()) {
            if (finished(stack)) return true;
        }
        int x = player.blockPosition().getX() >> 4, z = player.blockPosition().getZ() >> 4;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                LevelChunk chunk = player.level().getChunkSource().getChunkNow(x + i, z + j);
                if (chunk == null) continue;
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof GantryPadBlockEntity pad && finished(pad.suit()) && pad.getBlockPos().closerToCenterThan(player.position(), WORKSHOP)) return true;
                }
            }
        }
        return false;
    }

    private static boolean finished(ItemStack stack) {
        return Gantry.isSuit(stack) && Gantry.data(stack).finished();
    }

    private FormWatch() {}
}
