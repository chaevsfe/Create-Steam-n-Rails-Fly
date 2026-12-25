/*
 * Steam 'n' Rails
 * Copyright (c) 2022-2026 The Railways Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.railwayteam.railways.content.switches;

import com.railwayteam.railways.Railways;
import com.railwayteam.railways.content.switches.TrackSwitchBlock.SwitchConstraint;
import com.railwayteam.railways.content.switches.TrackSwitchBlock.SwitchState;
import com.railwayteam.railways.multiloader.Env;
import com.railwayteam.railways.registry.CRBlockPartials;
import com.railwayteam.railways.registry.CREdgePointTypes;
import com.railwayteam.railways.util.TrackOverlayOffset;
import com.zurrtum.create.Create;
import com.zurrtum.create.api.contraption.transformable.TransformableBlockEntity;
import com.zurrtum.create.content.contraptions.StructureTransform;
import com.zurrtum.create.content.trains.graph.TrackEdge;
import com.zurrtum.create.content.trains.graph.TrackGraph;
import com.zurrtum.create.content.trains.graph.TrackGraphLocation;
import com.zurrtum.create.content.trains.graph.TrackNodeLocation;
import com.zurrtum.create.content.trains.track.TrackTargetingBehaviour;
import com.zurrtum.create.foundation.blockEntity.SmartBlockEntity;
import com.zurrtum.create.api.behaviour.BlockEntityBehaviour;
import com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerScrollOptionBehaviour;
import com.zurrtum.create.client.flywheel.lib.model.baked.PartialModel;
import com.zurrtum.create.catnip.animation.LerpedFloat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static com.railwayteam.railways.content.switches.TrackSwitchBlock.LOCKED;
import static java.util.stream.Collectors.toSet;
import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;


public class TrackSwitchBlockEntity extends SmartBlockEntity implements TransformableBlockEntity {
    public TrackTargetingBehaviour<TrackSwitch> edgePoint;
    private SwitchState state;
    private int lastAnalogOutput = 0;
    private final boolean[] previousPower = new boolean[6];

    protected ServerScrollOptionBehaviour<AutoMode> autoMode;
    private boolean autoModeUnset;

    int exitCount = 0; // client only
    final TrackOverlayOffset overlayOffset = new TrackOverlayOffset();

    private @Nullable TrackGraphLocation graphLocation;
    private @Nullable TrackEdge graphEdge;

    /**
     * Only for use in ponders
     */
    @ApiStatus.Internal
    public void setStatePonder(SwitchState state) {
        this.state = state;
    }

    public record PonderData(Vec3 basePos, @Nullable Vec3 leftBranch, @Nullable Vec3 straightBranch, @Nullable Vec3 rightBranch) {
        Map<SwitchState, Vec3> getBranches() {
            Map<SwitchState, Vec3> branches = new HashMap<>();
            if (leftBranch != null)
                branches.put(SwitchState.REVERSE_LEFT, leftBranch);
            if (straightBranch != null)
                branches.put(SwitchState.NORMAL, straightBranch);
            if (rightBranch != null)
                branches.put(SwitchState.REVERSE_RIGHT, rightBranch);
            return branches;
        }
    }
    @ApiStatus.Internal
    public @Nullable PonderData ponderData;

    enum AutoMode {
        MANUAL_ONLY,
        AUTO
    }

    @Nullable
    public TrackSwitch getSwitch() {
        return edgePoint == null ? null : edgePoint.getEdgePoint();
    }

    final LerpedFloat lerpedAngle = LerpedFloat.angular().chase(0.0, 0.3, LerpedFloat.Chaser.EXP);

    public TrackSwitchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }
    public void addBehaviours(List<BlockEntityBehaviour<?>> behaviours) {
        behaviours.add(edgePoint = new TrackTargetingBehaviour<>(this, CREdgePointTypes.SWITCH));
        if (isAutomatic()) {
            autoMode = new ServerScrollOptionBehaviour<>(AutoMode.class, this);
            autoMode.withCallback($ -> applyAutoMode());
            behaviours.add(autoMode);
            Env.CLIENT.runIfCurrent(() -> () -> behaviours.add(TrackSwitchModeScrollOptionBehaviour.create(this)));
        }
    }

    boolean shouldAutoTrainsSwitch() {
        return autoMode != null && autoMode.get() == AutoMode.AUTO;
    }

    private void applyAutoMode() {
        autoModeUnset = false;
        TrackSwitch sw = getSwitch();
        if (sw == null || level == null || level.isClientSide())
            return;
        syncAutoMode(sw);
    }

    void syncAutoMode(TrackSwitch sw) {
        if (autoMode == null)
            return;
        if (autoModeUnset) {
            autoModeUnset = false;
            if (sw.shouldAutoTrainsSwitch())
                autoMode.setValue(AutoMode.AUTO.ordinal());
        }
        if (sw.shouldAutoTrainsSwitch() == shouldAutoTrainsSwitch())
            return;
        sw.setAutoTrainsSwitch(shouldAutoTrainsSwitch());
        Create.RAILWAYS.markTracksDirty();
    }

    public void transform(BlockEntity blockEntity, StructureTransform structureTransform) {
        edgePoint.transform(blockEntity, structureTransform);
    }

    public boolean isAutomatic() {
        if (getBlockState().getBlock() instanceof TrackSwitchBlock block) {
            return block.isAutomatic;
        }
        return false;
    }

    public boolean isLocked() {
        return getBlockState().getValue(TrackSwitchBlock.LOCKED);
    }

    private void enterState(SwitchState state) {
        if (this.state == state)
            return;
        this.state = state;
        notifyUpdate();
    }

    @NotNull
    public SwitchState getState() {
        return state == null ? SwitchState.NORMAL : state;
//        return getBlockState().getValue(STATE);
    }

    /*public void setState(SwitchState state) {
        updateSwitchState(trackSwitch -> {
            trackSwitch.setSwitchState(state);
            onStateChange();
        });
    }*/

    public boolean isNormal() {
        return getState() == SwitchState.NORMAL;
    }

    public boolean isReverseLeft() {
        return getState() == SwitchState.REVERSE_LEFT;
    }

    public boolean isReverseRight() {
        return getState() == SwitchState.REVERSE_RIGHT;
    }

    public boolean hasExit(SwitchState state) {
        TrackSwitch sw = getSwitch();
        if (sw == null)
            return false;
        return switch (state) {
            case NORMAL -> sw.hasStraightExit();
            case REVERSE_RIGHT -> sw.hasRightExit();
            case REVERSE_LEFT -> sw.hasLeftExit();
        };
    }

    public PartialModel getOverlayModel() {
        TrackSwitch sw = edgePoint.getEdgePoint();
        if (sw == null) {
            return null;
        }

        if (sw.hasStraightExit() && sw.hasLeftExit() && sw.hasRightExit()) {
            if (isNormal()) {
                return CRBlockPartials.SWITCH_3WAY_STRAIGHT;
            } else if (isReverseLeft()) {
                return CRBlockPartials.SWITCH_3WAY_LEFT;
            } else if (isReverseRight()) {
                return CRBlockPartials.SWITCH_3WAY_RIGHT;
            }
        } else if (sw.hasStraightExit() && sw.hasLeftExit()) {
            return isNormal() ? CRBlockPartials.SWITCH_LEFT_STRAIGHT
                    : CRBlockPartials.SWITCH_LEFT_TURN;
        } else if (sw.hasStraightExit() && sw.hasRightExit()) {
            return isNormal() ? CRBlockPartials.SWITCH_RIGHT_STRAIGHT
                    : CRBlockPartials.SWITCH_RIGHT_TURN;
        } else if (sw.hasLeftExit() && sw.hasRightExit()) {
            return isReverseLeft() ? CRBlockPartials.SWITCH_2WAY_LEFT
                    : CRBlockPartials.SWITCH_2WAY_RIGHT;
        }

        return CRBlockPartials.SWITCH_NONE;
    }

    private @Nullable TrackGraphLocation findGraphLocation() {
        if (graphEdge == null || !edgePoint.hasValidTrack() || findGraphEdge() != graphEdge) {
            graphLocation = edgePoint.determineGraphLocation();
            graphEdge = findGraphEdge();
        }
        return graphLocation;
    }

    private @Nullable TrackEdge findGraphEdge() {
        if (graphLocation == null)
            return null;
        TrackGraph graph = graphLocation.graph;
        if (Create.RAILWAYS.sided(level).trackNetworks.get(graph.id) != graph)
            return null;
        return graph.getConnection(graphLocation.edge.map(graph::locateNode));
    }

    void calculateExits(TrackSwitch sw) {
        TrackGraphLocation loc;
        try {
            loc = findGraphLocation();
        } catch (ClassCastException ignored) { // if we are targeting air, catch the crash
            return;
        }
        if (loc == null)
            return;
        TrackGraph graph = loc.graph;
        TrackEdge edge = graph
                .getConnectionsFrom(graph.locateNode(loc.edge.getFirst()))
                .get(graph.locateNode(loc.edge.getSecond()));
        if (edge == null) return;

        Set<TrackNodeLocation> exits = graph.getConnectionsFrom(edge.node2).values()
                .stream()
                .filter(e -> e != edge)
                // Edges with reversed nodes, i.e. (a, b) and (b, a)
                .filter(e -> !e.node1.getLocation().equals(edge.node2.getLocation())
                        || !e.node2.getLocation().equals(edge.node1.getLocation()))
                .map(e -> e.node2.getLocation())
                .collect(toSet());

        if (Math.abs(loc.position - (edge.getLength() - 0.5)) > 0.5) {
            exits = Set.of();
        }

        sw.updateExits(edge.node2.getLocation(), exits);
    }

    private final int clientLazyTickRate = 10;
    private int clientLazyTickCounter = 0;
    public void tick() {
        super.tick();

        if (level != null) {
            TrackSwitch sw = getSwitch();
            if (sw != null) {
                sw.setLocked(isLocked());
            }
            if (level.isClientSide()) {
                if (sw != null) {
                    sw.setSwitchState(getState());
                    exitCount = sw.getExits().size();
                }
                lerpedAngle.tickChaser();
                clientLazyTickCounter++;
                if (clientLazyTickCounter >= clientLazyTickRate || (sw != null && sw.doForceTickClient())) {
                    clientLazyTick();
                    clientLazyTickCounter = 0;
                }
            } else {
                if (sw == null) {
                    enterState(SwitchState.NORMAL);
                    return;
                }
                syncAutoMode(sw);
                enterState(sw.getSwitchState());
                if (getTargetAnalogOutput() != lastAnalogOutput) {
                    lastAnalogOutput = getTargetAnalogOutput();
                    level.updateNeighbourForOutputSignal(getBlockPos(), getBlockState().getBlock());
                }
            }
        }

        //checkRedstoneInputs();
    }

    // Borrowed from Create's StationBlockEntity
    /*private boolean updateSwitchState(Consumer<TrackSwitch> updateState) {
        TrackSwitch trackSwitch = getSwitch();
        TrackGraphLocation graphLocation = edgePoint.determineGraphLocation();
        if (trackSwitch == null || graphLocation == null)
            return false;

        updateState.accept(trackSwitch);
//        Create.RAILWAYS.sync.pointAdded(graphLocation.graph, trackSwitch);
//        Create.RAILWAYS.markTracksDirty();
        return true;
    }*/

    /*protected void onStateChange() {
        if (level != null) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 0);
            if (level.isClientSide())
                clientLazyTick();
        }
    }*/

    boolean cycleState() {
        return cycleState(SwitchConstraint.NONE);
    }

    boolean cycleState(SwitchConstraint constraint) {
        SwitchState oldState = getState();

        TrackSwitch sw = getSwitch();
        if (sw == null) {
            return false;
        }

        SwitchState newState = oldState.nextStateFor(sw, constraint);
        if (oldState != newState)
            return sw.setSwitchState(newState);
        return false;
    }

    InteractionResult onUse(boolean reverseDirection) {
        if (!isLocked()) {
            cycleState(reverseDirection ? SwitchConstraint.TO_LEFT : SwitchConstraint.TO_RIGHT);
//            level.setBlockAndUpdate(getBlockPos(), getBlockState());
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.CONSUME;
    }

    boolean onProjectileHit() {
        if (!isLocked()) {
            cycleState();
//            level.setBlockAndUpdate(getBlockPos(), getBlockState());
            return true;
        }
        return false;
    }

    private boolean hasSignal(Direction direction) {
        if (direction != Direction.UP && direction != Direction.DOWN) {
            direction = Direction.from2DDataValue(direction.get2DDataValue()
                    + getBlockState().getValue(FACING).get2DDataValue());
        }
        return getLevel() != null && getLevel().hasSignal(getBlockPos().relative(direction), direction);
    }

    private boolean hasNewSignal(Direction direction) {
        return hasNewSignal(direction, true);
    }

    private boolean hasNewSignal(Direction direction, boolean updatePreviousPower) {
        int i = direction.ordinal();
        boolean powered = hasSignal(direction);
        boolean ret = !previousPower[i] && powered;
        if (updatePreviousPower)
            previousPower[i] = powered;
        return ret;
    }

    void checkRedstoneInputs() {
        BlockState state = getBlockState();
        Level level = getLevel();
        BlockPos pos = getBlockPos();

        boolean alreadyLocked = isLocked();
        boolean shouldLock = hasSignal(Direction.DOWN);

        if (shouldLock ^ alreadyLocked) {
            level.setBlockAndUpdate(pos, state.setValue(LOCKED, shouldLock));
            TrackSwitch sw = getSwitch();
            if (sw != null) {
                sw.setLocked(shouldLock);
            }
//            updateSwitchState(sw -> sw.setLocked(shouldLock));
        }

        /*
        NORTH - right
        SOUTH - left
        EAST / WEST - straight
         */
        TrackSwitch sw = getSwitch();
        if (sw == null)
            return;
        if (hasNewSignal(Direction.EAST) || hasNewSignal(Direction.WEST)) {
            sw.setSwitchState(SwitchState.NORMAL);
        } else if (hasNewSignal(Direction.NORTH)) {
            sw.setSwitchState(SwitchState.REVERSE_RIGHT);
        } else if (hasNewSignal(Direction.SOUTH)) {
            sw.setSwitchState(SwitchState.REVERSE_LEFT);
        } else if (hasNewSignal(Direction.UP)) {
            cycleState();
        }
    }

    public void clientLazyTick() {
        try {
            TrackSwitch sw = getSwitch();
            if (sw == null) return;

            TrackGraphLocation loc = findGraphLocation();
            if (loc == null) return;

            sw.updateEdges(loc.graph);
        } catch (ClassCastException ignored) {} // if we are targeting air, catch the crash
    }

    /*protected void followAutomaticSwitching() {
        if (isAutomatic() && edgePoint.getEdgePoint() != null && edgePoint.determineGraphLocation() != null) {
            edgePoint.getEdgePoint().switchForEdges(edgePoint.determineGraphLocation().graph);
        }
    }*/

    protected void restoreEdges() {
        try {
            TrackSwitch sw = getSwitch();
            if (sw == null) return;

            TrackGraphLocation loc = edgePoint.determineGraphLocation();
            if (loc == null) return;

            sw.setEdgesActive(loc.graph);
        } catch (ClassCastException ignored) {} // if we are targeting air, catch the crash
    }
    public void remove() {
        super.remove();
        restoreEdges();
    }
    public void destroy() {
        restoreEdges();
        super.destroy();
    }
    public void lazyTick() {
        super.lazyTick();
        TrackSwitch sw = getSwitch();
        if (sw != null) {
            calculateExits(sw);
        }
    }

    @Override
    protected void write(ValueOutput output, boolean clientPacket) {
        super.write(output, clientPacket);

        if (autoModeUnset && !clientPacket)
            output.discard("ScrollValue");
        if (clientPacket)
            output.putString("SwitchState", (state == null ? SwitchState.NORMAL : state).getSerializedName());
        output.putInt("AnalogOutput", lastAnalogOutput);
        byte previousPowerState = 0;
        for (int i = 0; i < 6; i++) {
            previousPowerState |= (previousPower[i] ? 1 : 0) << i;
        }
        output.putByte("PreviousPowerState", previousPowerState);
    }

    @Override
    protected void read(ValueInput input, boolean clientPacket) {
        super.read(input, clientPacket);

        if (clientPacket) {
            String switchState = input.getStringOr("SwitchState", "").toUpperCase(Locale.ROOT);
            try {
                state = SwitchState.valueOf(switchState);
            } catch (IllegalArgumentException e) {
                Railways.LOGGER.error("Failed to read SwitchState", e);
            }
        } else {
            autoModeUnset = autoMode != null && input.getInt("ScrollValue").isEmpty();
        }
        lastAnalogOutput = input.getIntOr("AnalogOutput", 0);
        byte previousPowerState = input.getByteOr("PreviousPowerState", (byte) 0);
        for (int i = 0; i < 6; i++) {
            previousPower[i] = (previousPowerState & (1 << i)) != 0;
        }
    }

    public int getTargetAnalogOutput() {
        if (state == null)
            return 0;
        return switch (state) {
            case NORMAL -> 0;
            case REVERSE_LEFT -> 1;
            case REVERSE_RIGHT -> 2;
        };
    }
    protected AABB createRenderBoundingBox() {
        return new AABB(Vec3.atLowerCornerOf(worldPosition), Vec3.atLowerCornerOf(edgePoint.getGlobalPosition()))
                .inflate(2);
    }
}
