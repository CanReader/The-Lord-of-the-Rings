package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenCharredTrees: charred trunk and branches, also on Mordor rock/dirt/gravel, stone, sand and gravel. */
final class LOTRTreesCharred extends LOTRTreesGen {
    LOTRTreesCharred() {
        wood = block("lotr:charred_log");
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        BlockState below = getBlock(i, j - 1, k);
        boolean mordor = below.is(block("lotr:mordor_rock").getBlock()) || below.is(block("lotr:mordor_dirt").getBlock())
                || below.is(block("lotr:mordor_gravel").getBlock());
        if (!mordor && !LOTRTreesDead.isBareSoil(below) && !canSustainPlant(i, j - 1, k)) {
            return false;
        }
        onPlantGrow(i, j - 1, k);
        int height = 2 + random.nextInt(5);
        for (int j1 = j; j1 < j + height; ++j1) {
            setBlockAndNotifyAdequately(i, j1, k, wood);
        }
        if (height >= 4) {
            for (int branch = 0; branch < 4; ++branch) {
                int branchLength = 2 + random.nextInt(4);
                int branchHorizontalPos = 0;
                int branchVerticalPos = j + height - random.nextInt(2);
                for (int l = 0; l < branchLength; ++l) {
                    if (random.nextInt(4) == 0) {
                        ++branchHorizontalPos;
                    }
                    if (random.nextInt(3) != 0) {
                        ++branchVerticalPos;
                    }
                    switch (branch) {
                        case 0 -> setBlockAndNotifyAdequately(i - branchHorizontalPos, branchVerticalPos, k, bark());
                        case 1 -> setBlockAndNotifyAdequately(i, branchVerticalPos, k + branchHorizontalPos, bark());
                        case 2 -> setBlockAndNotifyAdequately(i + branchHorizontalPos, branchVerticalPos, k, bark());
                        default -> setBlockAndNotifyAdequately(i, branchVerticalPos, k - branchHorizontalPos, bark());
                    }
                }
            }
        }
        return true;
    }
}
