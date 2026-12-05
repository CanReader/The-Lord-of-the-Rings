package lotr;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The 1.7.10 LOTRBlockStairs / LOTRBlockUtumnoStairs not already covered by LOTRShapedBlocks (ids = base id + "_stairs"). */
@Mod(LOTR.MODID)
public class LOTRStairs {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        // LOTRBlockBrickBase / LOTRBlockRock: hardness 1.5
        for (String n : new String[] {"galadhrim_brick", "galadhrim_brick_mossy", "galadhrim_brick_cracked", "blue_rock_brick",
                "angmar_brick", "angmar_brick_cracked", "red_rock_brick", "near_harad_brick", "arnor_brick", "arnor_brick_mossy",
                "arnor_brick_cracked", "uruk_brick", "dol_guldur_brick", "dol_guldur_brick_cracked", "numenorean_brick",
                "high_elven_brick", "high_elven_brick_mossy", "high_elven_brick_cracked", "wood_elven_brick", "wood_elven_brick_mossy",
                "wood_elven_brick_cracked", "dol_amroth_brick", "morwaith_brick", "near_harad_brick_cracked", "tauredain_brick",
                "tauredain_brick_mossy", "tauredain_brick_cracked", "tauredain_brick_gold", "tauredain_brick_obsidian",
                "near_harad_brick_red", "near_harad_brick_red_cracked", "dwarven_brick_cracked", "dwarven_brick_obsidian", "chalk_brick",
                "mordor_rock", "gondor_rock", "rohan_rock", "blue_rock", "red_rock", "chalk", "mud_brick", "dale_brick",
                "dorwinion_brick", "dorwinion_brick_cracked", "dorwinion_brick_mossy", "dorwinion_brick_flowers", "gondor_brick_rustic",
                "gondor_brick_rustic_mossy", "gondor_brick_rustic_cracked", "rhun_brick", "rhun_brick_mossy", "rhun_brick_cracked",
                "rhun_brick_flowers", "rhun_brick_red", "dale_brick_mossy", "dale_brick_cracked", "umbar_brick", "umbar_brick_cracked",
                "angmar_brick_snow", "dol_guldur_brick_mossy", "morwaith_brick_cracked"}) {
            stairs(n, Blocks.STONE, 1.5f);
        }
        // LOTRBlockPlanksBase: hardness 2
        for (String n : new String[] {"chestnut", "baobab", "cedar", "fir", "pine", "rotten", "lemon", "orange", "lime", "mahogany",
                "willow", "cypress", "olive", "aspen", "green_oak", "lairelosse", "almond", "plum", "redwood", "pomegranate", "palm",
                "dragon", "kanuka"}) {
            stairs(n, Blocks.OAK_PLANKS, 2f);
        }
        // LOTRBlockClayTile(Dyed): hardness 1.25
        for (String n : new String[] {"clay_tile", "clay_tile_dyed_white", "clay_tile_dyed_orange", "clay_tile_dyed_magenta",
                "clay_tile_dyed_light_blue", "clay_tile_dyed_yellow", "clay_tile_dyed_lime", "clay_tile_dyed_pink", "clay_tile_dyed_gray",
                "clay_tile_dyed_light_gray", "clay_tile_dyed_cyan", "clay_tile_dyed_purple", "clay_tile_dyed_blue", "clay_tile_dyed_brown",
                "clay_tile_dyed_green", "clay_tile_dyed_red", "clay_tile_dyed_black"}) {
            stairs(n, Blocks.TERRACOTTA, 1.25f);
        }
        // LOTRBlockUtumnoBrick: hardness 1.5, blast-proof (bedrock base gives the blast resistance)
        for (String n : new String[] {"utumno_brick_fire", "utumno_brick_ice", "utumno_brick_obsidian", "utumno_tile_ice",
                "utumno_tile_obsidian", "utumno_tile_fire"}) {
            stairs(n, Blocks.BEDROCK, 1.5f);
        }
        stairs("thatch", Blocks.HAY_BLOCK, 0.5f);
        stairs("reed_thatch", Blocks.HAY_BLOCK, 0.5f);
        stairs("stone_brick_cracked", Blocks.CRACKED_STONE_BRICKS, 1.5f);
        stairs("scorched_stone", Blocks.STONE, 2f);
        stairs("brick_mossy", Blocks.BRICKS, 2f);
        stairs("brick_cracked", Blocks.BRICKS, 2f);
        stairs("white_sandstone", Blocks.SANDSTONE, 0.8f);
        stairs("bone", Blocks.BONE_BLOCK, 1f);
    }

    public LOTRStairs(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    // shortcut: vanilla base of the same material instead of the LOTR base block (StairBlock takes blast resistance from it),
    // avoids registry-order dependency on other classes. Mineable tags are in data/minecraft/tags/block/mineable/*.json
    private static void stairs(String name, Block base, float hardness) {
        ITEMS.registerSimpleBlockItem(BLOCKS.registerBlock(name + "_stairs", p -> new StairBlock(base.defaultBlockState(), p), () -> {
            var p = BlockBehaviour.Properties.ofLegacyCopy(base).destroyTime(hardness);
            return base == Blocks.BEDROCK ? p.requiresCorrectToolForDrops() : p;
        }));
    }
}
