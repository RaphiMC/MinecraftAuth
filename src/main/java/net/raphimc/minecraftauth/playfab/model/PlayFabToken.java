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
package net.raphimc.minecraftauth.playfab.model;

import com.google.gson.JsonObject;
import lombok.Value;
import net.lenni0451.commons.gson.elements.GsonObject;
import net.raphimc.minecraftauth.util.Expirable;

@Value
public class PlayFabToken implements Expirable {

    PlayFabEntityToken entityToken;
    String playFabId;
    String sessionTicket;

    public static PlayFabToken fromJson(final JsonObject json) {
        return fromJson(new GsonObject(json));
    }

    public static PlayFabToken fromJson(final GsonObject json) {
        if (json.reqInt("_saveVersion") == 1) {
            final PlayFabEntityToken entityToken = new PlayFabEntityToken(
                json.reqLong("expireTimeMs"),
                json.reqString("entityToken"),
                json.reqString("entityId"),
                "title_player_account"
            );
            return new PlayFabToken(
                entityToken,
                json.reqString("playFabId"),
                json.reqString("sessionTicket")
            );
        }

        return new PlayFabToken(
            PlayFabEntityToken.fromJson(json.getObject("entityToken")),
            json.reqString("playFabId"),
            json.reqString("sessionTicket")
        );
    }

    public static JsonObject toJson(final PlayFabToken token) {
        final JsonObject json = new JsonObject();
        json.addProperty("_saveVersion", 2);
        json.add("entityToken", PlayFabEntityToken.toJson(token.entityToken));
        json.addProperty("playFabId", token.playFabId);
        json.addProperty("sessionTicket", token.sessionTicket);
        return json;
    }

    @Override
    public long getExpireTimeMs() {
        return this.entityToken.getExpireTimeMs();
    }

    @Deprecated
    public String getEntityId() {
        return this.entityToken.getEntityId();
    }

}
