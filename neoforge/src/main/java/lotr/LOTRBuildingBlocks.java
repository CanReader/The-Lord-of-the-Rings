package lotr;

import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Simple building blocks (1.7.10 rock/brick/planks metadata variants), one block per variant. */
@Mod(LOTR.MODID)
public class LOTRBuildingBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        // LOTRBlockRock / LOTRBlockBrickBase: hardness 1.5, resistance 10, stone
        for (String n : new String[] {"mordor_rock", "gondor_rock", "rohan_rock", "blue_rock", "red_rock", "chalk",
                "mordor_brick", "gondor_brick", "gondor_brick_mossy", "gondor_brick_cracked", "rohan_brick",
                "gondor_brick_carved", "dwarven_brick", "mordor_brick_cracked"}) {
            register(n, 1.5f, 10f, SoundType.STONE);
        }
        // LOTRBlockPlanksBase: hardness 2, resistance 5, wood
        for (String n : new String[] {"shire_pine", "mallorn", "mirk_oak", "charred", "apple", "pear", "cherry", "mango",
                "lebethron", "beech", "holly", "banana", "maple", "larch", "date_palm", "mangrove"}) {
            register(n + "_planks", 2f, 5f, SoundType.WOOD);
        }
    }

    public LOTRBuildingBlocks(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    // Mineable tag is in data/minecraft/tags/block/mineable/{pickaxe,axe}.json
    private static void register(String name, float hardness, float resistance, SoundType sound) {
        var b = BLOCKS.registerSimpleBlock(name, p -> {
            p = p.strength(hardness, resistance).sound(sound);
            return sound == SoundType.STONE ? p.requiresCorrectToolForDrops() : p;
        });
        ITEMS.registerSimpleBlockItem(name, b);
    }
}
