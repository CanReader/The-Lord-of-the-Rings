package lotr;

import java.util.List;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(LOTR.MODID)
public class LOTR {
    public static final String MODID = "lotr";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    // Mining tier (stone/iron) lives in data/minecraft/tags/block/needs_*_tool.json
    public static final DeferredBlock<Block> ORE_COPPER = ore("ore_copper", 3f, 5f);
    public static final DeferredBlock<Block> ORE_TIN = ore("ore_tin", 3f, 5f);
    public static final DeferredBlock<Block> ORE_SILVER = ore("ore_silver", 3f, 5f);
    public static final DeferredBlock<Block> ORE_MITHRIL = ore("ore_mithril", 4f, 10f);

    public static final List<DeferredItem<Item>> MATERIALS = List.of(
            ITEMS.registerSimpleItem("copper_ingot"), ITEMS.registerSimpleItem("tin_ingot"),
            ITEMS.registerSimpleItem("silver_ingot"), ITEMS.registerSimpleItem("mithril_ingot"),
            ITEMS.registerSimpleItem("silver_nugget"), ITEMS.registerSimpleItem("mithril_nugget"));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("lotr", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.lotr"))
            .icon(() -> MATERIALS.get(3).get().getDefaultInstance())
            .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
            .build());

    public LOTR(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TABS.register(modBus);
    }

    private static DeferredBlock<Block> ore(String name, float hardness, float resistance) {
        DeferredBlock<Block> b = BLOCKS.registerSimpleBlock(name, p -> p.strength(hardness, resistance).requiresCorrectToolForDrops());
        ITEMS.registerSimpleBlockItem(name, b);
        return b;
    }
}
