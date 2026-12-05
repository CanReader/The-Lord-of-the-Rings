package lotr;

import java.util.function.Function;
import java.util.function.UnaryOperator;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Slabs and walls of the 1.7.10 metadata slab/wall blocks (slabSingle1-14, woodSlabSingle3-5, wallStone1-5, ...),
 * one block per variant. The old double-slab blocks are the type=double state. Mineable tags are in
 * data/minecraft/tags/block/mineable/*.json.
 */
@Mod(LOTR.MODID)
public class LOTRSlabsWalls {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    static {
        // LOTRBlockWoodSlab3-5, LOTRBlockRottenSlab: hardness 2, resistance 5, wood
        register(SlabBlock::new, p -> p.strength(2f, 5f).sound(SoundType.WOOD).ignitedByLava(),
                "chestnut_slab", "baobab_slab", "cedar_slab", "fir_slab", "pine_slab", "lemon_slab",
                "orange_slab", "lime_slab", "mahogany_slab", "willow_slab", "cypress_slab", "olive_slab",
                "aspen_slab", "green_oak_slab", "lairelosse_slab", "almond_slab", "plum_slab",
                "redwood_slab", "pomegranate_slab", "palm_slab", "dragonblood_slab", "kanuka_slab",
                "rotten_slab");
        // LOTRBlockSlab1-14, LOTRBlockSlabV, LOTRBlockScorchedSlab: hardness 2, resistance 10, stone
        register(SlabBlock::new, stone(2f, 10f),
                "smooth_mordor_rock_slab", "smooth_gondor_rock_slab", "dwarven_pillar_slab",
                "smooth_rohan_rock_slab", "galadhrim_brick_slab", "galadhrim_brick_mossy_slab",
                "galadhrim_brick_cracked_slab", "galadhrim_pillar_slab", "galadhrim_cracked_pillar_slab",
                "smooth_blue_rock_slab", "blue_rock_brick_slab", "blue_rock_pillar_slab",
                "angmar_brick_slab", "angmar_brick_cracked_slab", "smooth_red_rock_slab",
                "red_rock_brick_slab", "red_rock_pillar_slab", "near_harad_brick_slab", "arnor_brick_slab",
                "arnor_brick_mossy_slab", "arnor_brick_cracked_slab", "uruk_brick_slab",
                "dol_guldur_brick_slab", "dol_guldur_brick_cracked_slab", "near_harad_pillar_slab",
                "gondor_pillar_slab", "mordor_pillar_slab", "rohan_pillar_slab", "numenorean_brick_slab",
                "numenorean_pillar_slab", "high_elven_brick_slab", "high_elven_brick_mossy_slab",
                "high_elven_brick_cracked_slab", "high_elven_pillar_slab", "high_elven_cracked_pillar_slab",
                "wood_elven_brick_slab", "wood_elven_brick_mossy_slab", "wood_elven_brick_cracked_slab",
                "wood_elven_pillar_slab", "wood_elven_cracked_pillar_slab", "dol_amroth_brick_slab",
                "morwaith_brick_slab", "near_harad_brick_cracked_slab", "near_harad_brick_red_slab",
                "near_harad_brick_red_cracked_slab", "near_harad_red_pillar_slab",
                "dwarven_brick_cracked_slab", "dwarven_cracked_pillar_slab", "tauredain_brick_slab",
                "tauredain_brick_mossy_slab", "tauredain_brick_cracked_slab", "tauredain_brick_gold_slab",
                "tauredain_brick_obsidian_slab", "tauredain_pillar_slab", "dwarven_brick_obsidian_slab",
                "smooth_chalk_slab", "chalk_brick_slab", "chalk_pillar_slab", "stone_pillar_slab",
                "brick_pillar_slab", "angmar_pillar_slab", "mud_brick_slab", "dale_brick_slab",
                "dorwinion_brick_slab", "cracked_stone_brick_slab", "mossy_brick_slab",
                "cracked_brick_slab", "dale_pillar_slab", "dorwinion_brick_mossy_slab",
                "dorwinion_brick_cracked_slab", "dorwinion_brick_flowers_slab", "dorwinion_pillar_slab",
                "dorwinion_mossy_pillar_slab", "white_sandstone_slab", "gondor_cobblebrick_slab",
                "gondor_cobblebrick_mossy_slab", "gondor_cobblebrick_cracked_slab", "rhun_brick_slab",
                "rhun_brick_mossy_slab", "rhun_brick_cracked_slab", "rhun_brick_flowers_slab",
                "rhun_pillar_slab", "rhun_brick_red_slab", "rhun_red_pillar_slab", "angmar_brick_snow_slab",
                "dale_brick_mossy_slab", "dale_brick_cracked_slab", "umbar_brick_slab",
                "umbar_brick_cracked_slab", "umbar_pillar_slab", "tauredain_gold_pillar_slab",
                "tauredain_obsidian_pillar_slab", "arnor_pillar_slab", "arnor_cracked_pillar_slab",
                "dol_guldur_brick_mossy_slab", "morwaith_brick_cracked_slab", "uruk_pillar_slab",
                "dol_guldur_pillar_slab", "scorched_stone_slab");
        // LOTRBlockSlabThatch: hardness 0.5, grass
        register(SlabBlock::new, p -> p.strength(0.5f).sound(SoundType.GRASS).ignitedByLava(),
                "thatch_slab", "reed_thatch_slab");
        // LOTRBlockSlabClayTile(Dyed/Dyed2): hardness 1.25, resistance 7, stone
        register(SlabBlock::new, stone(1.25f, 7f),
                "clay_tile_slab", "white_clay_tile_slab", "orange_clay_tile_slab", "magenta_clay_tile_slab",
                "light_blue_clay_tile_slab", "yellow_clay_tile_slab", "lime_clay_tile_slab",
                "pink_clay_tile_slab", "gray_clay_tile_slab", "light_gray_clay_tile_slab",
                "cyan_clay_tile_slab", "purple_clay_tile_slab", "blue_clay_tile_slab",
                "brown_clay_tile_slab", "green_clay_tile_slab", "red_clay_tile_slab", "black_clay_tile_slab");
        // LOTRBlockUtumnoSlabBase: hardness 1.5, resistance Float.MAX_VALUE (bedrock-like here), stone
        register(SlabBlock::new, stone(1.5f, 3600000f),
                "utumno_brick_fire_slab", "utumno_brick_ice_slab", "utumno_brick_obsidian_slab",
                "utumno_pillar_fire_slab", "utumno_pillar_ice_slab", "utumno_pillar_obsidian_slab",
                "utumno_brick_ice_tile_slab", "utumno_brick_obsidian_tile_slab", "utumno_brick_fire_tile_slab");
        // LOTRBlockSlabDirt: hardness 0.5, gravel sound
        register(SlabBlock::new, p -> p.strength(0.5f).sound(SoundType.GRAVEL),
                "dirt_slab", "dirt_path_slab", "mud_slab", "mordor_dirt_slab", "mud_path_slab");
        // LOTRBlockSlabSand / LOTRBlockSlabGravel (LOTRBlockSlabFalling): hardness 0.5 / 0.6
        register(FallingSlab::new, p -> p.strength(0.5f).sound(SoundType.SAND),
                "sand_slab", "red_sand_slab", "white_sand_slab");
        register(FallingSlab::new, p -> p.strength(0.6f).sound(SoundType.GRAVEL),
                "gravel_slab", "mordor_gravel_slab", "obsidian_gravel_slab");
        // LOTRBlockSlabBone: hardness 1, resistance 5, stone
        register(SlabBlock::new, stone(1f, 5f), "bone_slab");

        // Walls: 1.7.10 BlockWall copies hardness/resistance of its base block (LOTRMod.brick / stonebrick: 1.5, 10)
        register(LOTRSlabsWalls::wall, stone(1.5f, 10f),
                "galadhrim_brick_wall", "galadhrim_brick_mossy_wall", "galadhrim_brick_cracked_wall",
                "blue_rock_brick_wall", "near_harad_brick_wall", "angmar_brick_wall",
                "angmar_brick_cracked_wall", "red_rock_brick_wall", "arnor_brick_wall",
                "arnor_brick_mossy_wall", "arnor_brick_cracked_wall", "uruk_brick_wall",
                "dol_guldur_brick_wall", "dol_guldur_brick_cracked_wall", "numenorean_brick_wall",
                "high_elven_brick_wall", "high_elven_brick_mossy_wall", "high_elven_brick_cracked_wall",
                "dol_amroth_brick_wall", "morwaith_brick_wall", "wood_elven_brick_wall",
                "wood_elven_brick_mossy_wall", "wood_elven_brick_cracked_wall",
                "near_harad_brick_cracked_wall", "near_harad_brick_red_wall",
                "near_harad_brick_red_cracked_wall", "chalk_brick_wall", "mud_brick_wall",
                "dale_brick_wall", "dorwinion_brick_wall", "dorwinion_brick_mossy_wall",
                "dorwinion_brick_cracked_wall", "dorwinion_brick_flowers_wall", "white_sandstone_wall",
                "rhun_brick_wall", "tauredain_brick_wall", "tauredain_brick_mossy_wall",
                "tauredain_brick_cracked_wall", "tauredain_brick_gold_wall",
                "tauredain_brick_obsidian_wall", "dwarven_brick_cracked_wall",
                "dwarven_brick_obsidian_wall", "gondor_cobblebrick_wall", "gondor_cobblebrick_mossy_wall",
                "gondor_cobblebrick_cracked_wall", "rhun_brick_mossy_wall", "rhun_brick_cracked_wall",
                "rhun_brick_flowers_wall", "rhun_brick_red_wall", "dale_brick_mossy_wall",
                "dale_brick_cracked_wall", "umbar_brick_wall", "umbar_brick_cracked_wall",
                "angmar_brick_snow_wall", "dol_guldur_brick_mossy_wall", "morwaith_brick_cracked_wall",
                "stone_wall", "cracked_stone_brick_wall", "mossy_brick_wall", "cracked_brick_wall");
        register(LOTRSlabsWalls::wall, stone(1.5f, 3600000f),
                "utumno_brick_fire_wall", "utumno_brick_ice_wall", "utumno_brick_obsidian_wall",
                "utumno_brick_ice_tile_wall", "utumno_brick_obsidian_tile_wall", "utumno_brick_fire_tile_wall");
        register(LOTRSlabsWalls::wall, stone(1.25f, 7f),
                "clay_tile_wall", "white_clay_tile_wall", "orange_clay_tile_wall", "magenta_clay_tile_wall",
                "light_blue_clay_tile_wall", "yellow_clay_tile_wall", "lime_clay_tile_wall",
                "pink_clay_tile_wall", "gray_clay_tile_wall", "light_gray_clay_tile_wall",
                "cyan_clay_tile_wall", "purple_clay_tile_wall", "blue_clay_tile_wall",
                "brown_clay_tile_wall", "green_clay_tile_wall", "red_clay_tile_wall", "black_clay_tile_wall");
        register(LOTRSlabsWalls::wall, stone(2f, 10f), "scorched_stone_wall");
        register(LOTRSlabsWalls::wall, stone(1f, 5f), "bone_wall");
    }

    public LOTRSlabsWalls(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void register(Function<BlockBehaviour.Properties, ? extends Block> factory,
            UnaryOperator<BlockBehaviour.Properties> props, String... names) {
        for (String n : names) {
            ITEMS.registerSimpleBlockItem(n, BLOCKS.registerBlock(n, factory, props));
        }
    }

    private static UnaryOperator<BlockBehaviour.Properties> stone(float hardness, float resistance) {
        return p -> p.strength(hardness, resistance).sound(SoundType.STONE).requiresCorrectToolForDrops();
    }

    // vanilla walls are forceSolidOn (Blocks.wallVariant)
    private static WallBlock wall(BlockBehaviour.Properties p) {
        return new WallBlock(p.forceSolidOn());
    }

    /** LOTRBlockSlabFalling: sand/gravel slabs fall like sand when unsupported. */
    static class FallingSlab extends SlabBlock {
        FallingSlab(BlockBehaviour.Properties p) {
            super(p);
        }

        @Override
        protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
            level.scheduleTick(pos, this, 2);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                Direction direction, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            ticks.scheduleTick(pos, this, 2);
            return super.updateShape(state, level, ticks, pos, direction, neighbourPos, neighbourState, random);
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (FallingBlock.isFree(level.getBlockState(pos.below())) && pos.getY() >= level.getMinY()) {
                FallingBlockEntity.fall(level, pos, state);
            }
        }
    }
}
