package com.qweasd.seasongreenhouse;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Server-side index that makes crop-to-controller lookup constant time. */
public final class GreenhouseEnvironmentManager {
    private static final Map<Level, LevelIndex> LEVELS = new WeakHashMap<>();

    private GreenhouseEnvironmentManager() {
    }

    public static boolean updateIfUnclaimed(Level level, BlockPos controllerPos, LongSet interior) {
        if (level.isClientSide) {
            return false;
        }
        LevelIndex index = LEVELS.computeIfAbsent(level, ignored -> new LevelIndex());
        long controller = controllerPos.asLong();
        for (long interiorPos : interior) {
            if (index.interiorControllers.containsKey(interiorPos)
                && index.interiorControllers.get(interiorPos) != controller) {
                clearController(index, controller);
                return false;
            }
        }
        clearController(index, controller);
        if (interior.isEmpty()) {
            return true;
        }
        index.controllerInteriors.put(controller, interior);
        for (long interiorPos : interior) {
            index.interiorControllers.put(interiorPos, controller);
        }
        return true;
    }

    public static void update(Level level, BlockPos controllerPos, LongSet interior) {
        updateIfUnclaimed(level, controllerPos, interior);
    }

    public static boolean isClaimedByOther(Level level, BlockPos controllerPos, LongSet interior) {
        if (level.isClientSide) {
            return false;
        }
        LevelIndex index = LEVELS.get(level);
        if (index == null) {
            return false;
        }
        long controller = controllerPos.asLong();
        for (long interiorPos : interior) {
            if (index.interiorControllers.containsKey(interiorPos)
                && index.interiorControllers.get(interiorPos) != controller) {
                return true;
            }
        }
        return false;
    }

    private static void clearController(LevelIndex index, long controller) {
        LongSet previous = index.controllerInteriors.remove(controller);
        if (previous != null) {
            for (long interiorPos : previous) {
                if (index.interiorControllers.get(interiorPos) == controller) {
                    index.interiorControllers.remove(interiorPos);
                }
            }
        }
    }

    public static void remove(Level level, BlockPos controllerPos) {
        update(level, controllerPos, it.unimi.dsi.fastutil.longs.LongSets.emptySet());
    }

    public static GreenhouseEnvironment find(Level level, BlockPos interiorPos) {
        LevelIndex index = LEVELS.get(level);
        if (index == null || !index.interiorControllers.containsKey(interiorPos.asLong())) {
            return null;
        }
        long controllerPos = index.interiorControllers.get(interiorPos.asLong());
        BlockEntity blockEntity = level.getBlockEntity(BlockPos.of(controllerPos));
        if (blockEntity instanceof GreenhouseControllerBlockEntity controller && controller.isActive()) {
            return controller.environment();
        }
        index.interiorControllers.remove(interiorPos.asLong());
        return null;
    }

    private static final class LevelIndex {
        private final Long2LongOpenHashMap interiorControllers = new Long2LongOpenHashMap();
        private final Long2ObjectOpenHashMap<LongSet> controllerInteriors = new Long2ObjectOpenHashMap<>();
    }
}

