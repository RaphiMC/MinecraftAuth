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
package net.raphimc.minecraftauth.bedrock.model;

import com.google.gson.JsonObject;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import lombok.Value;
import net.lenni0451.commons.gson.elements.GsonObject;
import net.raphimc.minecraftauth.util.Expirable;
import net.raphimc.minecraftauth.util.jwt.Jwt;

@Value
public class MinecraftSession implements Expirable {

    long expireTimeMs;
    String authorizationHeader;

    @Getter(lazy = true)
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    Jwt parsedToken = Jwt.parse(this.authorizationHeader.split(" ", 2)[1]);

    public static MinecraftSession fromJson(final JsonObject json) {
        return fromJson(new GsonObject(json));
    }

    public static MinecraftSession fromJson(final GsonObject json) {
        return new MinecraftSession(
            json.reqLong("expireTimeMs"),
            json.reqString("authorizationHeader")
        );
    }

    public static JsonObject toJson(final MinecraftSession session) {
        final JsonObject json = new JsonObject();
        json.addProperty("_saveVersion", 1);
        json.addProperty("expireTimeMs", session.expireTimeMs);
        json.addProperty("authorizationHeader", session.authorizationHeader);
        return json;
    }

}
