package com.qweasd.seasongreenhouse.greenhouse;

import com.qweasd.seasongreenhouse.config.Config;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Detects sealed, potentially irregular greenhouse interiors. */
public final class GreenhouseDetector {
    private static final int MAX_INTERIOR_BLOCKS = 4096;
    private static final int MAX_DETECTION_BLOCKS = 8192;
    private static final int MAX_FRAME_BLOCKS = 4096;

    private static final byte UNKNOWN_BLOCK = -1;
    private static final byte PASSABLE_BLOCK = 0;
    private static final byte GLASS_BOUNDARY = 1;
    private static final byte FRAME_BOUNDARY = 2;
    private static final byte FULL_BLOCK = 3;
    private static final byte GROUND_BOUNDARY = 4;
    private static final int[] CUBE_NEIGHBOR_OFFSETS = createCubeNeighborOffsets();

    private static volatile int cachedGlassPlaneRadius = -1;
    private static volatile int[] cachedGlassScanOffsets = new int[0];

    private GreenhouseDetector() {
    }

    public static boolean isControllerGreenhouse(Level level, BlockPos controllerPos) {
        return !detectControllerInterior(level, controllerPos).isEmpty();
    }

    /** Returns all passable blocks inside the greenhouse attached to a controller. */
    public static LongSet detectControllerInterior(Level level, BlockPos controllerPos) {
        DetectionContext context = new DetectionContext(controllerPos);
        BlockPos.MutableBlockPos shellPos = new BlockPos.MutableBlockPos();
        long[] shellPositions = new long[Direction.values().length];
        int shellCount = 0;
        boolean frameDetectionEnabled = Config.frameDetectionEnabled();

        // Only shell blocks touching the controller can associate it with a
        // greenhouse. Every candidate around those shell blocks is checked.
        for (Direction direction : Direction.values()) {
            shellPos.set(
                controllerPos.getX() + direction.getStepX(),
                controllerPos.getY() + direction.getStepY(),
                controllerPos.getZ() + direction.getStepZ()
            );
            if (!level.isLoaded(shellPos)) {
                continue;
            }
            BlockState shellState = level.getBlockState(shellPos);
            if (!isStructuralBoundary(shellState)
                && (frameDetectionEnabled || !isFullBlock(level, shellPos, shellState))) {
                continue;
            }

            shellPositions[shellCount++] = shellPos.asLong();
        }

        if (shellCount == 0) {
            return new LongOpenHashSet();
        }
        LongSet interior = searchNeighborhood(level, controllerPos, context);
        if (interior != null) {
            return interior;
        }
        for (int index = 0; index < shellCount; index++) {
            interior = searchNeighborhood(
                level,
                BlockPos.of(shellPositions[index]),
                context
            );
            if (interior != null) {
                return interior;
            }
        }
        return new LongOpenHashSet();
    }

    private static LongSet searchNeighborhood(
        Level level,
        BlockPos center,
        DetectionContext context
    ) {
        BlockPos.MutableBlockPos candidatePos = new BlockPos.MutableBlockPos();
        for (int index = 0; index < CUBE_NEIGHBOR_OFFSETS.length; index += 3) {
            int candidateX = center.getX() + CUBE_NEIGHBOR_OFFSETS[index];
            int candidateY = center.getY() + CUBE_NEIGHBOR_OFFSETS[index + 1];
            int candidateZ = center.getZ() + CUBE_NEIGHBOR_OFFSETS[index + 2];

            candidatePos.set(candidateX, candidateY, candidateZ);
            LongSet interior = detectGreenhouseCandidate(level, candidatePos, context);
            if (interior != null) {
                return interior;
            }
        }
        return null;
    }

    private static LongSet detectGreenhouseCandidate(
        Level level,
        BlockPos candidatePos,
        DetectionContext context
    ) {
        long packedCandidate = candidatePos.asLong();
        if (candidatePos.equals(context.controllerPos)
            || context.rejectedInteriorPositions.contains(packedCandidate)
            || !context.testedInteriorStarts.add(packedCandidate)
            || !level.isLoaded(candidatePos)) {
            return null;
        }

        BlockState candidateState = level.getBlockState(candidatePos);
        if (isStructuralBoundary(candidateState)
            || isGround(candidateState)
            || isFullBlock(level, candidatePos, candidateState)) {
            return null;
        }

        BoundarySummary summary = new BoundarySummary();
        boolean valid = isGreenhouse(level, candidatePos, context.controllerPos, summary);
        if (!valid) {
            context.rejectedInteriorPositions.addAll(summary.interiorPositions);
            return null;
        }
        return summary.interiorPositions;
    }

    public static boolean isGreenhouse(Level level, BlockPos interiorPos) {
        BoundarySummary summary = new BoundarySummary();
        return isGreenhouse(level, interiorPos, null, summary);
    }

    private static boolean isGreenhouse(
        Level level,
        BlockPos interiorPos,
        BlockPos controllerPos,
        BoundarySummary summary
    ) {
        if (!isInteriorSealed(level, interiorPos, controllerPos, summary)) {
            return false;
        }
        return !Config.frameDetectionEnabled()
            || everyGlassHasFrameInPlanes(level, summary.glassPositions, controllerPos);
    }

    private static boolean isInteriorSealed(
        Level level,
        BlockPos origin,
        BlockPos controllerPos,
        BoundarySummary summary
    ) {
        if (!level.isLoaded(origin)) {
            return false;
        }

        Long2ByteOpenHashMap blockTypes = new Long2ByteOpenHashMap();
        blockTypes.defaultReturnValue(UNKNOWN_BLOCK);
        if (classifyBlock(level, origin, controllerPos, blockTypes) != PASSABLE_BLOCK) {
            return false;
        }

        LongArrayFIFOQueue open = new LongArrayFIFOQueue();
        LongSet visitedPositions = new LongOpenHashSet();
        long packedOrigin = origin.asLong();
        open.enqueue(packedOrigin);
        visitedPositions.add(packedOrigin);
        summary.interiorPositions.add(packedOrigin);
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        boolean frameDetectionEnabled = Config.frameDetectionEnabled();

        while (!open.isEmpty()) {
            BlockPos current = BlockPos.of(open.dequeueLong());
            for (Direction direction : Direction.values()) {
                next.set(
                    current.getX() + direction.getStepX(),
                    current.getY() + direction.getStepY(),
                    current.getZ() + direction.getStepZ()
                );
                if (!level.isLoaded(next)) {
                    return false;
                }

                byte blockType = classifyBlock(level, next, controllerPos, blockTypes);
                if (blockType == GLASS_BOUNDARY) {
                    summary.glassPositions.add(next.asLong());
                    continue;
                }
                if (blockType == FRAME_BOUNDARY) {
                    continue;
                }
                if (blockType == GROUND_BOUNDARY) {
                    if (direction == Direction.DOWN) {
                        continue;
                    }
                    if (!frameDetectionEnabled) {
                        return false;
                    }
                    long packedGroundObstacle = next.asLong();
                    if (visitedPositions.add(packedGroundObstacle)) {
                        if (visitedPositions.size() > MAX_DETECTION_BLOCKS) {
                            return false;
                        }
                        open.enqueue(packedGroundObstacle);
                    }
                    continue;
                }
                if (blockType == FULL_BLOCK) {
                    // With frame detection disabled, any complete block may
                    // close the space. With frame detection enabled, traverse
                    // complete blocks without counting them as usable interior
                    // so furniture and machines may touch the glass or frames.
                    // A complete block replacing the shell still exposes this
                    // traversal to the outside and makes detection fail.
                    if (!frameDetectionEnabled) {
                        continue;
                    }
                    long packedSolid = next.asLong();
                    if (visitedPositions.add(packedSolid)) {
                        if (visitedPositions.size() > MAX_DETECTION_BLOCKS) {
                            return false;
                        }
                        open.enqueue(packedSolid);
                    }
                    continue;
                }

                // A one-block-deep irrigation channel is part of the floor,
                // not an opening into the terrain below it. Fluids reached
                // horizontally or above still remain passable, so wall and
                // roof leaks cannot seal a greenhouse.
                if (direction == Direction.DOWN
                    && !level.getFluidState(next).isEmpty()) {
                    continue;
                }

                long packedNext = next.asLong();
                if (visitedPositions.add(packedNext)) {
                    summary.interiorPositions.add(packedNext);
                    if (summary.interiorPositions.size() > MAX_INTERIOR_BLOCKS) {
                        return false;
                    }
                    open.enqueue(packedNext);
                }
            }
        }

        return true;
    }

    private static byte classifyBlock(
        Level level,
        BlockPos pos,
        BlockPos controllerPos,
        Long2ByteOpenHashMap blockTypes
    ) {
        long packedPos = pos.asLong();
        byte cachedType = blockTypes.get(packedPos);
        if (cachedType != UNKNOWN_BLOCK) {
            return cachedType;
        }

        byte blockType;
        if (controllerPos != null && pos.equals(controllerPos)) {
            // A controller replacing a shell block seals its own opening, but
            // it is not allowed to satisfy the tagged-frame requirement.
            blockType = FRAME_BOUNDARY;
        } else {
            BlockState state = level.getBlockState(pos);
            if (isGlass(state)) {
                blockType = GLASS_BOUNDARY;
            } else if (isFrame(state)) {
                blockType = FRAME_BOUNDARY;
            } else if (isGround(state)) {
                blockType = GROUND_BOUNDARY;
            } else if (isFullBlock(level, pos, state)) {
                blockType = FULL_BLOCK;
            } else {
                blockType = PASSABLE_BLOCK;
            }
        }

        blockTypes.put(packedPos, blockType);
        return blockType;
    }

    /** Every glass boundary block must find a valid frame within the configured planes. */
    private static boolean everyGlassHasFrameInPlanes(
        Level level,
        LongSet glassPositions,
        BlockPos controllerPos
    ) {
        if (glassPositions.isEmpty()) {
            return false;
        }

        int[] scanOffsets = glassScanOffsets();
        LongSet validFramePositions = new LongOpenHashSet();
        LongSet invalidFramePositions = new LongOpenHashSet();
        long packedController = controllerPos == null ? 0L : controllerPos.asLong();
        BlockPos.MutableBlockPos scanCursor = new BlockPos.MutableBlockPos();

        for (long packedGlass : glassPositions) {
            if (!glassHasFrameInPlanes(
                level,
                BlockPos.of(packedGlass),
                scanOffsets,
                controllerPos,
                packedController,
                validFramePositions,
                invalidFramePositions,
                scanCursor
            )) {
                return false;
            }
        }

        return true;
    }

    private static boolean glassHasFrameInPlanes(
        Level level,
        BlockPos glassPos,
        int[] scanOffsets,
        BlockPos controllerPos,
        long packedController,
        LongSet validFramePositions,
        LongSet invalidFramePositions,
        BlockPos.MutableBlockPos cursor
    ) {
        for (Direction direction : Direction.values()) {
            cursor.set(
                glassPos.getX() + direction.getStepX(),
                glassPos.getY() + direction.getStepY(),
                glassPos.getZ() + direction.getStepZ()
            );
            if (isGroundedFrame(
                level,
                cursor,
                controllerPos,
                validFramePositions,
                invalidFramePositions
            )) {
                return true;
            }
        }

        for (int index = 0; index < scanOffsets.length; index += 3) {
            cursor.set(
                glassPos.getX() + scanOffsets[index],
                glassPos.getY() + scanOffsets[index + 1],
                glassPos.getZ() + scanOffsets[index + 2]
            );
            long packedCursor = cursor.asLong();
            if (controllerPos != null && packedCursor == packedController) {
                continue;
            }
            if (validFramePositions.contains(packedCursor)) {
                return true;
            }
            if (invalidFramePositions.contains(packedCursor)) {
                continue;
            }
            if (isGroundedFrame(
                level,
                cursor,
                controllerPos,
                validFramePositions,
                invalidFramePositions
            )) {
                return true;
            }
        }

        return false;
    }

    /**
     * A valid frame component uses 3x3x3 (26-neighbor) connectivity, contains
     * at least two tagged frame blocks, and has one end standing on a complete
     * non-frame, non-glass ground block.
     */
    private static boolean isGroundedFrame(
        Level level,
        BlockPos start,
        BlockPos controllerPos,
        LongSet validFramePositions,
        LongSet invalidFramePositions
    ) {
        long packedStart = start.asLong();
        if (validFramePositions.contains(packedStart)) {
            return true;
        }
        if (invalidFramePositions.contains(packedStart)
            || (controllerPos != null && start.equals(controllerPos))
            || !level.isLoaded(start)
            || !isFrame(level.getBlockState(start))) {
            invalidFramePositions.add(packedStart);
            return false;
        }

        LongSet component = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        component.add(packedStart);
        queue.enqueue(packedStart);
        boolean requireGround = Config.groundedFramesRequired();
        boolean touchesGround = false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos support = new BlockPos.MutableBlockPos();

        while (!queue.isEmpty()) {
            BlockPos framePos = BlockPos.of(queue.dequeueLong());
            if (requireGround && !touchesGround) {
                support.set(framePos.getX(), framePos.getY() - 1, framePos.getZ());
                if ((controllerPos == null || !support.equals(controllerPos))
                    && level.isLoaded(support)) {
                    BlockState supportState = level.getBlockState(support);
                    touchesGround = isGround(supportState);
                }
            }

            for (int index = 0; index < CUBE_NEIGHBOR_OFFSETS.length; index += 3) {
                cursor.set(
                    framePos.getX() + CUBE_NEIGHBOR_OFFSETS[index],
                    framePos.getY() + CUBE_NEIGHBOR_OFFSETS[index + 1],
                    framePos.getZ() + CUBE_NEIGHBOR_OFFSETS[index + 2]
                );
                long packedNeighbor = cursor.asLong();
                if (component.contains(packedNeighbor)
                    || (controllerPos != null && cursor.equals(controllerPos))
                    || !level.isLoaded(cursor)
                    || !isFrame(level.getBlockState(cursor))) {
                    continue;
                }

                component.add(packedNeighbor);
                if (component.size() > MAX_FRAME_BLOCKS) {
                    invalidFramePositions.addAll(component);
                    return false;
                }
                queue.enqueue(packedNeighbor);
            }
        }

        boolean valid = component.size() > 1 && (!requireGround || touchesGround);
        (valid ? validFramePositions : invalidFramePositions).addAll(component);
        return valid;
    }

    private static int[] glassScanOffsets() {
        int configuredRadius = Config.glassPlaneRadius();
        int[] offsets = cachedGlassScanOffsets;
        if (cachedGlassPlaneRadius == configuredRadius && offsets.length != 0) {
            return offsets;
        }

        synchronized (GreenhouseDetector.class) {
            if (cachedGlassPlaneRadius != configuredRadius
                || cachedGlassScanOffsets.length == 0) {
                cachedGlassScanOffsets = createGlassScanOffsets(configuredRadius);
                cachedGlassPlaneRadius = configuredRadius;
            }
            return cachedGlassScanOffsets;
        }
    }

    private static int[] createGlassScanOffsets(int radius) {
        int planeSize = radius * 2 + 1;
        int uniqueOffsetCount = 2 * planeSize * planeSize - planeSize - 1;
        int[] offsets = new int[uniqueOffsetCount * 3];
        int index = 0;

        // XOY plane.
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                if (dx == 0 && dy == 0) {
                    continue;
                }
                offsets[index++] = dx;
                offsets[index++] = dy;
                offsets[index++] = 0;
            }
        }

        // YOZ plane, excluding the Y axis already emitted above.
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dz == 0) {
                    continue;
                }
                offsets[index++] = 0;
                offsets[index++] = dy;
                offsets[index++] = dz;
            }
        }

        return offsets;
    }

    private static int[] createCubeNeighborOffsets() {
        int[] offsets = new int[26 * 3];
        int index = 0;
        for (int distance = 1; distance <= 3; distance++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != distance) {
                            continue;
                        }
                        offsets[index++] = dx;
                        offsets[index++] = dy;
                        offsets[index++] = dz;
                    }
                }
            }
        }
        return offsets;
    }

    private static boolean isStructuralBoundary(BlockState state) {
        return isGlass(state) || isFrame(state);
    }

    private static boolean isFullBlock(Level level, BlockPos pos, BlockState state) {
        return Block.isShapeFullBlock(state.getCollisionShape(level, pos));
    }

    private static boolean isGlass(BlockState state) {
        return Config.isGlass(state);
    }

    private static boolean isFrame(BlockState state) {
        return Config.isFrame(state);
    }

    private static boolean isGround(BlockState state) {
        return Config.isGround(state);
    }

    private static final class DetectionContext {
        private final BlockPos controllerPos;
        private final LongSet testedInteriorStarts = new LongOpenHashSet();
        private final LongSet rejectedInteriorPositions = new LongOpenHashSet();

        private DetectionContext(BlockPos controllerPos) {
            this.controllerPos = controllerPos;
        }
    }

    private static final class BoundarySummary {
        private final LongSet glassPositions = new LongOpenHashSet();
        private final LongSet interiorPositions = new LongOpenHashSet();
    }
}
