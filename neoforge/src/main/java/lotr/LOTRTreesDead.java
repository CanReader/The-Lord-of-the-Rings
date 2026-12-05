package lotr;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** LOTRWorldGenDeadTrees: a bare trunk with four bark branches; also grows on stone, sand and gravel. */
final class LOTRTreesDead extends LOTRTreesGen {
    LOTRTreesDead() {
        wood = block("minecraft:oak_log");
    }

    /** Stone, sand (any colour, like 1.7.10 sand metas) or gravel. */
    static boolean isBareSoil(BlockState s) {
        return s.is(Blocks.STONE) || s.is(Blocks.SAND) || s.is(Blocks.RED_SAND) || s.is(Blocks.GRAVEL);
    }

    @Override
    boolean generate(RandomSource random, int i, int j, int k) {
        if (!canSustainPlant(i, j - 1, k) && !isBareSoil(getBlock(i, j - 1, k))) {
            return false;
        }
        onPlantGrow(i, j - 1, k);
        int height = 3 + random.nextInt(4);
        for (int j1 = j; j1 < j + height; ++j1) {
            setBlockAndNotifyAdequately(i, j1, k, wood);
        }
        for (int branch = 0; branch < 4; ++branch) {
            int branchLength = 3 + random.nextInt(5);
            int branchHorizontalPos = 0;
            int branchVerticalPos = j + height - 1 - random.nextInt(2);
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
        return true;
    }
}
