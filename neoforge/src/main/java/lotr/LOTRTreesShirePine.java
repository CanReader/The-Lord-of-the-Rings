package lotr;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenShirePine. */
final class LOTRTreesShirePine extends LOTRTreesGen {
    LOTRTreesShirePine() {
        wood = block("lotr:shire_pine_log");
        leaves = block("lotr:shire_pine_leaves");
        minHeight = 10;
        maxHeight = 20;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = range(random, minHeight, maxHeight);
        int leafHeight = 6 + random.nextInt(4);
        int minLeafHeight = j + height - leafHeight;
        int maxLeafWidth = 2 + random.nextInt(2);
        boolean flag = true;
        if (j < worldBottom + 1 || j + height + 1 > worldTop) {
            return false;
        }
        for (int j1 = j; j1 <= j + 1 + height && flag; ++j1) {
            int checkRange = j1 < minLeafHeight ? 0 : maxLeafWidth;
            for (int i1 = i - checkRange; i1 <= i + checkRange && flag; ++i1) {
                for (int k1 = k - checkRange; k1 <= k + checkRange && flag; ++k1) {
                    if (j1 >= worldBottom && j1 < worldTop && isReplaceable(i1, j1, k1)) {
                        continue;
                    }
                    flag = false;
                }
            }
        }
        if (!flag || !canSustainPlant(i, j - 1, k)) {
            return false;
        }
        onPlantGrow(i, j - 1, k);
        int leafWidth = random.nextInt(2);
        int leafWidthLimit = 1;
        int nextLeafWidth = 0;
        for (int j1 = j + height; j1 >= minLeafHeight; --j1) {
            for (int i1 = i - leafWidth; i1 <= i + leafWidth; ++i1) {
                for (int k1 = k - leafWidth; k1 <= k + leafWidth; ++k1) {
                    int i2 = i1 - i;
                    int k2 = k1 - k;
                    if (leafWidth > 0 && Math.abs(i2) == leafWidth && Math.abs(k2) == leafWidth) {
                        continue;
                    }
                    BlockState block = getBlock(i1, j1, k1);
                    if (!block.canBeReplaced() && !isLeaves(block)) {
                        continue;
                    }
                    setBlockAndNotifyAdequately(i1, j1, k1, leaves);
                }
            }
            if (leafWidth >= leafWidthLimit) {
                leafWidth = nextLeafWidth;
                nextLeafWidth = 1;
                leafWidthLimit++;
                if (leafWidthLimit > maxLeafWidth) {
                    leafWidthLimit = maxLeafWidth;
                }
                continue;
            }
            ++leafWidth;
        }
        int lastDir = -1;
        for (int j1 = j; j1 < j + height; ++j1) {
            int dir;
            setBlockAndNotifyAdequately(i, j1, k, wood);
            if (j1 < j + 3 || j1 >= minLeafHeight || random.nextInt(3) != 0 || (dir = random.nextInt(4)) == lastDir) {
                continue;
            }
            lastDir = dir;
            int length = 1;
            for (int l = 1; l <= length && isReplaceable(i + DIR_X[dir] * l, j1, k + DIR_Z[dir] * l); ++l) {
                setBlockAndNotifyAdequately(i + DIR_X[dir] * l, j1, k + DIR_Z[dir] * l,
                        woodAxis(dir == 0 || dir == 2 ? Direction.Axis.Z : Direction.Axis.X));
            }
        }
        return true;
    }
}
