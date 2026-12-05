package lotr;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenKanuka. */
final class LOTRTreesKanuka extends LOTRTreesGen {
    LOTRTreesKanuka() {
        wood = block("lotr:kanuka_log");
        leaves = block("lotr:kanuka_leaves");
        minHeight = 5;
        maxHeight = 12;
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        int height = range(random, minHeight, maxHeight);
        float trunkAngleY = (float) Math.toRadians(90.0f - Mth.nextFloat(random, 0.0f, 35.0f));
        float trunkAngle = random.nextFloat() * 3.1415927f * 2.0f;
        float trunkYCos = Mth.cos(trunkAngleY);
        float trunkYSin = Mth.sin(trunkAngleY);
        float trunkCos = Mth.cos(trunkAngle) * trunkYCos;
        float trunkSin = Mth.sin(trunkAngle) * trunkYCos;
        boolean flag = true;
        if (j >= worldBottom + 1 && j + height + 3 <= worldTop) {
            for (int j1 = j; j1 <= j + height + 3; ++j1) {
                int range = trunkWidth + 1;
                if (j1 == j) {
                    range = trunkWidth;
                }
                if (j1 >= j + height + 2) {
                    range = trunkWidth + 2;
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
            for (int i1 = i - trunkWidth; i1 <= i + trunkWidth && flag; ++i1) {
                for (int k1 = k - trunkWidth; k1 <= k + trunkWidth && flag; ++k1) {
                    if (canSustainPlant(i1, j - 1, k1)) {
                        continue;
                    }
                    flag = false;
                }
            }
            if (!flag) {
                return false;
            }
            for (int pass = 0; pass <= 1; ++pass) {
                if (pass == 1) {
                    for (int i1 = i - trunkWidth; i1 <= i + trunkWidth; ++i1) {
                        for (int k1 = k - trunkWidth; k1 <= k + trunkWidth; ++k1) {
                            onPlantGrow(i1, j - 1, k1);
                        }
                    }
                }
                int trunkX = i;
                int trunkZ = k;
                int trunkY = j;
                List<int[]> trunkCoords = new ArrayList<>();
                for (int l = 0; l < height; ++l) {
                    if (l > 0) {
                        if (Math.floor(trunkCos * l) != Math.floor(trunkCos * (l + 1))) {
                            trunkX = (int) (trunkX + Math.signum(trunkCos));
                        }
                        if (Math.floor(trunkSin * l) != Math.floor(trunkSin * (l + 1))) {
                            trunkZ = (int) (trunkZ + Math.signum(trunkSin));
                        }
                        if (Math.floor(trunkYSin * l) != Math.floor(trunkYSin * (l + 1))) {
                            trunkY = (int) (trunkY + Math.signum(trunkYSin));
                        }
                    }
                    int j1 = trunkY;
                    for (int i1 = trunkX - trunkWidth; i1 <= trunkX + trunkWidth; ++i1) {
                        for (int k1 = trunkZ - trunkWidth; k1 <= trunkZ + trunkWidth; ++k1) {
                            if (pass == 0 && !isReplaceable(i1, j1, k1)) {
                                return false;
                            }
                            if (pass != 1) {
                                continue;
                            }
                            setBlockAndNotifyAdequately(i1, j1, k1, bark());
                            trunkCoords.add(new int[] {i1, j1, k1});
                        }
                    }
                }
                if (pass != 1) {
                    continue;
                }
                int branchHeight = (int) (height * 0.67);
                int deg = 0;
                while (deg < 360) {
                    int degIncr = range(random, 70, 150);
                    degIncr -= trunkWidth * 10;
                    degIncr = Math.max(degIncr, 20);
                    float angle = (float) Math.toRadians(deg += degIncr);
                    float cos = Mth.cos(angle);
                    float sin = Mth.sin(angle);
                    float angleY = (float) Math.toRadians(70.0f - random.nextFloat() * 20.0f);
                    float cosY = Mth.cos(angleY);
                    float sinY = Mth.sin(angleY);
                    cos *= cosY;
                    sin *= cosY;
                    int length = branchHeight + range(random, -3, 3);
                    length = Math.max(length, 3);
                    int trunkIndex = range(random, (int) ((trunkCoords.size() - 1) * 0.5), trunkCoords.size() - 1);
                    int[] oneTrunkCoord = trunkCoords.get(trunkIndex);
                    int i1 = oneTrunkCoord[0];
                    int j1 = oneTrunkCoord[1];
                    int k1 = oneTrunkCoord[2];
                    for (int l = 0; l < (length += trunkWidth); ++l) {
                        if (Math.floor(cos * l) != Math.floor(cos * (l + 1))) {
                            i1 = (int) (i1 + Math.signum(cos));
                        }
                        if (Math.floor(sin * l) != Math.floor(sin * (l + 1))) {
                            k1 = (int) (k1 + Math.signum(sin));
                        }
                        if (Math.floor(sinY * l) != Math.floor(sinY * (l + 1))) {
                            j1 = (int) (j1 + Math.signum(sinY));
                        }
                        BlockState block = getBlock(i1, j1, k1);
                        if (!block.canBeReplaced() && !isWood(block) && !isLeaves(block)) {
                            break;
                        }
                        setBlockAndNotifyAdequately(i1, j1, k1, bark());
                    }
                    growLeafCanopy(random, i1, j1, k1);
                }
            }
            return true;
        }
        return false;
    }

    private void growLeafCanopy(RandomSource random, int i, int j, int k) {
        int leafHeight = 2;
        int maxRange = 1 + random.nextInt(3);
        for (int j1 = 0; j1 < leafHeight; ++j1) {
            int j2 = j + j1;
            int leafRange = maxRange - j1;
            for (int i1 = i - leafRange; i1 <= i + leafRange; ++i1) {
                for (int k1 = k - leafRange; k1 <= k + leafRange; ++k1) {
                    int i2 = Math.abs(i1 - i);
                    int dist = i2 + Math.abs(k1 - k);
                    if (dist > leafRange) {
                        continue;
                    }
                    BlockState block = getBlock(i1, j2, k1);
                    if (!block.canBeReplaced() && !isLeaves(block)) {
                        continue;
                    }
                    setBlockAndNotifyAdequately(i1, j2, k1, leaves);
                }
            }
        }
        BlockState block = getBlock(i, j, k);
        if (block.canBeReplaced() || isLeaves(block)) {
            setBlockAndNotifyAdequately(i, j, k, bark());
        }
    }
}
