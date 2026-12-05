package lotr;

import com.google.common.collect.Iterables;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;

/**
 * Base of the ported 1.7.10 WorldGenAbstractTree generators: the old (i, j, k) block access on a 26.3 WorldGenLevel, so
 * each port keeps its old generate() maths and random calls. Old (Block, meta) pairs become BlockStates: wood meta | 4/8
 * is {@link #woodAxis}, meta | 12 (bark on all sides) is {@link #bark}.
 */
abstract class LOTRTreesGen {
    /** 1.7.10 net.minecraft.util.Direction.offsetX / offsetZ (0 south, 1 west, 2 north, 3 east). */
    static final int[] DIR_X = {0, -1, 0, 1};
    static final int[] DIR_Z = {1, 0, -1, 0};
    /** Config from the feature JSON (old constructor args / setters); generators set their old defaults first. */
    BlockState wood;
    BlockState leaves;
    int minHeight;
    int maxHeight;
    int trunkWidth;
    int extraTrunkWidth;
    float heightFactor = 1f;
    Set<String> options = Set.of();
    /** Old doBlockNotify flag: true when grown from a sapling in a live world, false during world generation. */
    boolean notify;
    WorldGenLevel world;
    /** Old 1.7.10 world bounds: 0 and 256 became the level's min Y and max Y + 1. */
    int worldBottom;
    int worldTop;
    private final Set<BlockPos> logs = new HashSet<>();
    private final Set<BlockPos> placed = new HashSet<>();

    abstract boolean generate(RandomSource random, int i, int j, int k);

    /** Runs the old generate() and, like TreeFeature, gives the placed leaves their distance to the nearest log. */
    final boolean place(WorldGenLevel level, RandomSource random, BlockPos pos) {
        world = level;
        notify = !(level instanceof WorldGenRegion);
        worldBottom = level.getMinY();
        worldTop = level.getMaxY() + 1;
        if (!generate(random, pos.getX(), pos.getY(), pos.getZ())) {
            return false;
        }
        BoundingBox.encapsulatingPositions(placed).ifPresent(bounds -> {
            DiscreteVoxelShape shape = updateLeaves(bounds);
            StructureTemplate.updateShapeAtEdge(world, 3, shape, bounds.minX(), bounds.minY(), bounds.minZ());
        });
        return true;
    }

    boolean option(String name) {
        return options.contains(name);
    }

    // --- old World / Block access ---

    /** World generation may only touch the 3x3 chunks around the decorated one; old trees cascaded into further chunks. */
    boolean inZone(BlockPos pos) {
        return !(world instanceof WorldGenRegion region) || region.isWithinWriteZone(pos);
    }

    BlockState getBlock(int i, int j, int k) {
        BlockPos pos = new BlockPos(i, j, k);
        // shortcut: blocks beyond the write zone read as air and are not placed, so huge trees are clipped there;
        // upgrade by turning the huge trees (fangorn, mallorn extreme, green oak extreme) into structures
        return inZone(pos) ? world.getBlockState(pos) : Blocks.AIR.defaultBlockState();
    }

    void setBlockAndNotifyAdequately(int i, int j, int k, BlockState state) {
        BlockPos pos = new BlockPos(i, j, k);
        if (j < worldBottom || j >= worldTop || !inZone(pos)) {
            return;
        }
        world.setBlock(pos, state, 19);
        placed.add(pos);
        if (state.is(BlockTags.LOGS)) {
            logs.add(pos);
        }
    }

    /** WorldGenAbstractTree.isReplaceable: air, leaves, wood, grass, dirt, saplings, vines (+ 26.x replaceable_by_trees plants). */
    boolean isReplaceable(int i, int j, int k) {
        BlockState s = getBlock(i, j, k);
        return s.isAir() || isLeaves(s) || isWood(s) || s.is(BlockTags.SAPLINGS) || s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT)
                || s.getBlock() instanceof VineBlock || s.is(BlockTags.REPLACEABLE_BY_TREES);
    }

    boolean isAirBlock(int i, int j, int k) {
        return getBlock(i, j, k).isAir();
    }

    static boolean isLeaves(BlockState s) {
        return s.is(BlockTags.LEAVES);
    }

    static boolean isWood(BlockState s) {
        return s.is(BlockTags.LOGS);
    }

    /** LOTRMod.isOpaque / Block.isOpaqueCube; true outside the write zone so the old downward root loops stop there. */
    boolean isOpaque(int i, int j, int k) {
        BlockPos pos = new BlockPos(i, j, k);
        return !inZone(pos) || j < worldBottom || world.getBlockState(pos).isSolidRender();
    }

    /** Block.canSustainPlant(..., UP, sapling): the soil a vanilla sapling survives on. */
    boolean canSustainPlant(int i, int j, int k) {
        BlockPos pos = new BlockPos(i, j + 1, k);
        return inZone(pos) && Blocks.OAK_SAPLING.defaultBlockState().canSurvive(world, pos);
    }

    /** Block.onPlantGrow: grass and farmland below a trunk turn into dirt (LOTR mud grass into mud). */
    void onPlantGrow(int i, int j, int k) {
        BlockState s = getBlock(i, j, k);
        if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.FARMLAND)) {
            setBlockAndNotifyAdequately(i, j, k, Blocks.DIRT.defaultBlockState());
        } else if (s.getBlock() == block("lotr:jungle_grass").getBlock()) {
            setBlockAndNotifyAdequately(i, j, k, block("lotr:jungle_mud"));
        }
    }

    // --- blocks ---

    static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.parse(id)).defaultBlockState();
    }

    /** Old log meta | 4 (x axis) / | 8 (z axis). */
    BlockState woodAxis(Direction.Axis axis) {
        return wood.trySetValue(RotatedPillarBlock.AXIS, axis);
    }

    /** Old log meta | 12 (bark on all sides): the vanilla *_wood block, else the upright log (LOTR logs have no bark block). */
    BlockState bark() {
        Identifier id = BuiltInRegistries.BLOCK.getKey(wood.getBlock());
        Identifier barkId = id.withPath(id.getPath().replace("_log", "_wood"));
        return id.getNamespace().equals("minecraft") && BuiltInRegistries.BLOCK.containsKey(barkId)
                ? BuiltInRegistries.BLOCK.getValue(barkId).defaultBlockState() : wood;
    }

    /** Old vine meta: 1 south, 2 west, 4 north, 8 east (the side the vine hangs on). */
    static BlockState vine(String id, int meta) {
        return block(id).setValue(VineBlock.SOUTH, (meta & 1) != 0).setValue(VineBlock.WEST, (meta & 2) != 0)
                .setValue(VineBlock.NORTH, (meta & 4) != 0).setValue(VineBlock.EAST, (meta & 8) != 0);
    }

    /** LOTRBlockHangingFruit meta l: ForgeDirection(l + 2) points at the log, the port's FACING does the same. */
    static BlockState hangingFruit(String id, int meta) {
        return block(id).setValue(HorizontalDirectionalBlock.FACING, Direction.from3DDataValue(meta + 2));
    }

    /** MathHelper.getRandomIntegerInRange. */
    static int range(RandomSource random, int min, int max) {
        return min >= max ? min : random.nextInt(max - min + 1) + min;
    }

    /** TreeFeature.updateLeaves: leaves placed with distance 7 get their distance to the nearest log. */
    private DiscreteVoxelShape updateLeaves(BoundingBox bounds) {
        DiscreteVoxelShape shape = new BitSetDiscreteVoxelShape(bounds.getXSpan(), bounds.getYSpan(), bounds.getZSpan());
        List<Set<BlockPos>> toCheck = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            toCheck.add(new HashSet<>());
        }
        BlockPos.MutableBlockPos neighborPos = new BlockPos.MutableBlockPos();
        int smallestDistance = 0;
        toCheck.get(0).addAll(logs);
        while (true) {
            while (smallestDistance >= 7 || !toCheck.get(smallestDistance).isEmpty()) {
                if (smallestDistance >= 7) {
                    return shape;
                }
                var iterator = toCheck.get(smallestDistance).iterator();
                BlockPos pos = iterator.next();
                iterator.remove();
                if (bounds.isInside(pos)) {
                    if (smallestDistance != 0) {
                        BlockState state = world.getBlockState(pos);
                        world.setBlock(pos, state.setValue(BlockStateProperties.DISTANCE, smallestDistance), 19);
                    }
                    shape.fill(pos.getX() - bounds.minX(), pos.getY() - bounds.minY(), pos.getZ() - bounds.minZ());
                    for (Direction direction : Direction.values()) {
                        neighborPos.setWithOffset(pos, direction);
                        if (bounds.isInside(neighborPos) && inZone(neighborPos)) {
                            int x = neighborPos.getX() - bounds.minX();
                            int y = neighborPos.getY() - bounds.minY();
                            int z = neighborPos.getZ() - bounds.minZ();
                            if (!shape.isFull(x, y, z)) {
                                OptionalInt distance = LeavesBlock.getOptionalDistanceAt(world.getBlockState(neighborPos));
                                if (distance.isPresent()) {
                                    int newDistance = Math.min(distance.getAsInt(), smallestDistance + 1);
                                    if (newDistance < 7) {
                                        toCheck.get(newDistance).add(neighborPos.immutable());
                                        smallestDistance = Math.min(smallestDistance, newDistance);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            smallestDistance++;
        }
    }
}
