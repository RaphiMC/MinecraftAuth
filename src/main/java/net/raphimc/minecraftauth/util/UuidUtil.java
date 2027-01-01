/*
 * This file is part of MinecraftAuth - https://github.com/RaphiMC/MinecraftAuth
 * Copyright (C) 2022-2027 RK_01/RaphiMC and contributors
 *
 * SPDX-License-Identifier: LGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package net.raphimc.minecraftauth.util;

import java.util.UUID;

public final class UuidUtil {

    private static final String UNDASHED_UUID_REGEX = "(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)";
    private static final String DASHED_UUID_REGEX = "(\\p{XDigit}{8})-(\\p{XDigit}{4})-(\\p{XDigit}{4})-(\\p{XDigit}{4})-(\\p{XDigit}+)";

    private UuidUtil() {
    }

    public static UUID fromUndashedString(final String s) {
        if (s != null) {
            return UUID.fromString(s.replaceFirst(UNDASHED_UUID_REGEX, "$1-$2-$3-$4-$5"));
        } else {
            return null;
        }
    }

    public static String toUndashedString(final UUID uuid) {
        if (uuid != null) {
            return uuid.toString().replace("-", "");
        } else {
            return null;
        }
    }

    public static boolean isUndashedUuid(final String s) {
        return s.matches(UNDASHED_UUID_REGEX);
    }

    public static boolean isDashedUuid(final String s) {
        return s.matches(DASHED_UUID_REGEX);
    }

}
