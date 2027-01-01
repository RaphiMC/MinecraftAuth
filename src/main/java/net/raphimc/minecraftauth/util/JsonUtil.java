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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.lenni0451.commons.gson.elements.GsonArray;
import net.lenni0451.commons.gson.elements.GsonElement;
import net.lenni0451.commons.gson.elements.GsonObject;

import java.security.KeyPair;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class JsonUtil {

    private JsonUtil() {
    }

    public static JsonArray encodeSet(final Set<String> set) {
        final JsonArray json = new JsonArray();
        for (String item : set) {
            json.add(item);
        }
        return json;
    }

    public static Set<String> decodeSet(final GsonArray json) {
        final Set<String> set = new HashSet<>(json.size());
        for (GsonElement element : json) {
            set.add(element.asString());
        }
        return Collections.unmodifiableSet(set);
    }

    public static JsonObject encodeMap(final Map<String, String> map) {
        final JsonObject json = new JsonObject();
        for (Map.Entry<String, String> entry : map.entrySet()) {
            json.addProperty(entry.getKey(), entry.getValue());
        }
        return json;
    }

    public static Map<String, String> decodeMap(final GsonObject json) {
        final Map<String, String> map = new HashMap<>(json.size());
        for (Map.Entry<String, GsonElement> entry : json.entrySet()) {
            map.put(entry.getKey(), entry.getValue().asString());
        }
        return Collections.unmodifiableMap(map);
    }

    public static JsonObject encodeKeyPair(final KeyPair keyPair) {
        if (keyPair.getPublic() == null || keyPair.getPrivate() == null) {
            throw new IllegalArgumentException("KeyPair must contain both public and private key");
        }
        if (!keyPair.getPublic().getAlgorithm().equals(keyPair.getPrivate().getAlgorithm())) {
            throw new IllegalArgumentException("Public and private key must use the same algorithm");
        }

        final JsonObject json = new JsonObject();
        json.addProperty("algorithm", keyPair.getPublic().getAlgorithm());
        json.addProperty("publicKey", Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()));
        json.addProperty("privateKey", Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded()));
        return json;
    }

    public static KeyPair decodeKeyPair(final GsonObject json) {
        final String algorithm = json.reqString("algorithm");
        switch (algorithm) {
            case "RSA":
                return new KeyPair(CryptUtil.rsaPublicKeyFromBase64(json.reqString("publicKey")), CryptUtil.rsaPrivateKeyFromBase64(json.reqString("privateKey")));
            case "EC":
                return new KeyPair(CryptUtil.ecPublicKeyFromBase64(json.reqString("publicKey")), CryptUtil.ecPrivateKeyFromBase64(json.reqString("privateKey")));
            default:
                throw new IllegalArgumentException("Unsupported key algorithm: " + algorithm);
        }
    }

}
