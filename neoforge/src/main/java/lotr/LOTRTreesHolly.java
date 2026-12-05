package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenHolly. */
final class LOTRTreesHolly extends LOTRTreesGen {
    LOTRTreesHolly() {
        wood = block("lotr:holly_log");
        leaves = block("lotr:holly_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        if (option("large")) {
            extraTrunkWidth = 1;
        }
        int height = 9 + random.nextInt(6);
        if (extraTrunkWidth > 0) {
            height += 10 + random.nextInt(4);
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
                for (int i1 = i - range; i1 <= i + range + extraTrunkWidth && flag; ++i1) {
                    for (int k1 = k - range; k1 <= k + range + extraTrunkWidth && flag; ++k1) {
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
            boolean flag1 = true;
            for (int i1 = i; i1 <= i + extraTrunkWidth && flag1; ++i1) {
                for (int k1 = k; k1 <= k + extraTrunkWidth && flag1; ++k1) {
                    if (canSustainPlant(i1, j - 1, k1)) {
                        continue;
                    }
                    flag1 = false;
                }
            }
            if (flag1) {
                for (int i1 = i; i1 <= i + extraTrunkWidth; ++i1) {
                    for (int k1 = k; k1 <= k + extraTrunkWidth; ++k1) {
                        onPlantGrow(i1, j - 1, k1);
                    }
                }
                int leafStop = 2 + random.nextInt(2);
                for (int j1 = height; j1 > leafStop; --j1) {
                    if (j1 == height) {
                        for (int i1 = 0; i1 <= extraTrunkWidth; ++i1) {
                            for (int k1 = 0; k1 <= extraTrunkWidth; ++k1) {
                                growLeaves(i + i1, j + j1, k + k1);
                            }
                        }
                        continue;
                    }
                    if (j1 > height - 3 || j1 == leafStop + 1) {
                        for (int i1 = -1; i1 <= 1 + extraTrunkWidth; ++i1) {
                            for (int k1 = -1; k1 <= 1 + extraTrunkWidth; ++k1) {
                                int i2 = i1;
                                if (i2 > 0) {
                                    i2 -= extraTrunkWidth;
                                }
                                int k2 = k1;
                                if (k2 > 0) {
                                    k2 -= extraTrunkWidth;
                                }
                                if (j1 == height - 1 && Math.abs(i2) == 1 && Math.abs(k2) == 1) {
                                    continue;
                                }
                                growLeaves(i + i1, j + j1, k + k1);
                            }
                        }
                        continue;
                    }
                    for (int i1 = -3; i1 <= 3 + extraTrunkWidth; ++i1) {
                        for (int k1 = -3; k1 <= 3 + extraTrunkWidth; ++k1) {
                            int i2 = i1;
                            if (i2 > 0) {
                                i2 -= extraTrunkWidth;
                            }
                            int k2 = k1;
                            if (k2 > 0) {
                                k2 -= extraTrunkWidth;
                            }
                            if (j1 % 2 != 0 && Math.abs(i2) == 2 && Math.abs(k2) == 2
                                    || (Math.abs(i2) >= 3 || Math.abs(k2) >= 3) && (extraTrunkWidth <= 0 || j1 % 2 != 0 || i2 != 0 && k2 != 0)) {
                                continue;
                            }
                            growLeaves(i + i1, j + j1, k + k1);
                        }
                    }
                }
                for (int j1 = 0; j1 < height; ++j1) {
                    for (int i1 = 0; i1 <= extraTrunkWidth; ++i1) {
                        for (int k1 = 0; k1 <= extraTrunkWidth; ++k1) {
                            if (!isReplaceable(i + i1, j + j1, k + k1)) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i + i1, j + j1, k + k1, wood);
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
