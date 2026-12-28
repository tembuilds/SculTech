package dev.scultech.guide;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class GuideBookItem extends Item {
    /** Set by the client, so that a server never meets a screen class. */
    public static Runnable opener = () -> {};

    public GuideBookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) opener.run();
        return InteractionResult.SUCCESS;
    }
}
