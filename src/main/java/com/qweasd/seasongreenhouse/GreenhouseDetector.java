package com.qweasd.seasongreenhouse;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Detects sealed, potentially irregular greenhouse interiors. */
public final class GreenhouseDetector {
    private static final int MAX_INTERIOR_BLOCKS = 4096;
    private static final int MAX_FRAME_BLOCKS = 4096;
    private static final byte UNKNOWN_BLOCK = -1;
    private static final byte PASSABLE_BLOCK = 0;
    private static final byte GLASS_BOUNDARY = 1;
    private static final byte FRAME_BOUNDARY = 2;
    private static final byte FULL_BLOCK = 3;
    private static final TagKey<Block> GLASS_BLOCK = tag("c", "glass_block");
    private static final TagKey<Block> GREENHOUSE_FRAME = tag(SeasonGreenhouse.MODID, "greenhouse_frames");
    private static final TagKey<Block> COMMON_WOODEN_BLOCK = tag("c", "wooden_blocks");

    private static volatile int cachedPlaneSize;
    private static volatile int[] cachedGlassScanOffsets = new int[0];

    private GreenhouseDetector() {
    }

    public static boolean isControllerGreenhouse(Level level, BlockPos controllerPos) {
        LongSet testedInteriorStarts = new LongOpenHashSet();

        // The model's north/front face points toward the player. Therefore the
        // most likely interior lies one block behind a replacing controller or
        // two blocks behind a controller attached to the outside of a frame.
        BlockState controllerState = level.getBlockState(controllerPos);
        Direction front = controllerState.hasProperty(GreenhouseControllerBlock.FACING)
            ? controllerState.getValue(GreenhouseControllerBlock.FACING)
            : null;
        if (!hasDetectableBoundaryNeighbor(level, controllerPos, front)) {
            return false;
        }
        if (front != null) {
            Direction inward = front.getOpposite();
            for (int distance = 1; distance <= 2; distance++) {
                BlockPos center = controllerPos.relative(inward, distance);
                if (isGreenhouseCandidate(level, center, controllerPos, testedInteriorStarts)) {
                    return true;
                }
                for (Direction side : Direction.values()) {
                    if (side != inward && side != inward.getOpposite()
                        && isGreenhouseCandidate(
                            level,
                            center.relative(side),
                            controllerPos,
                            testedInteriorStarts
                        )) {
                        return true;
                    }
                }
            }
        }

        // A controller resting on a bottom frame can have its interior at a
        // diagonal offset (for example behind-and-above the touched frame).
        // Search the local non-front half of the 3x3x3 cube, preferring the
        // rear layer and then the controller's own plane.
        if (searchNearbyInteriorCandidates(
            level,
            controllerPos,
            front,
            testedInteriorStarts
        )) {
            return true;
        }

        for (Direction outwardDirection : Direction.values()) {
            if (outwardDirection == front) {
                continue;
            }
            BlockPos shellPos = controllerPos.relative(outwardDirection);
            BlockState shellState = level.getBlockState(shellPos);
            if (!isStructuralBoundary(shellState)) {
                continue;
            }

            // Normal flat wall/roof: interior is directly behind the shell.
            if (isGreenhouseCandidate(
                level,
                shellPos.relative(outwardDirection),
                controllerPos,
                testedInteriorStarts
            )) {
                return true;
            }

            // At corners, beams, and irregular roofs, the enclosed air may be
            // beside the touched shell block instead of directly behind it.
            for (Direction candidateDirection : Direction.values()) {
                if (candidateDirection == outwardDirection
                    || candidateDirection == outwardDirection.getOpposite()
                    || candidateDirection == front) {
                    continue;
                }

                if (isGreenhouseCandidate(
                    level,
                    shellPos.relative(candidateDirection),
                    controllerPos,
                    testedInteriorStarts
                )) {
                    return true;
                }
            }

            // The interior can be diagonal to the touched shell. This occurs
            // when a controller sits above a frame and the first open block is
            // beside-and-below that frame rather than beside the controller.
            if (searchAroundShellInteriorCandidates(
                level,
                shellPos,
                controllerPos,
                front,
                testedInteriorStarts
            )) {
                return true;
            }
        }

        // If the controller replaces one block in a rectangular frame, its
        // adjacent interior air is not necessarily adjacent to any of the
        // neighboring frame blocks checked above.
        for (Direction direction : Direction.values()) {
            if (direction == front) {
                continue;
            }
            if (isGreenhouseCandidate(
                level,
                controllerPos.relative(direction),
                controllerPos,
                testedInteriorStarts
            )) {
                return true;
            }
        }

        return false;
    }

    private static boolean searchAroundShellInteriorCandidates(
        Level level,
        BlockPos shellPos,
        BlockPos controllerPos,
        Direction front,
        LongSet testedInteriorStarts
    ) {
        for (int distance = 1; distance <= 3; distance++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != distance) {
                            continue;
                        }

                        BlockPos candidate = shellPos.offset(dx, dy, dz);
                        if (front != null) {
                            int relativeX = candidate.getX() - controllerPos.getX();
                            int relativeY = candidate.getY() - controllerPos.getY();
                            int relativeZ = candidate.getZ() - controllerPos.getZ();
                            int frontProjection = relativeX * front.getStepX()
                                + relativeY * front.getStepY()
                                + relativeZ * front.getStepZ();
                            if (frontProjection > 0) {
                                continue;
                            }
                        }

                        if (isGreenhouseCandidate(
                            level,
                            candidate,
                            controllerPos,
                            testedInteriorStarts
                        )) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean searchNearbyInteriorCandidates(
        Level level,
        BlockPos controllerPos,
        Direction front,
        LongSet testedInteriorStarts
    ) {
        for (int layer = -1; layer <= 0; layer++) {
            for (int distance = 1; distance <= 3; distance++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != distance) {
                                continue;
                            }

                            int frontProjection = front == null
                                ? 0
                                : dx * front.getStepX()
                                    + dy * front.getStepY()
                                    + dz * front.getStepZ();
                            if (frontProjection != layer) {
                                continue;
                            }

                            if (isGreenhouseCandidate(
                                level,
                                controllerPos.offset(dx, dy, dz),
                                controllerPos,
                                testedInteriorStarts
                            )) {
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean hasDetectableBoundaryNeighbor(
        Level level,
        BlockPos controllerPos,
        Direction front
    ) {
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (Direction direction : Direction.values()) {
            if (direction == front) {
                continue;
            }
            neighbor.set(
                controllerPos.getX() + direction.getStepX(),
                controllerPos.getY() + direction.getStepY(),
                controllerPos.getZ() + direction.getStepZ()
            );
            if (level.isLoaded(neighbor) && isStructuralBoundary(level.getBlockState(neighbor))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isGreenhouseCandidate(
        Level level,
        BlockPos candidatePos,
        BlockPos controllerPos,
        LongSet testedInteriorStarts
    ) {
        if (candidatePos.equals(controllerPos)
            || !level.isLoaded(candidatePos)
            || !testedInteriorStarts.add(candidatePos.asLong())) {
            return false;
        }

        BlockState candidateState = level.getBlockState(candidatePos);
        if (isStructuralBoundary(candidateState)
            || isFullBlock(level, candidatePos, candidateState)) {
            return false;
        }

        return isGreenhouse(level, candidatePos, controllerPos);
    }
    public static boolean isGreenhouse(Level level, BlockPos interiorPos) {
        return isGreenhouse(level, interiorPos, null);
    }

    private static boolean isGreenhouse(Level level, BlockPos interiorPos, BlockPos excludedPos) {
        BoundarySummary summary = new BoundarySummary();
        if (!isInteriorSealed(level, interiorPos, excludedPos, summary)) {
            return false;
        }

        return everyGlassComponentHasFrameInPlanes(level, summary.glassPositions, excludedPos);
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
        LongSet visited = new LongOpenHashSet();
        long packedOrigin = origin.asLong();
        open.enqueue(packedOrigin);
        visited.add(packedOrigin);
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();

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
                    summary.recordGlass(next.asLong());
                    continue;
                }
                if (blockType == FRAME_BOUNDARY) {
                    continue;
                }
                if (blockType == FULL_BLOCK) {
                    if (direction == Direction.DOWN) {
                        continue;
                    }
                    return false;
                }

                long packedNext = next.asLong();
                if (visited.add(packedNext)) {
                    if (visited.size() > MAX_INTERIOR_BLOCKS) {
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

        // The controller seals the frame position it occupies. It is still
        // excluded from the later tagged-frame lookup, so it cannot satisfy
        // the glass/frame composition requirement by itself.
        if (controllerPos != null && pos.equals(controllerPos)) {
            blockTypes.put(packedPos, FRAME_BOUNDARY);
            return FRAME_BOUNDARY;
        }

        BlockState state = level.getBlockState(pos);
        byte blockType;
        if (isGlass(state)) {
            blockType = GLASS_BOUNDARY;
        } else if (isFrame(state)) {
            blockType = FRAME_BOUNDARY;
        } else if (isFullBlock(level, pos, state)) {
            blockType = FULL_BLOCK;
        } else {
            blockType = PASSABLE_BLOCK;
        }
        blockTypes.put(packedPos, blockType);
        return blockType;
    }
    /**
     * Every connected glass surface must be linked to a tagged frame. Once one
     * glass in a component sees a frame, the remaining glass only needs to be
     * connected to that surface and does not repeat the expensive plane scan.
     */
    private static boolean everyGlassComponentHasFrameInPlanes(
        Level level,
        LongSet glassPositions,
        BlockPos excludedPos
    ) {
        if (glassPositions.isEmpty()) {
            return false;
        }

        int[] scanOffsets = glassScanOffsets();
        LongSet unvisitedGlass = new LongOpenHashSet(glassPositions);
        LongSet validFramePositions = new LongOpenHashSet();
        LongSet invalidFramePositions = new LongOpenHashSet();
        long excludedPackedPos = excludedPos == null ? 0L : excludedPos.asLong();
        BlockPos.MutableBlockPos scanCursor = new BlockPos.MutableBlockPos();
        LongArrayFIFOQueue componentQueue = new LongArrayFIFOQueue();
        BlockPos.MutableBlockPos componentNeighbor = new BlockPos.MutableBlockPos();

        while (!unvisitedGlass.isEmpty()) {
            long componentStart = unvisitedGlass.iterator().nextLong();
            unvisitedGlass.remove(componentStart);
            componentQueue.enqueue(componentStart);
            boolean componentHasFrame = false;

            while (!componentQueue.isEmpty()) {
                long packedGlassPos = componentQueue.dequeueLong();
                BlockPos glassPos = BlockPos.of(packedGlassPos);

                if (!componentHasFrame && glassHasFrameInPlanes(
                    level,
                    glassPos,
                    scanOffsets,
                    excludedPos,
                    excludedPackedPos,
                    validFramePositions,
                    invalidFramePositions,
                    scanCursor
                )) {
                    componentHasFrame = true;
                }

                for (Direction direction : Direction.values()) {
                    componentNeighbor.set(
                        glassPos.getX() + direction.getStepX(),
                        glassPos.getY() + direction.getStepY(),
                        glassPos.getZ() + direction.getStepZ()
                    );
                    long packedNeighbor = componentNeighbor.asLong();
                    if (unvisitedGlass.remove(packedNeighbor)) {
                        componentQueue.enqueue(packedNeighbor);
                    }
                }
            }

            if (!componentHasFrame) {
                return false;
            }
        }

        return true;
    }

    private static boolean hasAdjacentGroundedFrame(
        Level level,
        BlockPos glassPos,
        BlockPos excludedPos,
        LongSet validFramePositions,
        LongSet invalidFramePositions
    ) {
        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (Direction direction : Direction.values()) {
            neighbor.set(
                glassPos.getX() + direction.getStepX(),
                glassPos.getY() + direction.getStepY(),
                glassPos.getZ() + direction.getStepZ()
            );
            if (isGroundedFrame(
                level,
                neighbor,
                excludedPos,
                validFramePositions,
                invalidFramePositions
            )) {
                return true;
            }
        }
        return false;
    }
    private static boolean glassHasFrameInPlanes(
        Level level,
        BlockPos glassPos,
        int[] scanOffsets,
        BlockPos excludedPos,
        long excludedPackedPos,
        LongSet validFramePositions,
        LongSet invalidFramePositions,
        BlockPos.MutableBlockPos cursor
    ) {
        if (hasAdjacentGroundedFrame(
            level,
            glassPos,
            excludedPos,
            validFramePositions,
            invalidFramePositions
        )) {
            return true;
        }

        for (int index = 0; index < scanOffsets.length; index += 3) {
            cursor.set(
                glassPos.getX() + scanOffsets[index],
                glassPos.getY() + scanOffsets[index + 1],
                glassPos.getZ() + scanOffsets[index + 2]
            );
            long packedCursor = cursor.asLong();

            if (excludedPos != null && packedCursor == excludedPackedPos) {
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
                excludedPos,
                validFramePositions,
                invalidFramePositions
            )) {
                return true;
            }
        }

        return false;
    }

    /**
     * A valid frame is part of a component connected through a 3x3x3
     * neighborhood. The component must contain at least two frame blocks and
     * one of its blocks must stand directly on a non-frame full block.
     */
    private static boolean isGroundedFrame(
        Level level,
        BlockPos start,
        BlockPos excludedPos,
        LongSet validFramePositions,
        LongSet invalidFramePositions
    ) {
        long packedStart = start.asLong();
        if (validFramePositions.contains(packedStart)) {
            return true;
        }
        if (invalidFramePositions.contains(packedStart)
            || (excludedPos != null && start.equals(excludedPos))
            || !level.isLoaded(start)
            || !isFrame(level.getBlockState(start))) {
            invalidFramePositions.add(packedStart);
            return false;
        }

        LongSet component = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        component.add(packedStart);
        queue.enqueue(packedStart);
        boolean touchesGround = false;
        boolean hasFrameNeighbor = false;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos support = new BlockPos.MutableBlockPos();

        while (!queue.isEmpty()) {
            BlockPos framePos = BlockPos.of(queue.dequeueLong());
            support.set(framePos.getX(), framePos.getY() - 1, framePos.getZ());
            if ((excludedPos == null || !support.equals(excludedPos)) && level.isLoaded(support)) {
                BlockState supportState = level.getBlockState(support);
                if (!isFrame(supportState)
                    && !isGlass(supportState)
                    && isFullBlock(level, support, supportState)) {
                    touchesGround = true;
                }
            }

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        cursor.set(
                            framePos.getX() + dx,
                            framePos.getY() + dy,
                            framePos.getZ() + dz
                        );
                        if ((excludedPos != null && cursor.equals(excludedPos))
                            || !level.isLoaded(cursor)
                            || !isFrame(level.getBlockState(cursor))) {
                            continue;
                        }

                        hasFrameNeighbor = true;
                        long packedNeighbor = cursor.asLong();
                        if (component.add(packedNeighbor)) {
                            if (component.size() > MAX_FRAME_BLOCKS) {
                                invalidFramePositions.addAll(component);
                                return false;
                            }
                            queue.enqueue(packedNeighbor);
                        }
                    }
                }
            }
        }

        boolean valid = hasFrameNeighbor && touchesGround;
        (valid ? validFramePositions : invalidFramePositions).addAll(component);
        return valid;
    }

    private static int[] glassScanOffsets() {
        int configuredSize = Config.glassPlaneSize();
        int[] offsets = cachedGlassScanOffsets;
        if (cachedPlaneSize == configuredSize && offsets.length != 0) {
            return offsets;
        }

        synchronized (GreenhouseDetector.class) {
            if (cachedPlaneSize != configuredSize || cachedGlassScanOffsets.length == 0) {
                cachedGlassScanOffsets = createGlassScanOffsets(configuredSize);
                cachedPlaneSize = configuredSize;
            }
            return cachedGlassScanOffsets;
        }
    }

    private static int[] createGlassScanOffsets(int planeSize) {
        int radius = planeSize / 2;
        int uniqueOffsetCount = 2 * planeSize * planeSize - planeSize - 1;
        int[] offsets = new int[uniqueOffsetCount * 3];
        int index = 0;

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

    private static boolean isStructuralBoundary(BlockState state) {
        return isGlass(state) || isFrame(state);
    }

    private static boolean isFullBlock(Level level, BlockPos pos, BlockState state) {
        return Block.isShapeFullBlock(state.getCollisionShape(level, pos));
    }

    private static boolean isGlass(BlockState state) {
        return state.is(GLASS_BLOCK);
    }

    private static boolean isFrame(BlockState state) {
        return state.is(GREENHOUSE_FRAME) || state.is(COMMON_WOODEN_BLOCK);
    }

    private static TagKey<Block> tag(String namespace, String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    private static final class BoundarySummary {
        private final LongSet glassPositions = new LongOpenHashSet();

        private void recordGlass(long packedPos) {
            this.glassPositions.add(packedPos);
        }
    }
}
