/*
 * Steam 'n' Rails
 * Copyright (c) 2026 The Railways Team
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

package com.railwayteam.railways.content.custom_tracks.casing;

import java.util.function.BooleanSupplier;

public final class TrackSnowWeather {
    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);

    private TrackSnowWeather() {
    }

    public static boolean isActive() {
        return ACTIVE.get();
    }

    public static boolean during(BooleanSupplier check) {
        boolean previous = ACTIVE.get();
        ACTIVE.set(true);
        try {
            return check.getAsBoolean();
        } finally {
            ACTIVE.set(previous);
        }
    }
}
