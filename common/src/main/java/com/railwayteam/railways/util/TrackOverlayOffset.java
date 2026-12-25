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

package com.railwayteam.railways.util;

import com.zurrtum.create.content.trains.signal.TrackEdgePoint;
import com.zurrtum.create.content.trains.track.TrackTargetingBehaviour;
import net.minecraft.util.Util;

public class TrackOverlayOffset {
    private static final long REFRESH_MILLIS = 500;
    private static final long UNPLACED_REFRESH_MILLIS = 50;

    private boolean offsetToSide;
    private long nextRefresh = Long.MIN_VALUE;

    public boolean get(TrackTargetingBehaviour<? extends TrackEdgePoint> target) {
        long now = Util.getMillis();
        if (now >= nextRefresh) {
            offsetToSide = CustomTrackOverlayRendering.overlayWillOverlap(target);
            nextRefresh = now + (target.getEdgePoint() == null ? UNPLACED_REFRESH_MILLIS : REFRESH_MILLIS);
        }
        return offsetToSide;
    }
}
