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
package net.raphimc.minecraftauth.bedrock.responsehandler;

import net.lenni0451.commons.gson.elements.GsonObject;
import net.lenni0451.commons.httpclient.HttpResponse;
import net.raphimc.minecraftauth.bedrock.exception.MinecraftServicesRequestException;
import net.raphimc.minecraftauth.util.http.responsehandler.JsonHttpResponseHandler;

import java.io.IOException;

public interface MinecraftServicesResponseHandler<R> extends JsonHttpResponseHandler<R> {

    @Override
    default void handleError(final HttpResponse response, final GsonObject json) throws IOException {
        MinecraftServicesRequestException rootException = null;
        MinecraftServicesRequestException currentException = null;
        GsonObject errorJson = json;
        do {
            if (errorJson.hasString("namespace") && errorJson.hasString("code") && errorJson.hasString("message")) {
                final MinecraftServicesRequestException exception = new MinecraftServicesRequestException(response, errorJson.getString("namespace"), errorJson.reqString("code"), errorJson.reqString("message"));
                if (rootException == null) {
                    rootException = exception;
                } else {
                    currentException.addSuppressed(exception);
                }
                currentException = exception;
            }
            if (errorJson.hasObject("innerError")) {
                errorJson = errorJson.reqObject("innerError");
            } else {
                errorJson = null;
            }
        } while (errorJson != null);
        if (rootException != null) {
            throw rootException;
        }
    }

}
