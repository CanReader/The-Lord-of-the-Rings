package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenFir. */
final class LOTRTreesFir extends LOTRTreesGen {
    LOTRTreesFir() {
        wood = block("lotr:fir_log");
        leaves = block("lotr:fir_leaves");
        minHeight = 6;
        maxHeight = 13;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = range(random, minHeight, maxHeight);
        boolean flag = true;
        if (j >= worldBottom + 1 && height + 2 <= worldTop) {
            for (int j1 = j; j1 <= j + height + 2; ++j1) {
                int range = 1;
                if (j1 == j) {
                    range = 0;
                }
                if (j1 >= j + height - 1) {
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
        } else {
            flag = false;
        }
        if (!canSustainPlant(i, j - 1, k)) {
            flag = false;
        }
        if (!flag) {
            return false;
        }
        onPlantGrow(i, j - 1, k);
        int leafLevel = j + height + 2;
        int leafLayers = 3;
        for (int l = 0; l <= leafLayers * 2; ++l) {
            int leafRange = l / 2;
            for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
                for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                    BlockState block = getBlock(i1, leafLevel, k1);
                    int i2 = Math.abs(i1 - i);
                    if (i2 + Math.abs(k1 - k) > leafRange || !block.canBeReplaced() && !isLeaves(block)) {
                        continue;
                    }
                    setBlockAndNotifyAdequately(i1, leafLevel, k1, leaves);
                }
            }
            --leafLevel;
        }
        for (int j1 = 0; j1 < height; ++j1) {
            setBlockAndNotifyAdequately(i, j + j1, k, wood);
        }
        return true;
    }
}
