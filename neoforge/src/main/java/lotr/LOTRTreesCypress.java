package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenCypress. */
final class LOTRTreesCypress extends LOTRTreesGen {
    LOTRTreesCypress() {
        wood = block("lotr:cypress_log");
        leaves = block("lotr:cypress_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        if (option("large")) {
            extraTrunkWidth = 1;
        }
        int height = 8 + random.nextInt(6);
        if (extraTrunkWidth > 0) {
            height += 5 + random.nextInt(5);
        }
        boolean flag = true;
        if (j >= worldBottom + 1 && j + height + 1 <= worldTop) {
            for (int j1 = j; j1 <= j + 1 + height; ++j1) {
                int range = 1;
                if (j1 == j) {
                    range = 0;
                }
                if (j1 > j + 2 && j1 < j + height - 2) {
                    range = 2;
                    if (extraTrunkWidth > 0) {
                        ++range;
                    }
                }
                for (int i12 = i - range; i12 <= i + range + extraTrunkWidth && flag; ++i12) {
                    for (int k12 = k - range; k12 <= k + range + extraTrunkWidth && flag; ++k12) {
                        if (j1 >= worldBottom && j1 < worldTop && isReplaceable(i12, j1, k12)) {
                            continue;
                        }
                        flag = false;
                    }
                }
            }
            if (!flag) {
                return false;
            }
            boolean canGrow = true;
            for (int i1 = i; i1 <= i + extraTrunkWidth && canGrow; ++i1) {
                for (int k1 = k; k1 <= k + extraTrunkWidth && canGrow; ++k1) {
                    if (canSustainPlant(i1, j - 1, k1)) {
                        continue;
                    }
                    canGrow = false;
                }
            }
            if (canGrow) {
                for (int i1 = i; i1 <= i + extraTrunkWidth; ++i1) {
                    for (int k1 = k; k1 <= k + extraTrunkWidth; ++k1) {
                        onPlantGrow(i1, j - 1, k1);
                    }
                }
                int leafStop = 2 + random.nextInt(2);
                int leafStopHeight = random.nextInt(3);
                if (extraTrunkWidth > 0) {
                    leafStop += 2 + random.nextInt(2);
                    ++leafStopHeight;
                }
                for (int j1 = height + 1; j1 > leafStop; --j1) {
                    if (j1 >= height) {
                        for (int i13 = 0; i13 <= extraTrunkWidth; ++i13) {
                            for (int k13 = 0; k13 <= extraTrunkWidth; ++k13) {
                                growLeaves(i + i13, j + j1, k + k13);
                            }
                        }
                        continue;
                    }
                    if (j1 >= height - 2 || j1 <= leafStop + leafStopHeight) {
                        for (int i13 = -1; i13 <= 1 + extraTrunkWidth; ++i13) {
                            for (int k13 = -1; k13 <= 1 + extraTrunkWidth; ++k13) {
                                int i2 = i13;
                                if (i2 > 0) {
                                    i2 -= extraTrunkWidth;
                                }
                                int k2 = k13;
                                if (k2 > 0) {
                                    k2 -= extraTrunkWidth;
                                }
                                if (Math.abs(i2) == 1 && Math.abs(k2) == 1) {
                                    continue;
                                }
                                growLeaves(i + i13, j + j1, k + k13);
                            }
                        }
                        continue;
                    }
                    for (int i13 = -1; i13 <= 1 + extraTrunkWidth; ++i13) {
                        for (int k13 = -1; k13 <= 1 + extraTrunkWidth; ++k13) {
                            growLeaves(i + i13, j + j1, k + k13);
                        }
                    }
                }
                for (int j1 = 0; j1 < height; ++j1) {
                    for (int i13 = 0; i13 <= extraTrunkWidth; ++i13) {
                        for (int k13 = 0; k13 <= extraTrunkWidth; ++k13) {
                            if (!isReplaceable(i + i13, j + j1, k + k13)) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i + i13, j + j1, k + k13, wood);
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }

    private void growLeaves(int i, int j, int k) {
        BlockState block = getBlock(i, j, k);
        if (block.canBeReplaced() || isLeaves(block)) {
            setBlockAndNotifyAdequately(i, j, k, leaves);
        }
    }
}
