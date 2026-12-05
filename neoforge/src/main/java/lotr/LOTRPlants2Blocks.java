package lotr;

import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SpreadingSnowyBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Small behaviour classes for 1.7.10 plants that have no direct vanilla equivalent (used by {@link LOTRPlants2}). */
final class LOTRPlants2Blocks {
    static final TagKey<Block> MORDOR_SURFACE = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(LOTR.MODID, "mordor_surface"));

    private LOTRPlants2Blocks() {}

    /** Bush-like plant with its own shape and soil rule (LOTRBlockGrass.setSandy, LOTRBlockMordorPlant, clover). */
    static class Plant extends VegetationBlock {
        private final VoxelShape shape;
        private final Predicate<BlockState> soil;

        Plant(Properties p, VoxelShape shape, Predicate<BlockState> soil) {
            super(p);
            this.shape = shape;
            this.soil = soil;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return shape.move(state.getOffset(pos));
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return soil.test(state);
        }
    }

    /** LOTRBlockMorgulShroom: grows on Mordor surface blocks and spreads when water is near. */
    static class MorgulShroom extends Plant {
        MorgulShroom(Properties p) {
            super(p, Block.column(6.4, 0, 6.4), s -> s.is(MORDOR_SURFACE));
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (random.nextInt(10) != 0) {
                return;
            }
            BlockPos below = pos.below();
            boolean water = false;
            for (BlockPos q : BlockPos.betweenClosed(below.offset(-2, 0, -2), below.offset(2, 0, 2))) {
                water |= level.getFluidState(q).is(FluidTags.WATER);
            }
            BlockPos target = pos.offset(random.nextInt(3) - 1, random.nextInt(3) - 1, random.nextInt(3) - 1);
            if (water && level.isEmptyBlock(target) && state.canSurvive(level, target)) {
                level.setBlockAndUpdate(target, state);
            }
        }
    }

    /** LOTRBlockMarshLights: invisible, untargetable block that must sit on water. */
    static class MarshLights extends Block {
        MarshLights(Properties p) {
            super(p);
        }

        @Override
        protected RenderShape getRenderShape(BlockState state) {
            return RenderShape.INVISIBLE;
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Shapes.empty();
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getFluidState(pos.below()).is(FluidTags.WATER);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
        }
    }

    /** LOTRBlockHangingFruit (banana, date): hangs on the side of a log; FACING points at the log. */
    static class HangingFruit extends HorizontalDirectionalBlock {
        private final Map<Direction, VoxelShape> shapes;

        HangingFruit(Properties p, VoxelShape north) {
            super(p);
            shapes = Shapes.rotateHorizontal(north);
            registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FACING);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return shapes.get(state.getValue(FACING));
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.relative(state.getValue(FACING))).is(BlockTags.LOGS);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            Direction face = context.getClickedFace();
            if (face.getAxis().isVertical()) {
                return null;
            }
            BlockState state = defaultBlockState().setValue(FACING, face.getOpposite());
            return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
        }
    }

    /** LOTRBlockBerryBush: full leafy bush; berries regrow, right-click picks them. */
    static class BerryBush extends Block implements BonemealableBlock {
        static final BooleanProperty BERRIES = BooleanProperty.create("berries");
        private final Supplier<? extends ItemLike> berry;

        BerryBush(Properties p, Supplier<? extends ItemLike> berry) {
            super(p);
            this.berry = berry;
            registerDefaultState(defaultBlockState().setValue(BERRIES, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BERRIES);
        }

        @Override
        protected boolean isRandomlyTicking(BlockState state) {
            return !state.getValue(BERRIES);
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (random.nextFloat() < growth(level, pos)) {
                level.setBlock(pos, state.setValue(BERRIES, true), 3);
            }
        }

        // 1.7.10 getGrowthFactor: fast on farmland, slow (light / 2000) on plain soil
        private static float growth(ServerLevel level, BlockPos pos) {
            BlockPos below = pos.below();
            int light = level.getMaxLocalRawBrightness(pos.above());
            float rain = level.isRaining() ? 3 : 1;
            if (level.getBlockState(below).is(BlockTags.SUPPORTS_CROPS) && light >= 9) {
                float growth = 1;
                boolean adjacentBush = false;
                for (BlockPos q : BlockPos.betweenClosed(below.offset(-1, 0, -1), below.offset(1, 0, 1))) {
                    BlockState soil = level.getBlockState(q);
                    float f = soil.is(BlockTags.SUPPORTS_CROPS) ? (soil.isFertile(level, q) ? 3 : 1) : 0;
                    boolean centre = q.equals(below);
                    growth += centre ? f : f / 4;
                    adjacentBush |= !centre && level.getBlockState(q.above()).getBlock() instanceof BerryBush;
                }
                return (adjacentBush ? growth / 2 : growth) * rain / 150f;
            }
            return level.getBlockState(below).is(BlockTags.SUPPORTS_VEGETATION) ? light / 2000f * rain : 0;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!state.getValue(BERRIES)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                popResource(level, pos, new ItemStack(berry.get(), 1 + level.getRandom().nextInt(4)));
                level.setBlock(pos, state.setValue(BERRIES, false), 3);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
            return !state.getValue(BERRIES);
        }

        @Override
        public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
            return true;
        }

        @Override
        public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
            if (random.nextInt(3) == 0) {
                level.setBlock(pos, state.setValue(BERRIES, true), 3);
            }
        }
    }

    /** LOTRBlockCorn: sugar-cane-like stalk up to 3 high; upper segments grow corn that is picked by right-click. */
    static class Corn extends SugarCaneBlock implements BonemealableBlock {
        static final BooleanProperty CORN = BooleanProperty.create("corn");
        private final Supplier<? extends ItemLike> corn;

        Corn(Properties p, Supplier<? extends ItemLike> corn) {
            super(p);
            this.corn = corn;
            registerDefaultState(defaultBlockState().setValue(CORN, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(CORN);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return level.getBlockState(pos.below()).is(BlockTags.SUPPORTS_CROPS) || super.canSurvive(state, level, pos);
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            int height = 1;
            while (level.getBlockState(pos.below(height)).is(this)) {
                height++;
            }
            if (level.isEmptyBlock(pos.above()) && height < 3) {
                int age = state.getValue(AGE);
                if (age >= 7) {
                    level.setBlockAndUpdate(pos.above(), defaultBlockState());
                }
                state = state.setValue(AGE, age >= 7 ? 0 : age + 1);
            }
            if (!state.getValue(CORN) && height > 1 && random.nextFloat() < growth(level, pos.below(height - 1))) {
                state = state.setValue(CORN, true);
            }
            level.setBlock(pos, state, 2);
        }

        private static float growth(Level level, BlockPos bottom) {
            BlockState soil = level.getBlockState(bottom.below());
            float growth = soil.is(BlockTags.SUPPORTS_CROPS) ? (soil.isFertile(level, bottom.below()) ? 9 : 3) : 1;
            return (level.isRaining() ? growth * 3 : growth) / 250f;
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!state.getValue(CORN)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                popResource(level, pos, new ItemStack(corn.get(), level.getRandom().nextInt(4) == 0 ? 2 : 1));
                level.setBlock(pos, state.setValue(CORN, false), 3);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
            boolean bottom = !level.getBlockState(pos.below()).is(this);
            return bottom ? level.isEmptyBlock(pos.above()) : !state.getValue(CORN);
        }

        @Override
        public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
            return true;
        }

        @Override
        public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
            if (!level.getBlockState(pos.below()).is(this)) {
                level.setBlockAndUpdate(pos.above(), defaultBlockState());
            } else if (random.nextInt(2) == 0) {
                level.setBlock(pos, state.setValue(CORN, true), 3);
            }
        }
    }

    /** LOTRBlockMudGrass: spreads onto / decays into jungle mud; 1.7.10 delegated bone meal to vanilla grass. */
    static class JungleGrass extends SpreadingSnowyBlock implements BonemealableBlock {
        JungleGrass(Properties p) {
            super(p, ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(LOTR.MODID, "jungle_mud")));
        }

        @Override
        public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
            return ((BonemealableBlock) Blocks.GRASS_BLOCK).isValidBonemealTarget(level, pos, state, source);
        }

        @Override
        public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
            return true;
        }

        @Override
        public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
            ((BonemealableBlock) Blocks.GRASS_BLOCK).performBonemeal(level, random, pos, state, source);
        }
    }

    /** LOTRBlockGrapevine(false): the wooden post grapes are planted on. */
    static class GrapevinePost extends Block {
        GrapevinePost(Properties p) {
            super(p);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.column(4, 0, 16);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            BlockState below = level.getBlockState(pos.below());
            return below.isFaceSturdy(level, pos.below(), Direction.UP) || below.is(BlockTags.SUPPORTS_CROPS)
                    || below.getBlock() instanceof GrapevinePost || below.getBlock() instanceof Grapevine;
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir,
                BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
            return state.canSurvive(level, pos) ? state : Blocks.AIR.defaultBlockState();
        }

        /** Farmland within 3 blocks below, through other grapevine blocks. */
        static BlockPos farmlandBelow(BlockGetter level, BlockPos pos) {
            for (int i = 1; i <= 3; i++) {
                BlockState s = level.getBlockState(pos.below(i));
                if (s.is(BlockTags.SUPPORTS_CROPS)) {
                    return pos.below(i);
                }
                if (!(s.getBlock() instanceof GrapevinePost) && !(s.getBlock() instanceof Grapevine)) {
                    return null;
                }
            }
            return null;
        }
    }

    /** LOTRBlockGrapevine(true): grapes growing on a post; harvesting or breaking it leaves the post. */
    static class Grapevine extends CropBlock {
        private final Supplier<? extends ItemLike> seeds;
        private final Supplier<? extends Block> post;

        Grapevine(Properties p, Supplier<? extends ItemLike> seeds, Supplier<? extends Block> post) {
            super(p);
            this.seeds = seeds;
            this.post = post;
        }

        @Override
        protected ItemLike getBaseSeedId() {
            return seeds.get();
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.column(6 + 6 * getAge(state) / 7.0, 0, 16);
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            return post.get().defaultBlockState().canSurvive(level, pos);
        }

        @Override
        protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            BlockPos farmland = GrapevinePost.farmlandBelow(level, pos);
            if (farmland == null || isMaxAge(state) || level.getMaxLocalRawBrightness(pos.above()) < 9) {
                return;
            }
            float growth = 1;
            for (BlockPos q : BlockPos.betweenClosed(farmland.offset(-1, 0, -1), farmland.offset(1, 0, 1))) {
                BlockState soil = level.getBlockState(q);
                float f = soil.is(BlockTags.SUPPORTS_CROPS) ? (soil.isFertile(level, q) ? 3 : 1) : 0;
                growth += q.equals(farmland) ? f : f / 4;
            }
            if (random.nextInt((int) (80 / growth) + 1) == 0) {
                level.setBlock(pos, getStateForAge(getAge(state) + 1), 2);
            }
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!isMaxAge(state)) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                dropResources(state, level, pos);
                level.setBlock(pos, post.get().defaultBlockState(), 3);
            }
            return InteractionResult.SUCCESS;
        }

        @Override
        public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, ItemStack tool, boolean willHarvest, FluidState fluid) {
            return level.setBlock(pos, post.get().defaultBlockState(), 3);
        }
    }

    /** LOTRItemGrapeSeeds: turns a grapevine post standing over farmland into a growing vine. */
    static class GrapeSeeds extends Item {
        private final Supplier<? extends Block> vine;

        GrapeSeeds(Properties p, Supplier<? extends Block> vine) {
            super(p);
            this.vine = vine;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof GrapevinePost) || GrapevinePost.farmlandBelow(level, pos) == null) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                level.setBlock(pos, vine.get().defaultBlockState(), 3);
                context.getItemInHand().shrink(1);
            }
            return InteractionResult.SUCCESS;
        }
    }
}
