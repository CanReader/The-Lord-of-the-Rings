package lotr;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenMallornExtreme (the old forceGeneration path was only used by structures and is left out). */
final class LOTRTreesMallornExtreme extends LOTRTreesGen {
    private static final int HEIGHT_MIN = 35;
    private static final int HEIGHT_MAX = 70;
    private static final int BOUGH_ANGLE_INTERVAL_MIN = 10;
    private static final int BOUGH_ANGLE_INTERVAL_MAX = 30;
    private static final int BOUGH_LENGTH_MIN = 15;
    private static final int BOUGH_LENGTH_MAX = 25;
    private static final float BOUGH_THICKNESS_FACTOR = 0.03f;
    private static final float BOUGH_BASE_HEIGHT_MIN = 0.9f;
    private static final float BOUGH_BASE_HEIGHT_MAX = 1.0f;
    private static final int BOUGH_HEIGHT_MIN = 7;
    private static final int BOUGH_HEIGHT_MAX = 10;
    private static final int BRANCH_LENGTH_MIN = 8;
    private static final int BRANCH_LENGTH_MAX = 10;
    private static final int BRANCH_HEIGHT_MIN = 6;
    private static final int BRANCH_HEIGHT_MAX = 8;
    private static final float HOUSE_CHANCE = 0.7f;

    LOTRTreesMallornExtreme() {
        wood = block("lotr:mallorn_log");
        leaves = block("lotr:mallorn_leaves");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        boolean saplingGrowth = option("sapling_growth");
        BlockState elvenGrass = block("lotr:elvengrass");
        int height = range(random, HEIGHT_MIN, HEIGHT_MAX);
        int trunkWidth = 2;
        boolean flag = true;
        if (j >= worldBottom + 1 && j + height + 5 <= worldTop) {
            for (int j1 = j; j1 <= j + 1 + height; ++j1) {
                int range = trunkWidth;
                if (j1 == j) {
                    range = 0;
                }
                if (j1 >= j + 1 + height - 2) {
                    range = trunkWidth + 1;
                }
                for (int i2 = i - range; i2 <= i + range && flag; ++i2) {
                    for (int k2 = k - range; k2 <= k + range && flag; ++k2) {
                        if (j1 >= worldBottom && j1 < worldTop) {
                            if (isReplaceable(i2, j1, k2) || getBlock(i2, j1, k2).is(elvenGrass.getBlock())) {
                                continue;
                            }
                            flag = false;
                            continue;
                        }
                        flag = false;
                    }
                }
            }
            if (!flag) {
                return false;
            }
            for (int i1 = i - trunkWidth; i1 <= i + trunkWidth; ++i1) {
                for (int k1 = k - trunkWidth; k1 <= k + trunkWidth; ++k1) {
                    boolean correctBlock = saplingGrowth ? getBlock(i1, j - 1, k1).is(elvenGrass.getBlock()) : canSustainPlant(i1, j - 1, k1);
                    if (!correctBlock) {
                        return false;
                    }
                }
            }
            for (int i1 = i - trunkWidth; i1 <= i + trunkWidth; ++i1) {
                for (int k1 = k - trunkWidth; k1 <= k + trunkWidth; ++k1) {
                    onPlantGrow(i1, j - 1, k1);
                    for (int j1 = 0; j1 < height; ++j1) {
                        BlockState block = getBlock(i1, j + j1, k1);
                        if (!block.canBeReplaced() && !isLeaves(block)) {
                            continue;
                        }
                        setBlockAndNotifyAdequately(i1, j + j1, k1, wood);
                    }
                }
            }
            int angle = 0;
            while (angle < 360) {
                float angleR = (float) Math.toRadians(angle += range(random, BOUGH_ANGLE_INTERVAL_MIN, BOUGH_ANGLE_INTERVAL_MAX));
                float sin = Mth.sin(angleR);
                float cos = Mth.cos(angleR);
                int boughLength = range(random, BOUGH_LENGTH_MIN, BOUGH_LENGTH_MAX);
                int boughThickness = Math.round(boughLength * BOUGH_THICKNESS_FACTOR);
                int boughBaseHeight = j + Mth.floor(height * randomFloatClamp(random, BOUGH_BASE_HEIGHT_MIN, BOUGH_BASE_HEIGHT_MAX));
                int boughHeight = range(random, BOUGH_HEIGHT_MIN, BOUGH_HEIGHT_MAX);
                for (int l = 0; l < boughLength; ++l) {
                    int i12 = i + Math.round(sin * l);
                    int k12 = k + Math.round(cos * l);
                    int j1 = boughBaseHeight + Math.round((float) l / boughLength * boughHeight);
                    int range = boughThickness - Math.round((float) l / boughLength * boughThickness * 0.5f);
                    for (int i2 = i12 - range; i2 <= i12 + range; ++i2) {
                        for (int j2 = j1 - range; j2 <= j1 + range; ++j2) {
                            for (int k2 = k12 - range; k2 <= k12 + range; ++k2) {
                                BlockState block = getBlock(i2, j2, k2);
                                if (!block.canBeReplaced() && !isLeaves(block)) {
                                    continue;
                                }
                                setBlockAndNotifyAdequately(i2, j2, k2, bark());
                            }
                        }
                    }
                    if (l != boughLength - 1) {
                        continue;
                    }
                    int branches = range(random, 8, 16);
                    for (int b = 0; b < branches; ++b) {
                        float branchAngle = random.nextFloat() * 2.0f * 3.1415927f;
                        float branchSin = Mth.sin(branchAngle);
                        float branchCos = Mth.cos(branchAngle);
                        int branchLength = range(random, BRANCH_LENGTH_MIN, BRANCH_LENGTH_MAX);
                        int branchHeight = range(random, BRANCH_HEIGHT_MIN, BRANCH_HEIGHT_MAX);
                        for (int b1 = 0; b1 < branchLength; ++b1) {
                            int i2 = i12 + Math.round(branchSin * b1);
                            int k2 = k12 + Math.round(branchCos * b1);
                            int j2 = j1 + Math.round((float) b1 / branchLength * branchHeight);
                            BlockState block = getBlock(i2, j2, k2);
                            if (block.canBeReplaced() || isLeaves(block)) {
                                setBlockAndNotifyAdequately(i2, j2, k2, bark());
                            }
                            if (b1 != branchLength - 1) {
                                continue;
                            }
                            spawnLeafCluster(random, i2, j2, k2, 3);
                        }
                    }
                }
            }
            for (int j1 = j + (int) (height * BOUGH_BASE_HEIGHT_MIN); j1 > j + (int) (height * 0.67f); j1 -= 1 + random.nextInt(3)) {
                int branches = 1 + random.nextInt(5);
                for (int b = 0; b < branches; ++b) {
                    float branchAngle = random.nextFloat() * 3.1415927f * 2.0f;
                    int i13 = i + (int) (1.5f + Mth.cos(branchAngle) * 4.0f);
                    int k13 = k + (int) (1.5f + Mth.sin(branchAngle) * 4.0f);
                    int j2 = j1;
                    int length = range(random, 10, 20);
                    for (int l = 0; l < length; ++l) {
                        // the old loop condition assigned the position before testing it
                        i13 = i + (int) (1.5f + Mth.cos(branchAngle) * l);
                        j2 = j1 - 3 + l / 2;
                        k13 = k + (int) (1.5f + Mth.sin(branchAngle) * l);
                        if (!isReplaceable(i13, j2, k13)) {
                            break;
                        }
                        setBlockAndNotifyAdequately(i13, j2, k13, bark());
                    }
                    spawnLeafLayer(i13, j2 + 1, k13, 2);
                    spawnLeafLayer(i13, j2, k13, 3);
                    spawnLeafLayer(i13, j2 - 1, k13, 1);
                }
            }
            int roots = range(random, 6, 10);
            for (int l = 0; l < roots; ++l) {
                int i14 = i;
                int j1 = j + 1 + random.nextInt(5);
                int k14 = k;
                int xDirection = 0;
                int zDirection = 0;
                int rootLength = 1 + random.nextInt(4);
                if (random.nextBoolean()) {
                    if (random.nextBoolean()) {
                        i14 -= trunkWidth + 1;
                        xDirection = -1;
                    } else {
                        i14 += trunkWidth + 1;
                        xDirection = 1;
                    }
                    k14 -= trunkWidth + 1;
                    k14 += random.nextInt(trunkWidth * 2 + 2);
                } else {
                    if (random.nextBoolean()) {
                        k14 -= trunkWidth + 1;
                        zDirection = -1;
                    } else {
                        k14 += trunkWidth + 1;
                        zDirection = 1;
                    }
                    i14 -= trunkWidth + 1;
                    i14 += random.nextInt(trunkWidth * 2 + 2);
                }
                for (int l1 = 0; l1 < rootLength; ++l1) {
                    int rootBlocks = 0;
                    int j2 = j1;
                    while (!isOpaque(i14, j2, k14)) {
                        setBlockAndNotifyAdequately(i14, j2, k14, bark());
                        onPlantGrow(i14, j2 - 1, k14);
                        rootBlocks++;
                        if (rootBlocks > 5) {
                            break;
                        }
                        --j2;
                    }
                    --j1;
                    if (!random.nextBoolean()) {
                        continue;
                    }
                    if (xDirection == -1) {
                        --i14;
                        continue;
                    }
                    if (xDirection == 1) {
                        ++i14;
                        continue;
                    }
                    if (zDirection == -1) {
                        --k14;
                        continue;
                    }
                    ++k14;
                }
            }
            if (!saplingGrowth && !notify && random.nextFloat() < HOUSE_CHANCE) {
                // shortcut: the Galadhrim house / elf-lord house (LOTRWorldGenElfHouse, LOTRWorldGenElfLordHouse) in the
                // tree is not generated, structures are not ported yet; add it here when they are
            }
            return true;
        }
        return false;
    }

    /** MathHelper.randomFloatClamp. */
    private static float randomFloatClamp(RandomSource random, float min, float max) {
        return min >= max ? min : random.nextFloat() * (max - min) + min;
    }

    private void spawnLeafCluster(RandomSource random, int i, int j, int k, int leafRange) {
        int leafRangeSq = leafRange * leafRange;
        int leafRangeSqLess = (int) ((leafRange - 0.5) * (leafRange - 0.5));
        for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
            for (int j1 = j - leafRange; j1 <= j + leafRange; ++j1) {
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

    private void spawnLeafLayer(int i, int j, int k, int leafRange) {
        int leafRangeSq = leafRange * leafRange;
        for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
            for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                int i2 = i1 - i;
                int k2 = k1 - k;
                int dist = i2 * i2 + k2 * k2;
                if (dist > leafRangeSq) {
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
