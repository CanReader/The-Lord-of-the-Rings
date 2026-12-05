package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenOlive. */
final class LOTRTreesOlive extends LOTRTreesGen {
    LOTRTreesOlive() {
        wood = block("lotr:olive_log");
        leaves = block("lotr:olive_leaves");
        minHeight = 4;
        maxHeight = 5;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int extraTrunk = extraTrunkWidth;
        int height = range(random, minHeight, maxHeight);
        int leafStart = j + height - 3 + random.nextInt(2);
        int leafTop = j + height;
        boolean flag = true;
        if (j >= worldBottom + 1 && j + height + 1 <= worldTop) {
            for (int j1 = j; j1 <= j + height + 1; ++j1) {
                int range = 1;
                if (j1 == j) {
                    range = 0;
                }
                if (j1 >= leafStart) {
                    range = 2;
                }
                for (int i1 = i - range; i1 <= i + extraTrunk + range && flag; ++i1) {
                    for (int k1 = k - range; k1 <= k + extraTrunk + range && flag; ++k1) {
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
            boolean canGrow = true;
            for (int i1 = i; i1 <= i + extraTrunk && canGrow; ++i1) {
                for (int k1 = k; k1 <= k + extraTrunk && canGrow; ++k1) {
                    if (canSustainPlant(i1, j - 1, k1)) {
                        continue;
                    }
                    canGrow = false;
                }
            }
            if (canGrow) {
                for (int i1 = i; i1 <= i + extraTrunk; ++i1) {
                    for (int k1 = k; k1 <= k + extraTrunk; ++k1) {
                        onPlantGrow(i1, j - 1, k1);
                    }
                }
                for (int j1 = leafStart; j1 <= leafTop; ++j1) {
                    int leafRange = j1 == leafTop ? 2 : j1 == leafStart ? 1 : 3;
                    for (int i1 = i - leafRange; i1 <= i + extraTrunk + leafRange; ++i1) {
                        for (int k1 = k - leafRange; k1 <= k + extraTrunk + leafRange; ++k1) {
                            int i2 = Math.abs(i1 - i);
                            int k2 = Math.abs(k1 - k);
                            if (extraTrunk > 0) {
                                if (i1 > i) {
                                    i2 -= extraTrunk;
                                }
                                if (k1 > k) {
                                    k2 -= extraTrunk;
                                }
                            }
                            if (i2 + k2 > 4 || (i2 >= leafRange || k2 >= leafRange) && random.nextInt(3) == 0) {
                                continue;
                            }
                            BlockState block = getBlock(i1, j1, k1);
                            if (!block.canBeReplaced() && !isLeaves(block)) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i1, j1, k1, leaves);
                        }
                    }
                }
                for (int j1 = j; j1 < j + height; ++j1) {
                    for (int i1 = i; i1 <= i + extraTrunk; ++i1) {
                        for (int k1 = k; k1 <= k + extraTrunk; ++k1) {
                            setBlockAndNotifyAdequately(i1, j1, k1, wood);
                        }
                    }
                }
                if (extraTrunk > 0) {
                    for (int i1 = i - 1; i1 <= i + extraTrunk + 1; ++i1) {
                        for (int k1 = k - 1; k1 <= k + extraTrunk + 1; ++k1) {
                            int i2 = Math.abs(i1 - i);
                            int k2 = Math.abs(k1 - k);
                            if (i1 > i) {
                                i2 -= extraTrunk;
                            }
                            if (k1 > k) {
                                k2 -= extraTrunk;
                            }
                            if (random.nextInt(4) == 0) {
                                int rootY = j + random.nextInt(2);
                                while (rootY >= worldBottom && getBlock(i1, rootY, k1).canBeReplaced()) {
                                    setBlockAndNotifyAdequately(i1, rootY, k1, bark());
                                    onPlantGrow(i1, rootY - 1, k1);
                                    --rootY;
                                    random.nextInt(3);
                                }
                            }
                            if (random.nextInt(4) != 0 || i2 != 0 && k2 != 0) {
                                continue;
                            }
                            BlockState block = getBlock(i1, leafStart, k1);
                            if (!block.canBeReplaced() && !isLeaves(block)) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i1, leafStart, k1, wood);
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }
}
