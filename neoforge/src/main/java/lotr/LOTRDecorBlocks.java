package lotr;

import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Remaining simple brick/pillar/planks variants (1.7.10 brick2-4, pillar, planks2), one block per variant. */
@Mod(LOTR.MODID)
public class LOTRDecorBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        // LOTRBlockBrickBase: hardness 1.5, resistance 10, stone
        for (String n : new String[] {"galadhrim_brick", "galadhrim_brick_mossy", "galadhrim_brick_cracked", "near_harad_brick",
                "angmar_brick", "angmar_brick_cracked", "arnor_brick", "arnor_brick_mossy", "arnor_brick_cracked",
                "arnor_brick_carved", "uruk_brick", "dol_guldur_brick", "dol_guldur_brick_cracked", "mordor_brick_carved",
                "dwarven_brick_carved", "high_elven_brick_carved", "wood_elven_brick_carved", "galadhrim_brick_carved",
                "blue_rock_brick", "red_rock_brick", "numenorean_brick", "high_elven_brick", "high_elven_brick_mossy",
                "high_elven_brick_cracked", "wood_elven_brick", "wood_elven_brick_mossy", "wood_elven_brick_cracked",
                "near_harad_brick_carved", "dol_amroth_brick", "morwaith_brick", "near_harad_brick_cracked",
                "near_harad_brick_red", "near_harad_brick_red_cracked", "near_harad_brick_red_carved",
                "blue_rock_brick_carved", "red_rock_brick_carved", "tauredain_brick", "tauredain_brick_mossy",
                "tauredain_brick_cracked", "tauredain_brick_gold", "tauredain_brick_obsidian", "dwarven_brick_cracked",
                "black_gondor_brick_carved", "near_harad_brick_lapis", "high_elven_brick_silver", "galadhrim_brick_silver",
                "wood_elven_brick_silver", "high_elven_brick_gold", "galadhrim_brick_gold", "wood_elven_brick_gold",
                "dwarven_brick_obsidian", "chalk_brick"}) {
            var b = BLOCKS.registerSimpleBlock(n, p -> p.strength(1.5f, 10f).sound(SoundType.STONE).requiresCorrectToolForDrops());
            ITEMS.registerSimpleBlockItem(n, b);
        }
        // LOTRBlockPlanksBase: hardness 2, resistance 5, wood
        for (String n : new String[] {"chestnut_planks", "baobab_planks", "cedar_planks", "fir_planks", "pine_planks",
                "lemon_planks", "orange_planks", "lime_planks", "mahogany_planks", "willow_planks", "cypress_planks",
                "olive_planks", "aspen_planks", "green_oak_planks", "lairelosse_planks", "almond_planks"}) {
            var b = BLOCKS.registerSimpleBlock(n, p -> p.strength(2f, 5f).sound(SoundType.WOOD));
            ITEMS.registerSimpleBlockItem(n, b);
        }
        // LOTRBlockPillar (stone); uses the plain side texture, not the old connected top/middle/bottom ones
        for (String n : new String[] {"dwarven_pillar", "galadhrim_pillar", "galadhrim_cracked_pillar", "near_harad_pillar",
                "gondor_pillar", "mordor_pillar", "rohan_pillar", "high_elven_pillar", "high_elven_cracked_pillar",
                "wood_elven_pillar", "wood_elven_cracked_pillar", "tauredain_pillar"}) {
            var b = BLOCKS.registerBlock(n, RotatedPillarBlock::new,
                    p -> p.strength(1.5f, 10f).sound(SoundType.STONE).requiresCorrectToolForDrops());
            ITEMS.registerSimpleBlockItem(n, b);
        }
    }

    public LOTRDecorBlocks(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }
}
