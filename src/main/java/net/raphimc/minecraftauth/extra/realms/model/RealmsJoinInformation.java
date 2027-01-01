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
package net.raphimc.minecraftauth.extra.realms.model;

import com.google.gson.JsonObject;
import lombok.Value;
import net.lenni0451.commons.gson.elements.GsonObject;
import org.jetbrains.annotations.ApiStatus;

@Value
public class RealmsJoinInformation {

    public static final String PROTOCOL_DEFAULT = "DEFAULT"; // Java and Bedrock
    public static final String PROTOCOL_NETHERNET = "NETHERNET"; // Bedrock only
    public static final String PROTOCOL_NETHERNET_JSONRPC = "NETHERNET_JSONRPC"; // Bedrock only

    String address;
    String networkProtocol;
    JsonObject rawResponse;

    @ApiStatus.Internal
    public static RealmsJoinInformation fromApiJson(final GsonObject json) {
        return new RealmsJoinInformation(
            json.reqString("address"),
            json.getString("networkProtocol", "DEFAULT"),
            json.getJsonObject()
        );
    }

}
