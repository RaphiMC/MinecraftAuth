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
package net.raphimc.minecraftauth.msa.model;

import com.google.gson.JsonObject;
import lombok.Value;
import net.lenni0451.commons.gson.elements.GsonObject;
import net.raphimc.minecraftauth.util.Expirable;

@Value
public class MsaToken implements Expirable {

    long expireTimeMs;
    String accessToken;
    String refreshToken;

    public static MsaToken fromJson(final JsonObject json) {
        return fromJson(new GsonObject(json));
    }

    public static MsaToken fromJson(final GsonObject json) {
        return new MsaToken(
            json.reqLong("expireTimeMs"),
            json.reqString("accessToken"),
            json.getString("refreshToken", null)
        );
    }

    public static JsonObject toJson(final MsaToken token) {
        final JsonObject json = new JsonObject();
        json.addProperty("_saveVersion", 1);
        json.addProperty("expireTimeMs", token.expireTimeMs);
        json.addProperty("accessToken", token.accessToken);
        json.addProperty("refreshToken", token.refreshToken);
        return json;
    }

}
