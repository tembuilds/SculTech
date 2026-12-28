package dev.scultech.visualtest;

import com.mojang.authlib.GameProfile;
import dev.scultech.form.FormState;
import dev.scultech.registry.ModAttachments;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;

/** Somebody who only exists on this client, in a bright magenta skin with everything on that a skin can have, held in one pose. */
public final class Dummy extends RemotePlayer {
    private static final int FIRST = -7000;
    private static final ClientAsset.Texture MAGENTA = new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath("scultechtest", "entity/magenta"));

    private final PlayerSkin skin;
    private final Consumer<Dummy> everyTick;
    private boolean rides;

    private Dummy(Minecraft mc, int number, PlayerModelType model, Consumer<Dummy> everyTick) {
        super(mc.level, new GameProfile(new UUID(77, number), "Dummy" + number));
        skin = PlayerSkin.insecure(MAGENTA, null, null, model);
        this.everyTick = everyTick;
        setId(FIRST - number);
        getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0x7F);
    }

    /** At x, z from the middle of the row; faces north, where the camera is. */
    public static Dummy add(Minecraft mc, int number, double x, double z, PlayerModelType model, FormState form, Consumer<Dummy> everyTick) {
        Dummy dummy = new Dummy(mc, number, model, everyTick);
        dummy.snapTo(x, -60, z, 180F, 0F);
        dummy.look(180F, 0F);
        dummy.setData(ModAttachments.FORM, form);
        mc.level.addEntity(dummy);
        everyTick.accept(dummy);
        return dummy;
    }

    public static void clear(Minecraft mc) {
        for (int i = 0; i < 64; i++) mc.level.removeEntity(FIRST - i, Entity.RemovalReason.DISCARDED);
    }

    public void look(float yaw, float pitch) {
        setYHeadRot(yaw);
        yHeadRotO = yaw;
        setXRot(pitch);
        xRotO = pitch;
        setYBodyRot(180F);
        yBodyRotO = 180F;
    }

    public void walk(float position) {
        walkAnimation.stop();
        walkAnimation.update(position, 1F, 1F);
        walkAnimation.update(1F, 1F, 1F);
    }

    /** Draws a bow, holds up a shield. */
    public void use(ItemStack stack, InteractionHand hand) {
        if (isUsingItem()) return;
        setItemInHand(hand, stack);
        getEntityData().set(DATA_LIVING_ENTITY_FLAGS, (byte) (hand == InteractionHand.MAIN_HAND ? 1 : 3));
    }

    /** Sits as on a horse, without one. */
    public void ride() {
        rides = true;
    }

    @Override
    public boolean isPassenger() {
        return rides || super.isPassenger();
    }

    public void glide() {
        setSharedFlag(7, true);
    }

    @Override
    public PlayerSkin getSkin() {
        return skin;
    }

    @Override
    public void tick() {
        super.tick();
        everyTick.accept(this);
    }

    @Override
    public void calculateEntityAnimation(boolean useY) {}
}
