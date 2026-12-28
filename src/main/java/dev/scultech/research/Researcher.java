package dev.scultech.research;

import dev.scultech.ModConfig;
import dev.scultech.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import dev.scultech.SculTech;
import dev.scultech.form.Strain;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Sculk researcher, gene vial and DNA sample: where the strand of a symbiote comes from. */
public final class Researcher {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculTech.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculTech.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SculTech.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SculTech.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SculTech.MODID);

    public static final DeferredBlock<ResearcherBlock> BLOCK = BLOCKS.registerBlock("sculk_researcher", ResearcherBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.SAND).strength(2.5F, 6F).sound(BlockSoundSets.BONE_BLOCK).noOcclusion()
                    .lightLevel(state -> state.getValue(ResearcherBlock.LIT) ? 7 : 0));
    public static final DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ResearcherBlockEntity>> ENTITY = BLOCK_ENTITIES.register("sculk_researcher",
            () -> new BlockEntityType<>(ResearcherBlockEntity::new, BLOCK.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<ResearcherMenu>> MENU = MENUS.register("sculk_researcher",
            () -> new MenuType<>(ResearcherMenu::new, FeatureFlags.DEFAULT_FLAGS));

    /** On a gene vial, once a strand is chosen. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Research>> RESEARCH = COMPONENTS.registerComponentType("research",
            b -> b.persistent(Research.CODEC).networkSynchronized(Research.STREAM_CODEC).ignoreSwapAnimation());
    /** On every DNA sample. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Strain>> STRAND = COMPONENTS.registerComponentType("strand",
            b -> b.persistent(Strain.CODEC).networkSynchronized(Strain.STREAM_CODEC));

    public static final DeferredItem<Item> GENE_VIAL = ITEMS.registerItem("gene_vial", VialItem::new, () -> new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> DNA_SAMPLE = ITEMS.registerItem("dna_sample", SampleItem::new, () -> new Item.Properties().stacksTo(16));

    public static ItemStack sample(Strain strain) {
        ItemStack sample = new ItemStack(DNA_SAMPLE.get());
        sample.set(STRAND, strain);
        return sample;
    }

    /** The strands a player has finished research on. Synced to the player themselves only. */
    private static final DeferredRegister<AttachmentType<?>> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, SculTech.MODID);
    private static final Supplier<AttachmentType<List<Strain>>> LEARNED = TYPES.register("researched",
            () -> AttachmentType.<List<Strain>>builder(() -> List.of()).serialize(Strain.CODEC.listOf().fieldOf("strands")).copyOnDeath()
                    .sync((holder, to) -> holder == to, Strain.STREAM_CODEC.apply(ByteBufCodecs.list())).build());

    /** They have read how a dish works. Synced to the player themselves only. */
    private static final Supplier<AttachmentType<Boolean>> BRIEFED = TYPES.register("research_briefed",
            () -> AttachmentType.builder(() -> false).serialize(com.mojang.serialization.Codec.BOOL.fieldOf("read")).copyOnDeath().sync((holder, to) -> holder == to, ByteBufCodecs.BOOL).build());

    public static boolean briefed(Player player) {
        return Boolean.TRUE.equals(player.getExistingDataOrNull(BRIEFED));
    }

    public static void brief(Player player) {
        if (!briefed(player)) player.setData(BRIEFED, true);
    }

    /** Also true for the strand a player hosts: it was found out before there was a list. */
    public static boolean learned(Player player, Strain strain) {
        List<Strain> learned = player.getExistingDataOrNull(LEARNED);
        return learned != null && learned.contains(strain) || ModAttachments.form(player).genome().filter(genome -> genome.strain() == strain).isPresent();
    }

    public static void learn(Player player, Strain strain) {
        List<Strain> learned = player.getExistingDataOrNull(LEARNED);
        if (learned != null && learned.contains(strain)) return;
        List<Strain> more = new ArrayList<>(learned == null ? List.of() : learned);
        more.add(strain);
        player.setData(LEARNED, List.copyOf(more));
    }

    /** Enough levels for one more hint? On both sides. */
    public static boolean canPay(Player player) {
        return player.hasInfiniteMaterials() || player.experienceLevel >= ModConfig.SYNCED.researchHint.getAsInt();
    }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        COMPONENTS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
    }

    private Researcher() {}
}
