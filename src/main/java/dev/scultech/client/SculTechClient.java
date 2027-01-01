package dev.scultech.client;

import dev.scultech.SculTech;
import dev.scultech.client.ability.AbilityClient;
import dev.scultech.client.ability.BroodRenderer;
import dev.scultech.client.cradle.CradleClient;
import dev.scultech.client.gantry.GantryClient;
import dev.scultech.client.fusion.ChamberClient;
import dev.scultech.client.silt.SiltClient;
import dev.scultech.client.guide.GuideClient;
import dev.scultech.client.hud.HudClient;
import dev.scultech.client.logistics.IchorClient;
import dev.scultech.client.logistics.NodeClient;
import dev.scultech.client.logistics.NodeScreenClient;
import dev.scultech.client.logistics.ResonatorView;
import dev.scultech.client.logistics.PipeClient;
import dev.scultech.client.machine.MachinesClient;
import dev.scultech.client.render.FirstPersonForms;
import dev.scultech.client.render.FormLayer;
import dev.scultech.client.render.FormRenderers;
import dev.scultech.client.render.FormStateModifier;
import dev.scultech.client.render.SceneBeats;
import dev.scultech.client.render.SceneCamera;
import dev.scultech.client.render.ThreatSense;
import dev.scultech.client.render.starling.Flying;
import dev.scultech.client.research.ResearcherClient;
import dev.scultech.form.FormState;
import dev.scultech.form.FormType;
import dev.scultech.registry.ModAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Second entry point of the same mod, only constructed on a physical client. Other client classes use @EventBusSubscriber. */
@Mod(value = SculTech.MODID, dist = Dist.CLIENT)
public final class SculTechClient {
    public SculTechClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        modBus.addListener((RegisterRenderStateModifiersEvent event) -> event.registerAvatarEntityModifier(new FormStateModifier()));
        modBus.addListener(SculTechClient::addLayers);
        GantryClient.register(modBus);
        SiltClient.register(modBus);
        ChamberClient.register(modBus);
        MachinesClient.register(modBus);
        CradleClient.register(modBus);
        ResearcherClient.register(modBus);
        AbilityClient.register(modBus);
        BroodRenderer.register(modBus);
        HudClient.register(modBus);
        GuideClient.register(modBus);
        NodeClient.register(modBus);
        NodeScreenClient.register(modBus);
        ResonatorView.register(modBus);
        PipeClient.register(modBus);
        IchorClient.register(modBus);

        NeoForge.EVENT_BUS.addListener(FirstPersonForms::onRenderArm);
        NeoForge.EVENT_BUS.addListener(FirstPersonForms::onRenderHand);
        NeoForge.EVENT_BUS.addListener(SceneCamera::onAngles);
        NeoForge.EVENT_BUS.addListener(SceneCamera::onDistance);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SculTechClient::beforePlayer);
        NeoForge.EVENT_BUS.addListener(SculTechClient::afterPlayer);
        NeoForge.EVENT_BUS.addListener(SculTechClient::tick);
        NeoForge.EVENT_BUS.addListener(WarmUp::run);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> {
            SceneCamera.stop();
            SceneBeats.clear();
            ThreatSense.clear();
            Flying.clear();
            dev.scultech.client.render.silt.SiltMotion.clear();
            dev.scultech.client.render.starling.Shrikes.clear();
        });
    }

    private static void addLayers(EntityRenderersEvent.AddLayers event) {
        FormRenderers.RIVET.bake(event.getEntityModels());
        FormRenderers.STARLING.bake(event.getEntityModels());
        FormRenderers.SILT.bake(event.getEntityModels());
        FormRenderers.SCULTECH.bake(event.getEntityModels());
        FormRenderers.SYMBIOTE.bake(event.getEntityModels());
        for (PlayerModelType type : event.getSkins()) {
            AvatarRenderer<?> renderer = event.getPlayerRenderer(type);
            if (renderer != null) renderer.addLayer(new FormLayer(renderer, type == PlayerModelType.SLIM));
        }
    }

    private static void beforePlayer(RenderPlayerEvent.Pre<?> event) {
        Flying.before(event);
    }

    private static void afterPlayer(RenderPlayerEvent.Post<?> event) {
        Flying.after();
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.isPaused()) return;
        for (Player player : minecraft.level.players()) {
            SceneBeats.tick(minecraft.level, player);
            FormState form = ModAttachments.form(player);
            if (form.worn().isPresent() && (form.worn().get().path == FormType.Path.SYMBIOTE || form.wears(FormType.SCULTECH))) ThreatSense.tick(player);
        }
        Flying.tick(minecraft.level);
        dev.scultech.client.render.silt.SiltMotion.tick(minecraft.level);
        SceneCamera.tick(minecraft.player);
    }
}
