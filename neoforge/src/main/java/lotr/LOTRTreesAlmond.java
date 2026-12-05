package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenAlmond. */
final class LOTRTreesAlmond extends LOTRTreesGen {
    LOTRTreesAlmond() {
        wood = block("lotr:almond_log");
        leaves = block("lotr:almond_leaves");
        minHeight = 4;
        maxHeight = 5;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = range(random, minHeight, maxHeight);
        int leafStart = j + height - 3;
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
            if (canSustainPlant(i, j - 1, k)) {
                onPlantGrow(i, j - 1, k);
                for (int j1 = leafStart; j1 <= leafTop; ++j1) {
                    int maxRange = 2;
                    int j2 = leafTop - j1;
                    int leafRange = j2 == 0 ? 1 : j2 == 1 ? 2 : j2 == 2 ? 3 : 1;
                    for (int i1 = i - maxRange; i1 <= i + maxRange; ++i1) {
                        for (int k1 = k - maxRange; k1 <= k + maxRange; ++k1) {
                            int i2 = Math.abs(i1 - i);
                            if (i2 + Math.abs(k1 - k) > leafRange) {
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
                    BlockState block = getBlock(i, j1, k);
                    if (!block.canBeReplaced() && !isLeaves(block)) {
                        continue;
                    }
                    setBlockAndNotifyAdequately(i, j1, k, wood);
                }
                return true;
            }
        }
        return false;
    }
}
