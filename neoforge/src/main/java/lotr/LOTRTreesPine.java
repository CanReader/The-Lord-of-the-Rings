package lotr;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenPine. */
final class LOTRTreesPine extends LOTRTreesGen {
    LOTRTreesPine() {
        wood = block("lotr:pine_log");
        leaves = block("lotr:pine_leaves");
        minHeight = 12;
        maxHeight = 24;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = range(random, minHeight, maxHeight);
        boolean flag = true;
        if (j >= worldBottom + 1 && height + 1 <= worldTop) {
            for (int j1 = j; j1 <= j + height + 1; ++j1) {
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
        setBlockAndNotifyAdequately(i, j + height, k, leaves);
        generateLeafLayer(i, j + height - 1, k, 1);
        int leafHeight = j + height - 3;
        int minLeafHeight = j + (int) (height * 0.5f);
        while (leafHeight > minLeafHeight) {
            int r = random.nextInt(3);
            if (r == 0) {
                generateLeafLayer(i, leafHeight, k, 1);
                leafHeight -= 2;
                continue;
            }
            if (r == 1) {
                leafHeight--;
                generateLeafLayer(i, leafHeight + 1, k, 1);
                generateLeafLayer(i, leafHeight, k, 2);
                generateLeafLayer(i, leafHeight - 1, k, 1);
                leafHeight -= 3;
                continue;
            }
            leafHeight--;
            generateLeafLayer(i, leafHeight + 1, k, 2);
            generateLeafLayer(i, leafHeight, k, 3);
            generateLeafLayer(i, leafHeight - 1, k, 2);
            leafHeight -= 3;
        }
        generateLeafLayer(i, leafHeight, k, 1);
        int lastDir = -1;
        for (int j1 = j; j1 < j + height; ++j1) {
            int dir;
            setBlockAndNotifyAdequately(i, j1, k, wood);
            if (j1 < j + 3 || j1 >= minLeafHeight || random.nextInt(3) != 0 || (dir = random.nextInt(4)) == lastDir) {
                continue;
            }
            lastDir = dir;
            int length = 1;
            for (int l = 1; l <= length; ++l) {
                int i1 = i + DIR_X[dir] * l;
                int k1 = k + DIR_Z[dir] * l;
                if (!isReplaceable(i1, j1, k1)) {
                    break;
                }
                setBlockAndNotifyAdequately(i1, j1, k1, woodAxis(dir == 0 || dir == 2 ? Direction.Axis.Z : Direction.Axis.X));
            }
        }
        return true;
    }

    private void generateLeafLayer(int i, int j, int k, int range) {
        for (int i1 = i - range; i1 <= i + range; ++i1) {
            for (int k1 = k - range; k1 <= k + range; ++k1) {
                int i2 = Math.abs(i1 - i);
                if (i2 + Math.abs(k1 - k) > range) {
                    continue;
                }
                BlockState block = getBlock(i1, j, k1);
                if (!block.canBeReplaced() && !isLeaves(block)) {
                    continue;
                }
                setBlockAndNotifyAdequately(i1, j, k1, leaves);
            }
        }
    }
}
