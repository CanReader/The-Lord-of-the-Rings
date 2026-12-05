package lotr;

import java.util.function.Function;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ColorRGBA;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ColoredFallingBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.WebBlock;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Remaining 1.7.10 terrain/building metadata variants (bricks, pillars, smooth stone, Utumno, gulduril, storage, gems, glass,
 * gravel, sand, stalactites, treasure...), one block per variant. Mineable/needs_*_tool tags are in data/minecraft/tags/block.
 */
@Mod(LOTR.MODID)
public class LOTRTerrain {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(LOTR.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(LOTR.MODID);

    private static final VoxelShape WASTE_SHAPE = Block.column(16, 0, 14);

    static {
        // LOTRBlockBrickBase subclasses (brick, brick5, brick6, cobblebrick, smoothStone): hardness 1.5, resistance 10
        for (String n : new String[] {"dwarven_brick_silver", "dwarven_brick_gold", "dwarven_brick_mithril", "mud_brick", "dale_brick",
                "dorwinion_brick", "rohan_brick_carved", "dorwinion_brick_mossy", "dorwinion_brick_cracked", "dorwinion_brick_carved",
                "dorwinion_brick_flowers", "gondor_brick_rustic", "gondor_brick_rustic_mossy", "gondor_brick_rustic_cracked", "rhun_brick",
                "rhun_brick_carved", "rhun_brick_mossy", "rhun_brick_cracked", "rhun_brick_flowers", "rhun_brick_gold", "rhun_brick_red",
                "rhun_brick_red_carved", "dale_brick_mossy", "dale_brick_cracked", "dale_brick_carved", "umbar_brick", "umbar_brick_cracked",
                "umbar_brick_carved", "black_umbar_brick_carved", "angmar_brick_snow", "dol_guldur_brick_mossy", "dol_guldur_brick_carved",
                "morwaith_brick_cracked", "drystone", "smooth_mordor_rock", "smooth_gondor_rock", "smooth_rohan_rock", "smooth_blue_rock",
                "smooth_red_rock", "smooth_chalk"}) {
            stone(n, 1.5f, 10f, 0);
        }
        stone("dwarven_brick_glowing", 1.5f, 10f, 15); // brick3 meta 12 glows like glowstone
        // LOTRBlockRedBrick, LOTRBlockScorchedStone: hardness 2
        for (String n : new String[] {"brick_mossy", "brick_cracked", "scorched_stone"}) {
            stone(n, 2f, 10f, 0);
        }
        // LOTRBlockClayTile(Dyed): hardness 1.25, resistance 7
        stone("clay_tile", 1.25f, 7f, 0);
        for (DyeColor c : DyeColor.values()) {
            stone("clay_tile_dyed_" + c.getName(), 1.25f, 7f, 0);
        }
        stone("bone_block", 1f, 5f, 0);
        stone("white_sandstone", 0.8f, 0.8f, 0);
        // LOTRBlockUtumnoBrick: hardness 1.5, blast-proof; burning/glowing variants light 12
        for (String n : new String[] {"utumno_brick_fire", "utumno_brick_ice", "utumno_brick_obsidian", "utumno_tile_ice",
                "utumno_tile_obsidian", "utumno_tile_fire"}) {
            stone(n, 1.5f, 3600000f, 0);
        }
        for (String n : new String[] {"utumno_brick_burning", "utumno_brick_ice_glowing", "utumno_brick_obsidian_fire"}) {
            stone(n, 1.5f, 3600000f, 12);
        }
        stone("utumno_entrance_brick", -1f, 3600000f, 0); // unbreakable
        // LOTRBlockGuldurilBrick: hardness 3, light 11 (0.75), one block per infused brick
        for (String n : new String[] {"mordor_brick", "mordor_brick_cracked", "angmar_brick", "angmar_brick_cracked", "dol_guldur_brick",
                "dol_guldur_brick_cracked", "gondor_brick", "gondor_brick_mossy", "gondor_brick_cracked", "numenorean_brick"}) {
            stone("gulduril_" + n, 3f, 10f, 11);
        }
        stone("goran", 0f, 0f, 0);
        stone("cargoran", 0f, 0f, 0);
        // LOTRBlockPillar/Pillar2/Pillar3; uses the plain side texture like LOTRDecorBlocks
        for (String n : new String[] {"blue_rock_pillar", "red_rock_pillar", "numenorean_pillar", "near_harad_red_pillar",
                "dwarven_cracked_pillar", "chalk_pillar", "stone_pillar", "brick_pillar", "angmar_pillar", "dale_pillar", "dorwinion_pillar",
                "dorwinion_mossy_pillar", "rhun_pillar", "rhun_red_pillar", "umbar_pillar", "tauredain_gold_pillar",
                "tauredain_obsidian_pillar", "arnor_pillar", "arnor_cracked_pillar", "uruk_pillar", "dol_guldur_pillar"}) {
            pillar(n, 10f);
        }
        for (String n : new String[] {"utumno_pillar_fire", "utumno_pillar_ice", "utumno_pillar_obsidian"}) {
            pillar(n, 3600000f);
        }
        // LOTRBlockOreStorageBase/GemStorage: hardness 5, resistance 10, metal; quendite/gulduril/naurite blocks glow like their ores
        simple("quendite_block", 5f, 10f, SoundType.METAL, true, 11);
        simple("gulduril_block", 5f, 10f, SoundType.METAL, true, 11);
        simple("naurite_block", 5f, 10f, SoundType.METAL, true, 7);
        for (String n : new String[] {"sulfur", "saltpeter", "gilded_iron", "salt", "topaz", "amethyst", "sapphire", "ruby", "amber",
                "diamond", "pearl", "opal", "coral", "emerald"}) {
            simple(n + "_block", 5f, 10f, SoundType.METAL, true, 0);
        }
        // LOTRBlockOrcPlating: hardness 3, resistance 10, metal
        simple("orc_plating", 3f, 10f, SoundType.METAL, true, 0);
        simple("rusted_orc_plating", 3f, 10f, SoundType.METAL, true, 0);
        // Soft blocks (old Material.ground/clay/grass need no tool; remains and LOTRBlockGravel are rock-like and do)
        simple("remains", 3f, 3f, SoundType.GRAVEL, true, 0);
        for (String n : new String[] {"mordor_gravel", "gravel", "obsidian_gravel"}) {
            simple(n, 0.6f, 0.6f, SoundType.GRAVEL, true, 0); // old LOTRBlockGravel is a plain (non-falling) block
        }
        simple("red_clay", 0.6f, 0.6f, SoundType.GRAVEL, false, 0);
        simple("wattle_and_daub", 1f, 1f, SoundType.GRASS, false, 0);
        simple("termite_mound", 0.5f, 3f, SoundType.STONE, false, 0);
        simple("infested_termite_mound", 0.5f, 3f, SoundType.STONE, false, 0);
        // LOTRBlockOreMordorVariant meta 1 (Mordor rock variants), same numbers as LOTROres
        block("ore_morgul_iron_mordor", Block::new,
                () -> Properties.of().strength(3f, 5f).sound(SoundType.STONE).requiresCorrectToolForDrops());
        block("ore_gulduril_mordor", p -> new DropExperienceBlock(UniformInt.of(2, 5), p),
                () -> Properties.of().strength(3f, 5f).sound(SoundType.STONE).requiresCorrectToolForDrops().lightLevel(s -> 11));
        block("white_sand", p -> new ColoredFallingBlock(new ColorRGBA(0xFFEAEAEA), p),
                () -> Properties.of().strength(0.5f).sound(SoundType.SAND));
        // LOTRBlockGlass/GlassPane and stained variants: vanilla glass behaviour (drops only with silk touch)
        block("fine_glass", TransparentBlock::new, () -> Properties.ofFullCopy(Blocks.GLASS));
        block("fine_glass_pane", IronBarsBlock::new, () -> Properties.ofFullCopy(Blocks.GLASS_PANE));
        for (DyeColor c : DyeColor.values()) {
            block(c.getName() + "_fine_glass", p -> new StainedGlassBlock(c, p), () -> Properties.ofFullCopy(Blocks.GLASS).mapColor(c));
            block(c.getName() + "_fine_glass_pane", p -> new StainedGlassPaneBlock(c, p), () -> Properties.ofFullCopy(Blocks.GLASS_PANE));
        }
        block("web_of_ungoliant", WebBlock::new, () -> Properties.ofFullCopy(Blocks.COBWEB).strength(2f));
        // LOTRBlockQuagmire: no collision, entities get stuck like in a web
        block("quagmire", WebBlock::new, () -> Properties.of().strength(1f).sound(SoundType.GRAVEL).noCollision().noOcclusion());
        // LOTRBlockWaste: 2px lower collision box, slows entities to 40% (like soul sand), burns forever (infiniburn tag)
        block("waste_block", p -> new Block(p) {
            @Override
            protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                return WASTE_SHAPE;
            }
        }, () -> Properties.of().strength(0.5f).sound(SoundType.SAND).speedFactor(0.4f));
        // LOTRBlockStalactite: hardness/sound/tool of the model block (stone, packed ice, obsidian)
        String[] prefixes = {"", "ice_", "obsidian_"};
        Block[] bases = {Blocks.STONE, Blocks.PACKED_ICE, Blocks.OBSIDIAN};
        for (int i = 0; i < 3; i++) {
            Block base = bases[i];
            block(prefixes[i] + "stalactite", p -> new Stalactite(false, p), () -> Properties.ofLegacyCopy(base).noOcclusion());
            block(prefixes[i] + "stalagmite", p -> new Stalactite(true, p), () -> Properties.ofLegacyCopy(base).noOcclusion());
        }
        // LOTRBlockTreasurePile: instant break, popped by pistons
        for (String n : new String[] {"copper", "silver", "gold"}) {
            block(n + "_treasure_pile", TreasurePile::new,
                    () -> Properties.of().strength(0f).sound(SoundType.CHAIN).pushReaction(PushReaction.POPPED));
        }
    }

    public LOTRTerrain(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(BuildCreativeModeTabContentsEvent.class, e -> {
            if (LOTR.TAB.is(e.getTabKey())) {
                ITEMS.getEntries().forEach(i -> e.accept(i.get()));
            }
        });
    }

    private static void block(String name, Function<Properties, ? extends Block> factory, Supplier<Properties> props) {
        ITEMS.registerSimpleBlockItem(BLOCKS.registerBlock(name, factory, props));
    }

    private static void simple(String name, float hardness, float resistance, SoundType sound, boolean tool, int light) {
        block(name, Block::new, () -> {
            var p = Properties.of().strength(hardness, resistance).sound(sound).lightLevel(s -> light);
            return tool ? p.requiresCorrectToolForDrops() : p;
        });
    }

    private static void stone(String name, float hardness, float resistance, int light) {
        simple(name, hardness, resistance, SoundType.STONE, true, light);
    }

    private static void pillar(String name, float resistance) {
        block(name, RotatedPillarBlock::new,
                () -> Properties.of().strength(1.5f, resistance).sound(SoundType.STONE).requiresCorrectToolForDrops());
    }

    /** Hangs from a solid face above (stalagmite: stands on one below) and breaks when that support goes. */
    static class Stalactite extends Block {
        private static final VoxelShape SHAPE = Block.column(8, 0, 16);
        private final boolean up;

        Stalactite(boolean up, Properties properties) {
            super(properties);
            this.up = up;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return SHAPE;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            BlockPos support = up ? pos.below() : pos.above();
            return level.getBlockState(support).isFaceSturdy(level, support, up ? Direction.UP : Direction.DOWN);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
        }

        // Old stalagmites dealt extra fall damage; uses vanilla pointed dripstone's formula
        @Override
        public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
            if (up) {
                entity.causeFallDamage(fallDistance + 2.5, 2f, level.damageSources().stalagmite());
            } else {
                super.fallOn(level, state, pos, entity, fallDistance);
            }
        }
    }

    /** Snow-like 8-layer pile; never melts (no random ticks) and only the same pile item can be placed into it. */
    static class TreasurePile extends SnowLayerBlock {
        TreasurePile(Properties properties) {
            super(properties);
        }

        @Override
        protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
            return context.getItemInHand().is(asItem()) && super.canBeReplaced(state, context);
        }
    }
}
