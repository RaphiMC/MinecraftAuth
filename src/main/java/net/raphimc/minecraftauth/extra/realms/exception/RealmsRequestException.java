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
package net.raphimc.minecraftauth.extra.realms.exception;

import lombok.Getter;
import net.lenni0451.commons.httpclient.HttpResponse;
import net.raphimc.minecraftauth.util.http.exception.ApiHttpRequestException;

@Getter
public class RealmsRequestException extends ApiHttpRequestException {

    public static final int ERROR_TOS_NOT_ACCEPTED = 6002; // Java Edition
    public static final int ERROR_TIMELINE_OPT_IN_REQUIRED = 6015; // Bedrock Edition

    private final int errorCode;

    public RealmsRequestException(final HttpResponse response, final int errorCode, final String errorMessage) {
        super(response, String.valueOf(errorCode), errorMessage);
        this.errorCode = errorCode;
    }

}
