package lotr;

import java.util.function.BiFunction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Mithril tools (1.7.10 LOTRMaterial.MITHRIL). The old mod had no copper/tin/silver tools, so none are added.
 * Attack/speed offsets are the vanilla iron ones.
 */
@Mod(LOTR.MODID)
public class LOTRTools {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    // harvest level 4 is beyond diamond, so only the netherite "incorrect" tag; uses 2400, speed 9, damage 5, ench 8
    public static final ToolMaterial MITHRIL = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2400, 9f, 5f, 8,
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(LOTR.MODID, "repairs_mithril_tool")));

    static {
        tool("sword_mithril", (p, m) -> p.sword(m, 3f, -2.4f));
        tool("pickaxe_mithril", (p, m) -> p.pickaxe(m, 1f, -2.8f));
        tool("axe_mithril", (p, m) -> p.axe(m, 6f, -3.1f));
        tool("shovel_mithril", (p, m) -> p.shovel(m, 1.5f, -3f));
        tool("hoe_mithril", (p, m) -> p.hoe(m, -2f, -1f));
    }

    public LOTRTools(IEventBus modBus) {
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void tool(String name, BiFunction<Item.Properties, ToolMaterial, Item.Properties> f) {
        ITEMS.registerSimpleItem(name, p -> f.apply(p, MITHRIL));
    }
}
