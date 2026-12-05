package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenAspen; extra_trunk_width 1 is the 2x2 large aspen. */
final class LOTRTreesAspen extends LOTRTreesGen {
    LOTRTreesAspen() {
        wood = block("lotr:aspen_log");
        leaves = block("lotr:aspen_leaves");
        minHeight = 8;
        maxHeight = 15;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int extraTrunk = extraTrunkWidth;
        int height = range(random, minHeight, maxHeight);
        int leafMin = 3 + random.nextInt(3);
        leafMin = j + leafMin - 1;
        int leafTop = j + height + 1;
        boolean flag = true;
        if (j >= worldBottom + 1 && height + 1 <= worldTop) {
            for (int j1 = j; j1 <= j + height + 1; ++j1) {
                int range = 1;
                if (j1 == j) {
                    range = 0;
                }
                if (j1 >= leafMin) {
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
        } else {
            flag = false;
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
        if (!canGrow) {
            return false;
        }
        for (int i1 = i; i1 <= i + extraTrunk; ++i1) {
            for (int k1 = k; k1 <= k + extraTrunk; ++k1) {
                onPlantGrow(i1, j - 1, k1);
            }
        }
        for (int j1 = leafMin; j1 <= leafTop; ++j1) {
            int leafWidth = 2;
            if (j1 >= leafTop - 1) {
                leafWidth = 0;
            } else if (j1 >= leafTop - 3 || j1 <= leafMin + 1 || random.nextInt(4) == 0) {
                leafWidth = 1;
            }
            int branches = 4 + random.nextInt(5);
            for (int b = 0; b < branches; ++b) {
                int i1 = i;
                int k1 = k;
                if (extraTrunk > 0) {
                    i1 += random.nextInt(extraTrunk + 1);
                    k1 += random.nextInt(extraTrunk + 1);
                }
                int i2 = i1;
                int k2 = k1;
                int length = 4 + random.nextInt(8);
                BlockState block;
                for (int l = 0; l < (length *= extraTrunk + 1) && Math.abs(i2 - i1) <= leafWidth && Math.abs(k2 - k1) <= leafWidth
                        && ((block = getBlock(i2, j1, k2)).canBeReplaced() || isLeaves(block)); ++l) {
                    setBlockAndNotifyAdequately(i2, j1, k2, leaves);
                    switch (random.nextInt(4)) {
                        case 0 -> --i2;
                        case 1 -> ++i2;
                        case 2 -> --k2;
                        default -> ++k2;
                    }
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
        return true;
    }
}
