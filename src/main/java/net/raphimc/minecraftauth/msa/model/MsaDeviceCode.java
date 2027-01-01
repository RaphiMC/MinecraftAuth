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
public class MsaDeviceCode implements Expirable {

    long expireTimeMs;
    long intervalMs;
    String deviceCode;
    String userCode;
    String verificationUri;

    public static MsaDeviceCode fromJson(final JsonObject json) {
        return fromJson(new GsonObject(json));
    }

    public static MsaDeviceCode fromJson(final GsonObject json) {
        return new MsaDeviceCode(
            json.reqLong("expireTimeMs"),
            json.reqLong("intervalMs"),
            json.reqString("deviceCode"),
            json.reqString("userCode"),
            json.reqString("verificationUri")
        );
    }

    public static JsonObject toJson(final MsaDeviceCode deviceCode) {
        final JsonObject json = new JsonObject();
        json.addProperty("_saveVersion", 1);
        json.addProperty("expireTimeMs", deviceCode.expireTimeMs);
        json.addProperty("intervalMs", deviceCode.intervalMs);
        json.addProperty("deviceCode", deviceCode.deviceCode);
        json.addProperty("userCode", deviceCode.userCode);
        json.addProperty("verificationUri", deviceCode.verificationUri);
        return json;
    }

    public String getDirectVerificationUri() {
        return this.verificationUri + "?otc=" + this.userCode;
    }

}
