package lotr;

import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Ingot storage blocks (LOTRBlockOreStorage/OreStorage2 metadata variants) and the ingots they need. */
@Mod(LOTR.MODID)
public class LOTRStorageBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        // Ingots already registered in LOTR.java
        for (String n : new String[] {"copper", "tin", "silver", "mithril"}) {
            block(n);
        }
        for (String n : new String[] {"bronze", "orc_steel", "dwarf_steel", "galvorn", "uruk_steel", "morgul_steel",
                "blue_dwarf_steel", "black_uruk_steel", "elf_steel"}) {
            ITEMS.registerSimpleItem(n + "_ingot");
            block(n);
        }
    }

    public LOTRStorageBlocks(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    // LOTRBlockOreStorageBase: hardness 5, resistance 10, metal. Tool tiers are in the needs_*_tool tags.
    private static void block(String n) {
        var b = BLOCKS.registerSimpleBlock(n + "_block",
                p -> p.strength(5f, 10f).sound(SoundType.METAL).requiresCorrectToolForDrops());
        ITEMS.registerSimpleBlockItem(n + "_block", b);
    }
}
