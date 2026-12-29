package io.github.bernasdzn.voltaic.gametest;

import com.simibubi.create.foundation.mixin.accessor.GameTestHelperAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.world.level.block.Blocks;

/**
 * Removes a test's circuit boards when it ends, however it ends. The radio field is level-wide and
 * the blocks outlive the test (structures are only cleared on the next run), so a board left
 * running would keep transmitting into every later test.
 */
final class TestCleanup {
    private TestCleanup() {}

    /** Sets {@code absolutePos} to air when the test of {@code h} passes, fails or times out. */
    static void removeOnFinish(GameTestHelper h, BlockPos absolutePos) {
        GameTestInfo info = ((GameTestHelperAccessor) h).getTestInfo();
        info.addListener(new Cleaner(h, absolutePos.immutable()));
    }

    /** Runs {@code what} when the test passes, fails or times out. */
    static void runOnFinish(GameTestHelper h, Runnable what) {
        ((GameTestHelperAccessor) h).getTestInfo().addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {}

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                what.run();
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                what.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo old, GameTestInfo copy, GameTestRunner runner) {}
        });
    }

    private static final class Cleaner implements GameTestListener {
        private final GameTestHelper h;
        private final List<BlockPos> positions = new ArrayList<>();
        private boolean done;

        Cleaner(GameTestHelper h, BlockPos first) {
            this.h = h;
            positions.add(first);
        }

        @Override
        public void testStructureLoaded(GameTestInfo info) {}

        @Override
        public void testPassed(GameTestInfo info, GameTestRunner runner) {
            clear();
        }

        @Override
        public void testFailed(GameTestInfo info, GameTestRunner runner) {
            clear();
        }

        @Override
        public void testAddedForRerun(GameTestInfo old, GameTestInfo copy, GameTestRunner runner) {}

        private void clear() {
            if (done) {
                return;
            }
            done = true;
            for (BlockPos p : positions) {
                h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
        }
    }
}
