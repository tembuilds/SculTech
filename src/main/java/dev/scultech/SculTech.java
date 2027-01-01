package dev.scultech;

import com.mojang.logging.LogUtils;
import dev.scultech.form.Calling;
import dev.scultech.ability.Abilities;
import dev.scultech.cradle.Cradle;
import dev.scultech.creative.CreativeSources;
import dev.scultech.gantry.Gantry;
import dev.scultech.guide.Guide;
import dev.scultech.logistics.Logistics;
import dev.scultech.machine.Components;
import dev.scultech.machine.Machines;
import dev.scultech.registry.ModAttachments;
import dev.scultech.registry.ModComponents;
import dev.scultech.registry.ModTab;
import dev.scultech.research.Researcher;
import dev.scultech.fusion.Chamber;
import dev.scultech.silt.Silt;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(SculTech.MODID)
public class SculTech {
    public static final String MODID = "scultech";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SculTech(IEventBus modBus, ModContainer container) {
        ModAttachments.TYPES.register(modBus);
        ModComponents.TYPES.register(modBus);
        ModTab.TABS.register(modBus);
        Machines.register(modBus);
        Components.register(modBus);
        Gantry.register(modBus);
        Silt.register(modBus);
        Chamber.register(modBus);
        Cradle.register(modBus);
        Researcher.register(modBus);
        CreativeSources.register(modBus);
        Abilities.register(modBus);
        Calling.register(modBus);
        Guide.register(modBus);
        Logistics.register(modBus);
        ModConfig.register(modBus, container);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
