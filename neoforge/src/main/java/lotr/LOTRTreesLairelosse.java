package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenLairelosse. */
final class LOTRTreesLairelosse extends LOTRTreesGen {
    LOTRTreesLairelosse() {
        wood = block("lotr:lairelosse_log");
        leaves = block("lotr:lairelosse_leaves");
        minHeight = 5;
        maxHeight = 8;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int extraTrunk = extraTrunkWidth;
        int height = range(random, minHeight, maxHeight);
        int leafStart = j + 1 + extraTrunk + random.nextInt(3);
        int leafTop = j + height + 1;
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
                for (int i12 = i - range; i12 <= i + extraTrunk + range && flag; ++i12) {
                    for (int k12 = k - range; k12 <= k + extraTrunk + range && flag; ++k12) {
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
                int leafRange = 0;
                int maxRange = 2;
                for (int j1 = leafTop; j1 >= leafStart; --j1) {
                    if (j1 >= leafTop - 1) {
                        leafRange = 0;
                    } else if (++leafRange > 2) {
                        leafRange = 1;
                    }
                    for (int i13 = i - maxRange; i13 <= i + extraTrunk + maxRange; ++i13) {
                        for (int k13 = k - maxRange; k13 <= k + extraTrunk + maxRange; ++k13) {
                            int i2 = Math.abs(i13 - i);
                            int k2 = Math.abs(k13 - k);
                            if (i13 > i) {
                                i2 -= extraTrunk;
                            }
                            if (k13 > k) {
                                k2 -= extraTrunk;
                            }
                            if (i2 + k2 > leafRange) {
                                continue;
                            }
                            BlockState block = getBlock(i13, j1, k13);
                            if (!block.canBeReplaced() && !isLeaves(block)) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i13, j1, k13, leaves);
                        }
                    }
                }
                for (int j1 = j; j1 < j + height; ++j1) {
                    for (int i13 = i; i13 <= i + extraTrunk; ++i13) {
                        for (int k13 = k; k13 <= k + extraTrunk; ++k13) {
                            setBlockAndNotifyAdequately(i13, j1, k13, wood);
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }
}
