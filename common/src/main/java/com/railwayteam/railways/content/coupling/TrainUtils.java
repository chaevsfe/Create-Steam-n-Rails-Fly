/*
 * Steam 'n' Rails
 * Copyright (c) 2022-2025 The Railways Team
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

package com.railwayteam.railways.content.coupling;

import com.railwayteam.railways.Railways;
import com.railwayteam.railways.content.schedule.StationLoadedCondition;
import com.railwayteam.railways.mixin.AccessorTrain;
import com.railwayteam.railways.mixin_interfaces.IHandcarTrain;
import com.railwayteam.railways.multiloader.PlayerSelection;
import com.railwayteam.railways.registry.CRPackets;
import com.railwayteam.railways.util.packet.AddTrainEndPacket;
import com.railwayteam.railways.util.packet.CarriageContraptionEntityUpdatePacket;
import com.railwayteam.railways.util.packet.ChopTrainEndPacket;
import com.zurrtum.create.Create;
import com.zurrtum.create.catnip.data.Couple;
import com.zurrtum.create.catnip.data.Pair;
import com.zurrtum.create.content.trains.entity.Carriage;
import com.zurrtum.create.content.trains.entity.CarriageContraption;
import com.zurrtum.create.content.trains.entity.CarriageContraptionEntity;
import com.zurrtum.create.content.trains.entity.Navigation;
import com.zurrtum.create.content.trains.entity.Train;
import com.zurrtum.create.content.trains.entity.TravellingPoint;
import com.zurrtum.create.content.trains.graph.TrackNode;
import com.zurrtum.create.content.trains.schedule.ScheduleRuntime;
import com.zurrtum.create.content.trains.schedule.condition.ScheduleWaitCondition;
import com.zurrtum.create.content.trains.schedule.condition.StationPoweredCondition;
import com.zurrtum.create.content.trains.schedule.condition.StationUnloadedCondition;
import com.zurrtum.create.content.trains.signal.SignalBoundary;
import com.zurrtum.create.content.trains.signal.TrackEdgePoint;
import com.zurrtum.create.content.trains.station.GlobalStation;
import com.zurrtum.create.infrastructure.packet.s2c.AddTrainPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.mutable.MutableDouble;
import org.apache.commons.lang3.mutable.MutableObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class TrainUtils {
    private static final int FIRST = 0, MIDDLE = 1, LAST = 2, BOTH = 3;
    private static final double SIGNAL_REACH = 0.1, SIGNAL_ROOM = 0.02, PARKING_ROOM = 1;

    public static Train splitTrain(Train train, int numberOffEnd) {
        if (((IHandcarTrain) train).railways$isHandcar())
            return train;
        if (numberOffEnd == 0)
            return train;
        if (train.carriages.size() <= numberOffEnd)
            return train;
        if (!allCarriagesLoaded(train))
            return train;

        Integer frontSpacingBackup = null;
        Carriage[] lastCarriages = new Carriage[numberOffEnd];
        Integer[] lastCarriageSpacings = new Integer[numberOffEnd - 1];

        for (int i = numberOffEnd - 1; i >= 0; i--) {
            lastCarriages[i] = train.carriages.remove(train.carriages.size() - 1);
            if (i > 0) {
                lastCarriageSpacings[i - 1] = train.carriageSpacing.remove(train.carriageSpacing.size() - 1);
            } else {
                frontSpacingBackup = train.carriageSpacing.remove(train.carriageSpacing.size() - 1);
            }
        }

        double[] originalStress = ((AccessorTrain) train).railways$getStress();
        double[] newStress = new double[Math.max(0, originalStress.length - numberOffEnd)];
        System.arraycopy(originalStress, 0, newStress, 0, newStress.length);
        ((AccessorTrain) train).railways$setStress(newStress);

        Train newTrain;
        try {
            newTrain = new Train(UUID.randomUUID(), train.owner, train.graph, new ArrayList<>(List.of(lastCarriages)),
                new ArrayList<>(List.of(lastCarriageSpacings)), hasBackwardControls(lastCarriages), 0);
        } catch (RuntimeException e) {
            train.carriages.addAll(List.of(lastCarriages));
            if (frontSpacingBackup != null)
                train.carriageSpacing.add(frontSpacingBackup);
            train.carriageSpacing.addAll(List.of(lastCarriageSpacings));
            ((AccessorTrain) train).railways$setStress(originalStress);
            Railways.LOGGER.warn("Failed to split train {}", train.id, e);
            return train;
        }

        train.doubleEnded = hasBackwardControls(train.carriages);
        if (!train.name.getString().contains("Split off from: "))
            newTrain.name = Component.literal("Split off from: " + train.name.getString());
        else
            newTrain.name = Component.literal(train.name.getString());

        for (int i = 0; i < lastCarriages.length; i++) {
            Carriage carriage = lastCarriages[i];
            int carriageIndex = i;
            carriage.setTrain(newTrain);
            carriage.forEachPresentEntity(cce -> {
                cce.carriageIndex = carriageIndex;
                cce.trainId = newTrain.id;
                cce.setCarriage(carriage);
                cce.syncCarriage();
            });
        }

        for (int i = 0; i < train.carriages.size(); i++) {
            Carriage carriage = train.carriages.get(i);
            int carriageIndex = i;
            carriage.setTrain(train);
            carriage.forEachPresentEntity(cce -> {
                cce.carriageIndex = carriageIndex;
                cce.trainId = train.id;
                cce.setCarriage(carriage);
                cce.syncCarriage();
            });
        }

        recountSignalBlocks(train, new HashSet<>(train.occupiedSignalBlocks.keySet()));
        newTrain.collectInitiallyOccupiedSignalBlocks();

        Create.RAILWAYS.addTrain(newTrain);
        PlayerSelection allPlayers = PlayerSelection.all();
        CRPackets.PACKETS.sendTo(allPlayers, new AddTrainPacket(newTrain));
        CRPackets.PACKETS.sendTo(allPlayers, new ChopTrainEndPacket(train, numberOffEnd, train.doubleEnded));
        Arrays.stream(lastCarriages).forEach(carriage -> carriage.forEachPresentEntity(
            cce -> CRPackets.PACKETS.sendTo(allPlayers, new CarriageContraptionEntityUpdatePacket(cce, newTrain))));
        train.carriages.forEach(carriage -> carriage.forEachPresentEntity(
            cce -> CRPackets.PACKETS.sendTo(allPlayers, new CarriageContraptionEntityUpdatePacket(cce, train))));

        if (train.carriages.isEmpty())
            Create.RAILWAYS.removeTrain(train.id);

        double rollOut = train.speed < 0 ? train.speed * train.speed / (2 * train.acceleration()) : 0;
        boolean parked = rollOut < PARKING_ROOM && tryToParkNearby(newTrain, 0.75);
        if (!parked && train.speed < 0)
            newTrain.speed = train.speed;
        boolean atSignal = !parked && standBeforeSignal(newTrain);
        if (train.runtime.getSchedule() != null && !hasConductor(train) && hasConductor(newTrain)
            && (!newTrain.hasForwardConductor() || atSignal))
            moveSchedule(train, newTrain);
        newTrain.collectInitiallyOccupiedSignalBlocks();

        return newTrain;
    }

    private static void recountSignalBlocks(Train train, Set<UUID> claimed) {
        train.collectInitiallyOccupiedSignalBlocks();
        if (!train.updateSignalBlocks)
            train.occupiedSignalBlocks.keySet().retainAll(claimed);
    }

    private static Set<UUID> blocksBetween(Train backTrain, Train frontTrain, double spacing) {
        Set<UUID> blocks = new HashSet<>();
        TravellingPoint nose = backTrain.carriages.getFirst().getLeadingPoint();
        TravellingPoint tail = frontTrain.carriages.getLast().getTrailingPoint();
        if (backTrain.graph == null || backTrain.graph != frontTrain.graph || nose.edge == null || tail.edge == null)
            return blocks;
        TravellingPoint scout = copy(nose);
        double gap = Math.min(spacing, nose.getPosition(backTrain.graph).distanceTo(tail.getPosition(backTrain.graph)));
        scout.travel(backTrain.graph, gap, scout.follow(tail), (distance, couple) -> {
            if (couple.getFirst() instanceof SignalBoundary signal)
                couple.getSecond().forEach(side -> blocks.add(signal.getGroup(side)));
            return false;
        });
        return blocks;
    }

    public static boolean tryToParkNearby(Train train, double maxDistance) {
        if (train.carriages.isEmpty() || train.graph == null)
            return false;
        final double offsetDist = 0.05;
        Carriage leadingCarriage = train.carriages.get(0);
        int leadingType = train.carriages.size() == 1 ? BOTH : FIRST;
        TravellingPoint discoveryPoint = scoutBehindNose(train, offsetDist);
        MutableObject<GlobalStation> targetStation = new MutableObject<>(null);
        double distance = discoveryPoint.travel(train.graph, maxDistance + offsetDist,
            discoveryPoint.steer(TravellingPoint.SteerDirection.NONE, new Vec3(0, 1, 0)),
            (Double a, Pair<TrackEdgePoint, Couple<TrackNode>> couple) -> {
                if (couple.getFirst() instanceof GlobalStation station && station.canApproachFrom(couple.getSecond().getSecond())
                    && (station.getNearestTrain() == null || station.getNearestTrain() == train) && station.getPresentTrain() == null) {
                    targetStation.setValue(station);
                    return true;
                }
                return false;
            });

        if (targetStation.getValue() == null)
            return false;

        Navigation oldNavigation = train.navigation;
        ScheduleRuntime oldRuntime = train.runtime;
        train.navigation = new Navigation(train);
        train.runtime = new ScheduleRuntime(train);
        train.navigation.destination = targetStation.getValue();
        leadingCarriage.travel(null, train.graph, -offsetDist, null, null, leadingType);
        leadingCarriage.travel(null, train.graph, Math.max(0.01, distance) + offsetDist, discoveryPoint, null, leadingType);
        targetStation.getValue().reserveFor(train);
        train.navigation.train = null;
        train.runtime = oldRuntime;
        train.navigation = oldNavigation;
        return true;
    }

    private static boolean standBeforeSignal(Train train) {
        if (train.carriages.isEmpty() || train.graph == null)
            return false;
        List<Carriage> carriages = train.carriages;
        TravellingPoint scout = scoutBehindNose(train, SIGNAL_REACH);
        MutableDouble signalAt = new MutableDouble(-1);
        scout.travel(train.graph, SIGNAL_REACH + SIGNAL_ROOM, scout.follow(carriages.getFirst().getLeadingPoint()), (distance, couple) -> {
            if (!(couple.getFirst() instanceof SignalBoundary))
                return false;
            signalAt.setValue(distance);
            return true;
        });
        if (signalAt.doubleValue() < 0)
            return false;

        double back = SIGNAL_REACH + SIGNAL_ROOM - signalAt.doubleValue();
        int last = carriages.size() - 1;
        for (int i = last; i >= 0; i--) {
            int type = last == 0 ? BOTH : i == 0 ? FIRST : i == last ? LAST : MIDDLE;
            carriages.get(i).travel(null, train.graph, -back,
                i == 0 ? null : carriages.get(i - 1).getTrailingPoint(),
                i == last ? null : carriages.get(i + 1).getLeadingPoint(), type);
        }
        return true;
    }

    private static TravellingPoint scoutBehindNose(Train train, double distance) {
        Carriage leadingCarriage = train.carriages.getFirst();
        TravellingPoint scout = copy(leadingCarriage.getLeadingPoint());
        scout.travel(train.graph, -distance, scout.follow(leadingCarriage.leadingBogey().trailing()));
        return scout;
    }

    private static TravellingPoint copy(TravellingPoint original) {
        TravellingPoint copy = new TravellingPoint(original.node1, original.node2, original.edge, original.position, original.upsideDown);
        copy.blocked = original.blocked;
        return copy;
    }

    public static Train combineTrains(Train frontTrain, Train backTrain, BlockPos itemDropPos, Level itemDropLevel, int carriageSpacing) {
        return combineTrains(frontTrain, backTrain, Vec3.atBottomCenterOf(itemDropPos), itemDropLevel, carriageSpacing);
    }

    /**
     * Adds the carriages of backTrain onto the end of frontTrain.
     */
    public static Train combineTrains(Train frontTrain, Train backTrain, Vec3 itemDropPos, Level itemDropLevel, int carriageSpacing) {
        if (((IHandcarTrain) frontTrain).railways$isHandcar() || ((IHandcarTrain) backTrain).railways$isHandcar())
            return frontTrain;
        if (frontTrain.derailed || backTrain.derailed)
            return frontTrain;
        if (!allCarriagesLoaded(frontTrain) || !allCarriagesLoaded(backTrain))
            return frontTrain;

        Set<UUID> claimed = blocksBetween(backTrain, frontTrain, carriageSpacing);
        claimed.addAll(frontTrain.occupiedSignalBlocks.keySet());
        claimed.addAll(backTrain.occupiedSignalBlocks.keySet());

        frontTrain.carriages.addAll(backTrain.carriages);
        backTrain.carriages.clear();

        frontTrain.carriageSpacing.add(carriageSpacing);
        frontTrain.carriageSpacing.addAll(backTrain.carriageSpacing);
        backTrain.carriageSpacing.clear();

        double[] frontStress = ((AccessorTrain) frontTrain).railways$getStress();
        double[] backStress = ((AccessorTrain) backTrain).railways$getStress();
        double[] newStress = new double[frontStress.length + backStress.length + 1];
        System.arraycopy(frontStress, 0, newStress, 0, frontStress.length);
        System.arraycopy(backStress, 0, newStress, frontStress.length + 1, backStress.length);
        ((AccessorTrain) frontTrain).railways$setStress(newStress);

        frontTrain.doubleEnded = hasBackwardControls(frontTrain.carriages);
        for (int i = 0; i < frontTrain.carriages.size(); i++) {
            Carriage carriage = frontTrain.carriages.get(i);
            int carriageIndex = i;
            carriage.setTrain(frontTrain);
            carriage.forEachPresentEntity(cce -> {
                cce.carriageIndex = carriageIndex;
                cce.trainId = frontTrain.id;
                cce.setCarriage(carriage);
            });
        }

        if (backTrain.getCurrentStation() != null)
            backTrain.getCurrentStation().cancelReservation(backTrain);

        frontTrain.updateSignalBlocks |= backTrain.updateSignalBlocks;
        recountSignalBlocks(frontTrain, claimed);
        Create.RAILWAYS.removeTrain(backTrain.id);

        PlayerSelection allPlayers = PlayerSelection.all();
        CRPackets.PACKETS.sendTo(allPlayers, new AddTrainEndPacket(frontTrain, backTrain, carriageSpacing, frontTrain.doubleEnded));
        frontTrain.carriages.forEach(carriage -> carriage.forEachPresentEntity(
            cce -> CRPackets.PACKETS.sendTo(allPlayers, new CarriageContraptionEntityUpdatePacket(cce, frontTrain))));

        combineSchedules(frontTrain, backTrain, itemDropPos, itemDropLevel);
        return frontTrain;
    }

    private static void combineSchedules(Train frontTrain, Train backTrain, Vec3 itemDropPos, Level itemDropLevel) {
        if (backTrain.runtime.getSchedule() == null)
            return;
        if (frontTrain.runtime.getSchedule() != null && !frontTrain.runtime.completed) {
            dropSchedule(backTrain, itemDropPos, itemDropLevel);
            return;
        }
        if (frontTrain.runtime.getSchedule() != null)
            dropSchedule(frontTrain, itemDropPos, itemDropLevel);

        moveSchedule(backTrain, frontTrain);
    }

    private static void moveSchedule(Train from, Train to) {
        from.navigation.cancelNavigation();
        ScheduleRuntime runtime = from.runtime;
        runtime.transitInterrupted();
        runtime.train = to;
        to.runtime = runtime;
        to.throttle = from.throttle;
        from.runtime = new ScheduleRuntime(from);
        if (runtime.state == ScheduleRuntime.State.POST_TRANSIT && to.getCurrentStation() == null && waitsForStation(runtime)) {
            runtime.state = ScheduleRuntime.State.PRE_TRANSIT;
            runtime.currentEntry++;
        }
    }

    private static boolean waitsForStation(ScheduleRuntime runtime) {
        if (runtime.currentEntry >= runtime.getSchedule().entries.size())
            return false;
        List<List<ScheduleWaitCondition>> conditions = runtime.getSchedule().entries.get(runtime.currentEntry).conditions;
        for (int i = 0; i < conditions.size(); i++) {
            List<ScheduleWaitCondition> column = conditions.get(i);
            if (column.stream().skip(runtime.conditionProgress.get(i)).noneMatch(TrainUtils::needsStation))
                return false;
        }
        return !conditions.isEmpty();
    }

    private static boolean needsStation(ScheduleWaitCondition condition) {
        return condition instanceof StationPoweredCondition || condition instanceof StationUnloadedCondition
            || condition instanceof StationLoadedCondition;
    }

    private static boolean hasConductor(Train train) {
        return train.hasForwardConductor() || train.hasBackwardConductor();
    }

    private static void dropSchedule(Train train, Vec3 pos, Level level) {
        ItemStack stack = train.runtime.returnSchedule(level.registryAccess());
        Containers.dropItemStack(level, pos.x, pos.y, pos.z, stack);
    }

    public static boolean allCarriagesLoaded(Train train) {
        for (Carriage carriage : train.carriages) {
            if (carriage.anyAvailableEntity() == null)
                return false;
        }
        return true;
    }

    public static void discardTrain(Train train) {
        train.invalid = true;
    }

    private static boolean hasBackwardControls(Carriage[] carriages) {
        return Arrays.stream(carriages).anyMatch(TrainUtils::hasBackwardControls);
    }

    private static boolean hasBackwardControls(List<Carriage> carriages) {
        return carriages.stream().anyMatch(TrainUtils::hasBackwardControls);
    }

    private static boolean hasBackwardControls(Carriage carriage) {
        CarriageContraptionEntity entity = carriage.anyAvailableEntity();
        return entity != null && entity.getContraption() instanceof CarriageContraption carriageContraption
            && carriageContraption.hasBackwardControls();
    }
}
