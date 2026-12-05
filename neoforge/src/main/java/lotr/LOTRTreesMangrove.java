package lotr;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenMangrove. */
final class LOTRTreesMangrove extends LOTRTreesGen {
    LOTRTreesMangrove() {
        wood = block("lotr:mangrove_log");
        leaves = block("lotr:mangrove_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = 6 + random.nextInt(5);
        boolean flag = true;
        if (j >= worldBottom + 1 && j + height + 1 <= worldTop) {
            for (int j1 = j; j1 <= j + 1 + height; ++j1) {
                int range = 1;
                if (j1 == j) {
                    range = 0;
                }
                if (j1 >= j + 1 + height - 2) {
                    range = 2;
                }
                for (int i1 = i - range; i1 <= i + range && flag; ++i1) {
                    for (int k1 = k - range; k1 <= k + range && flag; ++k1) {
                        if (j1 >= worldBottom && j1 < worldTop && isReplaceable(i1, j1, k1)) {
                            continue;
                        }
                        flag = false;
                    }
                }
            }
            if (!flag) {
                return false;
            }
            // sapling soil or dead bush soil (sand)
            boolean canGrow = canSustainPlant(i, j - 1, k) || Blocks.DEAD_BUSH.defaultBlockState().canSurvive(world, new BlockPos(i, j, k));
            if (canGrow) {
                onPlantGrow(i, j - 1, k);
                int leafStart = 3;
                int leafRangeMin = 0;
                int leafRangeFactor = 2;
                for (int j1 = j - leafStart + height; j1 <= j + height; ++j1) {
                    int j2 = j1 - (j + height);
                    int leafRange = leafRangeMin + 1 - j2 / leafRangeFactor;
                    for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
                        int i2 = i1 - i;
                        for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                            int k2 = k1 - k;
                            BlockState block = getBlock(i1, j1, k1);
                            // Block.canBeReplacedByLeaves: not an opaque cube
                            if (Math.abs(i2) == leafRange && Math.abs(k2) == leafRange && (random.nextInt(2) == 0 || j2 == 0) || block.isSolidRender()) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i1, j1, k1, leaves);
                            if (random.nextInt(8) == 0 && isAirBlock(i1 - 1, j1, k1)) {
                                growVines(random, i1 - 1, j1, k1, 8);
                            }
                            if (random.nextInt(8) == 0 && isAirBlock(i1 + 1, j1, k1)) {
                                growVines(random, i1 + 1, j1, k1, 2);
                            }
                            if (random.nextInt(8) == 0 && isAirBlock(i1, j1, k1 - 1)) {
                                growVines(random, i1, j1, k1 - 1, 1);
                            }
                            if (random.nextInt(8) != 0 || !isAirBlock(i1, j1, k1 + 1)) {
                                continue;
                            }
                            growVines(random, i1, j1, k1 + 1, 4);
                        }
                    }
                }
                for (int j1 = 0; j1 < height; ++j1) {
                    BlockState block = getBlock(i, j + j1, k);
                    if (!block.canBeReplaced() && !isLeaves(block)) {
                        continue;
                    }
                    setBlockAndNotifyAdequately(i, j + j1, k, wood);
                }
                for (int i1 = i - 1; i1 <= i + 1; ++i1) {
                    for (int k1 = k - 1; k1 <= k + 1; ++k1) {
                        int i2 = i1 - i;
                        int k2 = k1 - k;
                        if (Math.abs(i2) == Math.abs(k2)) {
                            continue;
                        }
                        int rootX = i1;
                        int rootY = j + 1 + random.nextInt(3);
                        int rootZ = k1;
                        int xWay = Integer.signum(i2);
                        int zWay = Integer.signum(k2);
                        // the old loop tested (rootX, rootY, k1), not rootZ
                        while (rootY >= worldBottom && getBlock(rootX, rootY, k1).canBeReplaced()) {
                            setBlockAndNotifyAdequately(rootX, rootY, rootZ, bark());
                            onPlantGrow(rootX, rootY - 1, rootZ);
                            --rootY;
                            if (random.nextInt(3) > 0) {
                                rootX += xWay;
                                rootZ += zWay;
                            }
                            random.nextInt(3);
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }

    private void growVines(RandomSource random, int i, int j, int k, int meta) {
        BlockState vine = vine("minecraft:vine", meta);
        setBlockAndNotifyAdequately(i, j, k, vine);
        int vines = 0;
        while (isAirBlock(i, --j, k) && j >= worldBottom && vines < 2 + random.nextInt(3)) {
            setBlockAndNotifyAdequately(i, j, k, vine);
            ++vines;
        }
    }
}
