package lotr;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenWillow. */
final class LOTRTreesWillow extends LOTRTreesGen {
    LOTRTreesWillow() {
        wood = block("lotr:willow_log");
        leaves = block("lotr:willow_leaves");
        minHeight = 8;
        maxHeight = 13;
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
        if (option("needs_water") && !hasWaterNearby(random, i, j, k)) {
            return false;
        }
        onPlantGrow(i, j - 1, k);
        List<BlockPos> vineGrows = new ArrayList<>();
        int angle = 0;
        while (angle < 360) {
            float angleR = (float) Math.toRadians(angle += 30 + random.nextInt(30));
            float sin = Mth.sin(angleR);
            float cos = Mth.cos(angleR);
            int base = j + height - 3 - random.nextInt(3);
            int length = 2 + random.nextInt(4);
            int i1 = i;
            int j1 = base;
            int k1 = k;
            for (int l = 0; l < length; ++l) {
                j1 = updateJ1(j1, random);
                i1 = updateI1(i1, cos, random);
                k1 = updateK1(k1, sin, random);
                setBlockAndNotifyAdequately(i1, j1, k1, wood);
            }
            spawnLeafCluster(random, i1, j1, k1);
            vineGrows.add(new BlockPos(i1, j1, k1));
        }
        for (int j1 = 0; j1 < height; ++j1) {
            setBlockAndNotifyAdequately(i, j + j1, k, wood);
            if (j1 == height - 1) {
                spawnLeafCluster(random, i, j + j1, k);
                vineGrows.add(new BlockPos(i, j + j1, k));
            }
        }
        for (int i1 = i - 1; i1 <= i + 1; ++i1) {
            for (int k1 = k - 1; k1 <= k + 1; ++k1) {
                if (Math.abs(i1 - i) != Math.abs(k1 - k)) {
                    generateRoots(random, i1, k1, j);
                }
            }
        }
        for (BlockPos coords : vineGrows) {
            spawnVineCluster(random, coords.getX(), coords.getY(), coords.getZ());
        }
        return true;
    }

    private boolean hasWaterNearby(RandomSource random, int i, int j, int k) {
        int attempts = 4;
        for (int l = 0; l < attempts; ++l) {
            int xOffset = random.nextInt(13) - 6;
            int zOffset = random.nextInt(13) - 6;
            int yOffset = random.nextInt(7) - 4;
            // old code skipped unloaded chunks; getBlock reads air outside the generation write zone
            if (getBlock(i + xOffset, j + yOffset, k + zOffset).is(Blocks.WATER)) {
                return true;
            }
        }
        return false;
    }

    private int updateJ1(int j1, RandomSource random) {
        if (j1 > worldBottom && (j1 % 4 == 0 || random.nextInt(3) == 0)) {
            return j1 + 1;
        }
        return j1;
    }

    private int updateI1(int i1, float cos, RandomSource random) {
        if (random.nextFloat() < Math.abs(cos)) {
            return (int) (i1 + Math.signum(cos));
        }
        return i1;
    }

    private int updateK1(int k1, float sin, RandomSource random) {
        if (random.nextFloat() < Math.abs(sin)) {
            return (int) (k1 + Math.signum(sin));
        }
        return k1;
    }

    private void generateRoots(RandomSource random, int i1, int k1, int j) {
        int rootY = j + 1 + random.nextInt(2);
        while (rootY >= worldBottom && getBlock(i1, rootY, k1).canBeReplaced()) {
            setBlockAndNotifyAdequately(i1, rootY, k1, bark());
            onPlantGrow(i1, rootY - 1, k1);
            rootY--;
            random.nextInt(3);
        }
    }

    private void growVines(RandomSource random, int i, int j, int k, int meta) {
        BlockState vine = vine("lotr:willow_vines", meta);
        setBlockAndNotifyAdequately(i, j, k, vine);
        int vines = 0;
        while (getBlock(i, --j, k).isAir() && j >= worldBottom && vines < 2 + random.nextInt(4)) {
            setBlockAndNotifyAdequately(i, j, k, vine);
            ++vines;
        }
    }

    private void spawnLeafCluster(RandomSource random, int i, int j, int k) {
        int leafRange = 3;
        int leafRangeSq = leafRange * leafRange;
        int leafRangeSqLess = (int) ((leafRange - 0.5) * (leafRange - 0.5));
        for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
            for (int j1 = j - leafRange; j1 <= j + leafRange; ++j1) {
                for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                    int i2 = i1 - i;
                    int j2 = j1 - j;
                    int k2 = k1 - k;
                    int dist = i2 * i2 + j2 * j2 + k2 * k2;
                    int taxicab = Math.abs(i2) + Math.abs(j2) + Math.abs(k2);
                    if (dist >= leafRangeSqLess && (dist >= leafRangeSq || random.nextInt(3) != 0) || taxicab > 4) {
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

    private void spawnVineCluster(RandomSource random, int i, int j, int k) {
        int leafRange = 3;
        int leafRangeSq = leafRange * leafRange;
        for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
            for (int j1 = j - leafRange; j1 <= j + leafRange; ++j1) {
                for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                    int i2 = i1 - i;
                    int j2 = j1 - j;
                    int k2 = k1 - k;
                    int dist = i2 * i2 + j2 * j2 + k2 * k2;
                    if (dist >= leafRangeSq) {
                        continue;
                    }
                    if (getBlock(i1, j1, k1).getBlock() != leaves.getBlock()) {
                        continue;
                    }
                    int vineChance = 2;
                    if (random.nextInt(vineChance) == 0 && isAirBlock(i1 - 1, j1, k1)) {
                        growVines(random, i1 - 1, j1, k1, 8);
                    }
                    if (random.nextInt(vineChance) == 0 && isAirBlock(i1 + 1, j1, k1)) {
                        growVines(random, i1 + 1, j1, k1, 2);
                    }
                    if (random.nextInt(vineChance) == 0 && isAirBlock(i1, j1, k1 - 1)) {
                        growVines(random, i1, j1, k1 - 1, 1);
                    }
                    if (random.nextInt(vineChance) != 0 || !isAirBlock(i1, j1, k1 + 1)) {
                        continue;
                    }
                    growVines(random, i1, j1, k1 + 1, 4);
                }
            }
        }
    }
}
