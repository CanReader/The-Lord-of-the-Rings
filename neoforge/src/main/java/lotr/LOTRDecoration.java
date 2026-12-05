package lotr;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Middle-earth biome decoration (old LOTRBiomeDecorator + LOTRBiomeGen*.decorate()): the old generators that JSON
 * features cannot express. Which biome uses what, and how often, is data in {@code data/lotr/worldgen/} (generated
 * from the old biome classes).
 */
@Mod(LOTR.MODID)
public class LOTRDecoration {
    private static final DeferredRegister<MapCodec<? extends Feature>> FEATURE_TYPES =
            DeferredRegister.create(Registries.FEATURE_TYPE, LOTR.MODID);
    private static final DeferredRegister<MapCodec<? extends PlacementModifier>> PLACEMENT_TYPES =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, LOTR.MODID);

    static {
        FEATURE_TYPES.register("boulder", () -> Boulder.CODEC);
        FEATURE_TYPES.register("crater", () -> Crater.CODEC);
        FEATURE_TYPES.register("fallen_leaves", () -> FallenLeaves.CODEC);
        FEATURE_TYPES.register("leaf_bushes", () -> LeafBushes.CODEC);
        FEATURE_TYPES.register("water_patch", () -> WaterPatch.CODEC);
        FEATURE_TYPES.register("surface_patch", () -> SurfacePatch.CODEC);
        FEATURE_TYPES.register("blasted_land", () -> BlastedLand.CODEC);
        FEATURE_TYPES.register("on_dirt", () -> OnDirt.CODEC);
        PLACEMENT_TYPES.register("tree_cluster", () -> TreeCluster.CODEC);
    }

    public LOTRDecoration(IEventBus modBus) {
        FEATURE_TYPES.register(modBus);
        PLACEMENT_TYPES.register(modBus);
    }

    /** Features may only touch the 3x3 chunks around the decorated chunk; origins here always lie in that chunk. */
    private static boolean inReach(BlockPos origin, BlockPos pos) {
        return Math.abs((pos.getX() >> 4) - (origin.getX() >> 4)) <= 1 && Math.abs((pos.getZ() >> 4) - (origin.getZ() >> 4)) <= 1;
    }

    private static void set(WorldGenLevel level, BlockPos origin, BlockPos pos, BlockState state) {
        if (inReach(origin, pos)) {
            level.setBlock(pos, state, 2);
        }
    }

    /** Old getHeightValue (first non-opaque block above the column). */
    private static int height(WorldGenLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    /** Old getTopSolidOrLiquidBlock (first non-solid block above the ground, water included). */
    private static int topSolid(WorldGenLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(Identifier.parse(id)).orElseThrow().value();
    }

    /** LOTRWorldGenStructureBase2.isSurfaceStatic: a surface block (biome top/filler or soil, see {@code surface}) not under liquid. */
    private static boolean surfaceStatic(WorldGenLevel level, BlockPredicate surface, BlockPos pos) {
        return level.getFluidState(pos.above()).isEmpty() && surface.test(level, pos);
    }

    /** LOTRWorldGenBoulder: a cluster of 1..width+1 rough spheres of {@code state} on fairly flat surface ground. */
    record Boulder(BlockState state, int minWidth, int maxWidth, int heightCheck, BlockPredicate surface) implements Feature {
        static final MapCodec<Boulder> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BlockState.CODEC.fieldOf("state").forGetter(Boulder::state),
                Codec.intRange(1, 10).fieldOf("min_width").forGetter(Boulder::minWidth),
                Codec.intRange(1, 10).fieldOf("max_width").forGetter(Boulder::maxWidth),
                Codec.intRange(0, 16).optionalFieldOf("height_check", 3).forGetter(Boulder::heightCheck),
                BlockPredicate.CODEC.fieldOf("surface").forGetter(Boulder::surface)).apply(i, Boulder::new));

        @Override
        public MapCodec<Boulder> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!surfaceStatic(level, surface, origin.below())) {
                return false;
            }
            int width = Mth.nextInt(random, minWidth, maxWidth);
            int highest = origin.getY();
            int lowest = origin.getY();
            for (int x = -width; x <= width; x++) {
                for (int z = -width; z <= width; z++) {
                    BlockPos column = origin.offset(x, 0, z);
                    if (!inReach(origin, column)) {
                        return false;
                    }
                    int h = height(level, column.getX(), column.getZ());
                    if (!surfaceStatic(level, surface, column.atY(h - 1))) {
                        return false;
                    }
                    highest = Math.max(highest, h);
                    lowest = Math.min(lowest, h);
                }
            }
            if (highest - lowest > heightCheck) {
                return false;
            }
            int spheres = 1 + random.nextInt(width + 1);
            for (int l = 0; l < spheres; l++) {
                int px = origin.getX() + Mth.nextInt(random, -width, width);
                int pz = origin.getZ() + Mth.nextInt(random, -width, width);
                int py = topSolid(level, px, pz);
                int r = Mth.nextInt(random, minWidth, maxWidth);
                for (int x = -r; x <= r; x++) {
                    for (int y = -r; y <= r; y++) {
                        for (int z = -r; z <= r; z++) {
                            int dist = x * x + y * y + z * z;
                            if (dist >= r * r && (dist >= (r + 1) * (r + 1) || random.nextInt(3) != 0)) {
                                continue;
                            }
                            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(px + x, py + y, pz + z);
                            if (!inReach(origin, pos)) {
                                continue;
                            }
                            // the block falls onto the first opaque block below, as in the old generator
                            while (pos.getY() > level.getMinY() && !level.getBlockState(pos.below()).isSolidRender()) {
                                pos.move(0, -1, 0);
                            }
                            level.setBlock(pos, state, 2);
                        }
                    }
                }
            }
            return true;
        }
    }

    /** LOTRWorldGenVolcanoCrater: a lava-filled crater with obsidian, gravel and obsidian gravel rims. */
    record Crater(BlockPredicate surface) implements Feature {
        static final MapCodec<Crater> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BlockPredicate.CODEC.fieldOf("surface").forGetter(Crater::surface)).apply(i, Crater::new));
        private static final int MIN_WIDTH = 5;
        private static final int MAX_WIDTH = 15;
        private static final int HEIGHT_CHECK = 8;

        @Override
        public MapCodec<Crater> codec() {
            return CODEC;
        }

        private boolean ground(WorldGenLevel level, BlockPos pos) {
            return surfaceStatic(level, surface, pos) || level.getBlockState(pos).is(Blocks.STONE);
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!ground(level, origin.below())) {
                return false;
            }
            int width = Mth.nextInt(random, MIN_WIDTH, MAX_WIDTH);
            int highest = origin.getY();
            int lowest = origin.getY();
            for (int x = -width; x <= width; x++) {
                for (int z = -width; z <= width; z++) {
                    int h = height(level, origin.getX() + x, origin.getZ() + z);
                    if (!ground(level, new BlockPos(origin.getX() + x, h - 1, origin.getZ() + z))) {
                        return false;
                    }
                    highest = Math.max(highest, h);
                    lowest = Math.min(lowest, h);
                }
            }
            if (highest - lowest > HEIGHT_CHECK) {
                return false;
            }
            BlockState stone = Blocks.STONE.defaultBlockState();
            BlockState obsidian = Blocks.OBSIDIAN.defaultBlockState();
            BlockState lava = Blocks.LAVA.defaultBlockState();
            BlockState obsidianGravel = block("lotr:obsidian_gravel").defaultBlockState();
            int posY = topSolid(level, origin.getX(), origin.getZ());
            int r = Mth.nextInt(random, MIN_WIDTH, MAX_WIDTH);
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    int d = x * x + z * z;
                    if (d >= r * r && (d >= (r + 1) * (r + 1) || random.nextInt(3) != 0)) {
                        continue;
                    }
                    int cx = origin.getX() + x;
                    int cz = origin.getZ() + z;
                    for (int y = topSolid(level, cx, cz); y > posY; y--) {
                        set(level, origin, new BlockPos(cx, y, cz), Blocks.AIR.defaultBlockState());
                    }
                    int depth = (int) ((r - Math.sqrt(d)) * 0.7) + random.nextInt(2);
                    int bottom = posY - (depth + HEIGHT_CHECK + 2 + random.nextInt(2));
                    for (int y = posY - depth - 1; y >= bottom && !level.getBlockState(new BlockPos(cx, y, cz)).isSolidRender(); y--) {
                        set(level, origin, new BlockPos(cx, y, cz), stone);
                    }
                    for (int y = posY; y >= posY - depth; y--) {
                        BlockPos pos = new BlockPos(cx, y, cz);
                        int jDepth = posY - y;
                        if (jDepth > 6) {
                            set(level, origin, pos, lava);
                            if (!level.getBlockState(pos.below()).isSolidRender()) {
                                set(level, origin, pos.below(), obsidian);
                            }
                        } else {
                            set(level, origin, pos, Blocks.AIR.defaultBlockState());
                        }
                        if (jDepth > 4) {
                            set(level, origin, pos.below(), obsidian);
                        } else if (jDepth > 2) {
                            boolean gravel = random.nextInt(4) == 0;
                            set(level, origin, pos.below(), gravel ? Blocks.GRAVEL.defaultBlockState() : obsidianGravel);
                            set(level, origin, pos.below(2), gravel ? stone : obsidian);
                        }
                    }
                }
            }
            return true;
        }
    }

    /** Leaves near {@code origin} (40 tries up to 11 blocks above), as the old fallen leaves and bush generators look for. */
    private static BlockState findLeaves(WorldGenLevel level, RandomSource random, BlockPos origin, boolean needsFallen) {
        for (int l = 0; l < 40; l++) {
            BlockPos pos = origin.offset(random.nextInt(6) - random.nextInt(6), random.nextInt(12), random.nextInt(6) - random.nextInt(6));
            if (!inReach(origin, pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.LEAVES) && (!needsFallen || fallenFor(state) != null)) {
                return state;
            }
        }
        return null;
    }

    /** minecraft:oak_leaves -> lotr:fallen_oak_leaves, lotr:mallorn_leaves -> lotr:fallen_mallorn_leaves (LOTRBlockFallenLeaves). */
    private static BlockState fallenFor(BlockState leaves) {
        String path = BuiltInRegistries.BLOCK.getKey(leaves.getBlock()).getPath();
        return BuiltInRegistries.BLOCK.get(Identifier.fromNamespaceAndPath(LOTR.MODID, "fallen_" + path))
                .map(h -> h.value().defaultBlockState()).orElse(null);
    }

    /** LOTRWorldGenFallenLeaves: scatters the fallen-leaves carpet of a nearby tree on the ground around it. */
    record FallenLeaves() implements Feature {
        static final MapCodec<FallenLeaves> CODEC = MapCodec.unit(FallenLeaves::new);

        @Override
        public MapCodec<FallenLeaves> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            BlockState leaves = findLeaves(level, random, origin, true);
            if (leaves == null) {
                return false;
            }
            BlockState fallen = fallenFor(leaves);
            for (int l = 0; l < 64; l++) {
                BlockPos pos = origin.offset(random.nextInt(5) - random.nextInt(5), random.nextInt(3) - random.nextInt(3),
                        random.nextInt(5) - random.nextInt(5));
                if (!inReach(origin, pos)) {
                    continue;
                }
                BlockState here = level.getBlockState(pos);
                if (fallen.canSurvive(level, pos) && here.getFluidState().isEmpty() && here.canBeReplaced()) {
                    level.setBlock(pos, fallen, 2);
                }
            }
            return true;
        }
    }

    /** LOTRWorldGenBushes: a 1x1 or rough 3x3 bush of a nearby tree's leaves on plantable ground. */
    record LeafBushes() implements Feature {
        static final MapCodec<LeafBushes> CODEC = MapCodec.unit(LeafBushes::new);

        @Override
        public MapCodec<LeafBushes> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            BlockState leaves = findLeaves(level, random, origin, false);
            if (leaves == null || !Blocks.OAK_SAPLING.defaultBlockState().canSurvive(level, origin)) {
                return false;
            }
            BlockState bush = leaves.trySetValue(BlockStateProperties.PERSISTENT, true);
            int size = random.nextInt(3) == 0 ? 1 : 0;
            for (int x = -size; x <= size; x++) {
                for (int z = -size; z <= size; z++) {
                    if (size != 0 && Math.abs(x) == size && Math.abs(z) == size && random.nextInt(3) != 0) {
                        continue;
                    }
                    BlockPos pos = origin.offset(x, 0, z);
                    BlockState here = level.getBlockState(pos);
                    if (here.getFluidState().isEmpty() && here.canBeReplaced()) {
                        set(level, origin, pos, bush);
                    }
                }
            }
            return true;
        }
    }

    /** LOTRWorldGenSand: a sand/clay/quagmire patch on a water bed, replacing 2/3 of the {@code target} blocks. */
    record WaterPatch(BlockState state, BlockPredicate target, int radius, int halfHeight) implements Feature {
        static final MapCodec<WaterPatch> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                BlockState.CODEC.fieldOf("state").forGetter(WaterPatch::state),
                BlockPredicate.CODEC.fieldOf("target").forGetter(WaterPatch::target),
                Codec.intRange(3, 15).fieldOf("radius").forGetter(WaterPatch::radius),
                Codec.intRange(0, 8).fieldOf("half_height").forGetter(WaterPatch::halfHeight)).apply(i, WaterPatch::new));

        @Override
        public MapCodec<WaterPatch> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            boolean mid = false;
            boolean adjacent = false;
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (level.getFluidState(origin.offset(x, 0, z)).is(Fluids.WATER)) {
                        mid |= x == 0 && z == 0;
                        adjacent |= x != 0 || z != 0;
                    }
                }
            }
            if (!mid || !adjacent) {
                return false;
            }
            int r = random.nextInt(radius - 2) + 2;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + z * z > r * r) {
                        continue;
                    }
                    for (int y = -halfHeight; y <= halfHeight; y++) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (inReach(origin, pos) && target.test(level, pos) && random.nextInt(3) != 0) {
                            level.setBlock(pos, state, 2);
                        }
                    }
                }
            }
            return true;
        }
    }

    /** LOTRWorldGenSurfaceGravel: a speckled disc of gravel or coarse dirt on the dirt/grass surface. */
    record SurfacePatch() implements Feature {
        static final MapCodec<SurfacePatch> CODEC = MapCodec.unit(SurfacePatch::new);

        @Override
        public MapCodec<SurfacePatch> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            int r = Mth.nextInt(random, 2, 8);
            int chance = Mth.nextInt(random, 3, 9);
            BlockState state = (random.nextBoolean() ? Blocks.GRAVEL : Blocks.COARSE_DIRT).defaultBlockState();
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + z * z >= r * r || random.nextInt(chance) != 0) {
                        continue;
                    }
                    int cx = origin.getX() + x;
                    int cz = origin.getZ() + z;
                    BlockPos pos = new BlockPos(cx, topSolid(level, cx, cz) - 1, cz);
                    BlockState here = level.getBlockState(pos);
                    if (here.isSolidRender() && here.is(BlockTags.DIRT)) {
                        set(level, origin, pos, state);
                    }
                }
            }
            return true;
        }
    }

    /** LOTRWorldGenBlastedLand(true): a burnt scar of waste blocks with a few fires near its middle. */
    record BlastedLand() implements Feature {
        static final MapCodec<BlastedLand> CODEC = MapCodec.unit(BlastedLand::new);

        @Override
        public MapCodec<BlastedLand> codec() {
            return CODEC;
        }

        private static boolean blastable(BlockState state) {
            return state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) || state.is(Blocks.STONE);
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!blastable(level.getBlockState(origin.below()))) {
                return false;
            }
            BlockState waste = block("lotr:waste_block").defaultBlockState();
            int radius = 5 + random.nextInt(8);
            for (int x = -radius; x <= radius; x++) {
                for (int y = -radius / 2; y <= radius / 2; y++) {
                    for (int z = -radius; z <= radius; z++) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (!blastable(level.getBlockState(pos))) {
                            continue;
                        }
                        double d = Math.sqrt(x * x + y * y + z * z);
                        if (random.nextInt(Math.max(1, Mth.floor(d / 2.0))) == 0) {
                            set(level, origin, pos, waste);
                        }
                        if (d < radius / 2.0 && random.nextInt(10) == 0 && !level.getBlockState(pos.above()).isSolidRender()) {
                            set(level, origin, pos, waste);
                            set(level, origin, pos.above(), Blocks.FIRE.defaultBlockState());
                        }
                    }
                }
            }
            return true;
        }
    }

    /** Places {@code feature} after turning the ground below into dirt, restoring it if nothing grew (desert oaks on sand). */
    record OnDirt(Holder<PlacedFeature> feature) implements Feature {
        static final MapCodec<OnDirt> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                PlacedFeature.CODEC.fieldOf("feature").forGetter(OnDirt::feature)).apply(i, OnDirt::new));

        @Override
        public MapCodec<OnDirt> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            BlockPos below = origin.below();
            BlockState previous = level.getBlockState(below);
            level.setBlock(below, Blocks.DIRT.defaultBlockState(), 2);
            if (feature.value().place(level, generator, random, origin)) {
                return true;
            }
            level.setBlock(below, previous, 2);
            return false;
        }
    }

    /**
     * Old LOTRBiomeDecorator tree clusters: every {@code size}-block cell rolls (seeded by its position, so neighbouring
     * chunks of one cell agree) a 1/{@code chance} chance of 6..10 extra trees per chunk.
     */
    record TreeCluster(int size, int chance) implements RepeatingPlacement {
        static final MapCodec<TreeCluster> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 256).fieldOf("size").forGetter(TreeCluster::size),
                Codec.intRange(1, 10000).fieldOf("chance").forGetter(TreeCluster::chance)).apply(i, TreeCluster::new));

        @Override
        public MapCodec<TreeCluster> codec() {
            return CODEC;
        }

        @Override
        public int count(RandomSource random, BlockPos origin) {
            // origin is the decorated chunk's corner, like the old chunkX/chunkZ
            long seed = origin.getX() / size * 3129871L ^ origin.getZ() / size * 116129781L;
            seed = seed * seed * 42317861L + seed * 11L;
            return new Random(seed).nextInt(chance) == 0 ? 6 + random.nextInt(5) : 0;
        }
    }
}
