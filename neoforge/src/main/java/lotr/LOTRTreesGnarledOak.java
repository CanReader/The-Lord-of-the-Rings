package lotr;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenGnarledOak. */
final class LOTRTreesGnarledOak extends LOTRTreesGen {
    LOTRTreesGnarledOak() {
        wood = block("minecraft:oak_log");
        leaves = block("minecraft:oak_leaves");
        minHeight = 4;
        maxHeight = 9;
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
        if (!flag || !canSustainPlant(i, j - 1, k)) {
            return false;
        }
        onPlantGrow(i, j - 1, k);
        for (int j1 = j; j1 < j + height; ++j1) {
            setBlockAndNotifyAdequately(i, j1, k, wood);
        }
        generateLeaves(random, i, j + height, k);
        int branches = 2 + random.nextInt(3);
        for (int b = 0; b < branches; ++b) {
            float angle = random.nextFloat() * 3.1415927f * 2.0f;
            float cos = Mth.cos(angle);
            float sin = Mth.sin(angle);
            float angleY = random.nextFloat() * 0.6981317007977318f;
            float sinY = Mth.sin(angleY);
            int length = 2 + random.nextInt(3);
            int i1 = i;
            int k1 = k;
            int j1 = j + height - 1 - random.nextInt(3);
            if (j1 < j + 2) {
                j1 = j + 2;
            }
            for (int l = 0; l < length; ++l) {
                if (Math.floor(cos * l) != Math.floor(cos * (l - 1))) {
                    i1 = (int) (i1 + Math.signum(cos));
                }
                if (Math.floor(sin * l) != Math.floor(sin * (l - 1))) {
                    k1 = (int) (k1 + Math.signum(sin));
                }
                if (Math.floor(sinY * l) != Math.floor(sinY * (l - 1))) {
                    j1 = (int) (j1 + Math.signum(sinY));
                }
                if (!isReplaceable(i1, j1, k1)) {
                    break;
                }
                setBlockAndNotifyAdequately(i1, j1, k1, bark());
            }
            generateLeaves(random, i1, j1, k1);
        }
        int lastDir = -1;
        for (int j1 = j + 2; j1 < j + height; ++j1) {
            int dir;
            if (random.nextInt(3) != 0 || (dir = random.nextInt(4)) == lastDir) {
                continue;
            }
            lastDir = dir;
            int length = 1;
            for (int l = 1; l <= length; ++l) {
                int i1 = i + DIR_X[dir] * l;
                int k1 = k + DIR_Z[dir] * l;
                BlockState block = getBlock(i1, j1, k1);
                if (!block.canBeReplaced() && !isLeaves(block)) {
                    break;
                }
                setBlockAndNotifyAdequately(i1, j1, k1, woodAxis(dir == 0 || dir == 2 ? Direction.Axis.Z : Direction.Axis.X));
            }
        }
        for (int i1 = i - 1; i1 <= i + 1; ++i1) {
            for (int k1 = k - 1; k1 <= k + 1; ++k1) {
                if (i1 == i && k1 == k || random.nextInt(4) > 0) {
                    continue;
                }
                int rootY = j + random.nextInt(2);
                while (rootY >= worldBottom && getBlock(i1, rootY, k1).canBeReplaced()) {
                    setBlockAndNotifyAdequately(i1, rootY, k1, bark());
                    onPlantGrow(i1, rootY - 1, k1);
                    --rootY;
                    random.nextInt(3);
                }
            }
        }
        return true;
    }

    private void generateLeaves(RandomSource random, int i, int j, int k) {
        int leafRange = 3;
        int leafRangeSq = leafRange * leafRange;
        int leafRangeSqLess = (int) ((leafRange - 0.5) * (leafRange - 0.5));
        for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
            for (int j1 = j - leafRange + 1; j1 <= j + leafRange; ++j1) {
                for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                    int i2 = i1 - i;
                    int j2 = j1 - j;
                    int k2 = k1 - k;
                    int dist = i2 * i2 + j2 * j2 + k2 * k2;
                    if (dist >= leafRangeSqLess && (dist >= leafRangeSq || random.nextInt(3) != 0)) {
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
    }
}
