package dev.scultech.visualtest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** Finds what the game does not log, or logs only when it is drawn. Call it in a world: items have no components before that. */
final class AssetAudit {
    private AssetAudit() {}

    static List<String> run(Minecraft mc, String namespace) {
        List<String> problems = new ArrayList<>();
        Language language = Language.getInstance();

        BlockStateModelSet blockModels = mc.getModelManager().getBlockStateModelSet();
        BlockStateModel missingBlock = blockModels.missingModel();
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(namespace)) {
                continue;
            }
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (state.getRenderShape() == RenderShape.MODEL && blockModels.get(state) == missingBlock) {
                    problems.add("missing block model: " + state);
                }
            }
            translated(problems, language, block.getDescriptionId());
        }

        ItemModel missingItem = mc.getModelManager().getMissingModels().item();
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(namespace)) {
                continue;
            }
            Identifier model = item.components().get(DataComponents.ITEM_MODEL);
            if (model == null || mc.getModelManager().getItemModel(model) == missingItem) {
                problems.add("missing item model: " + id + " -> " + model);
            }
            translated(problems, language, item.getDescriptionId());
            Equippable equippable = item.components().get(DataComponents.EQUIPPABLE);
            if (equippable != null) {
                equippable.assetId().ifPresent(asset -> equipment(problems, mc, id, asset.identifier()));
            }
        }

        BuiltInRegistries.ENTITY_TYPE.keySet().stream().filter(id -> id.getNamespace().equals(namespace))
                .forEach(id -> translated(problems, language, BuiltInRegistries.ENTITY_TYPE.getValue(id).getDescriptionId()));
        EntityRenderers.collectMissingEntityRenderers().stream()
                .filter(key -> key.identifier().getNamespace().equals(namespace))
                .forEach(key -> problems.add("no entity renderer: " + key.identifier()));
        for (MenuType<?> menu : BuiltInRegistries.MENU) {
            if (BuiltInRegistries.MENU.getKey(menu).getNamespace().equals(namespace) && MenuScreens.getConstructor(menu) == null) {
                problems.add("no screen for menu: " + BuiltInRegistries.MENU.getKey(menu));
            }
        }
        BuiltInRegistries.SOUND_EVENT.keySet().stream()
                .filter(id -> id.getNamespace().equals(namespace) && mc.getSoundManager().getSoundEvent(id) == null)
                .forEach(id -> problems.add("sound event not in sounds.json: " + id));
        return problems;
    }

    /** Use this for every texture that is named in code (entity, layer, GUI): the game shows purple squares without a log line. */
    static void texture(List<String> problems, Minecraft mc, Identifier texture) {
        if (mc.getResourceManager().getResource(texture).isEmpty()) {
            problems.add("missing texture: " + texture);
        }
    }

    private static void translated(List<String> problems, Language language, String key) {
        if (!language.has(key)) {
            problems.add("no translation: " + key);
        }
    }

    private static void equipment(List<String> problems, Minecraft mc, Identifier item, Identifier asset) {
        Identifier file = asset.withPath(path -> "equipment/" + path + ".json");
        Optional<Resource> resource = mc.getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            problems.add("missing equipment asset: " + item + " -> " + file);
            return;
        }
        try (Reader reader = resource.get().openAsReader()) {
            JsonElement json = JsonParser.parseReader(reader);
            EquipmentClientInfo.CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(error -> problems.add("bad equipment asset " + file + ": " + error))
                    .ifPresent(info -> info.layers().forEach((type, layers) ->
                            layers.forEach(layer -> texture(problems, mc, layer.getTextureLocation(type)))));
        } catch (IOException | RuntimeException e) {
            problems.add("unreadable equipment asset " + file + ": " + e);
        }
    }
}
