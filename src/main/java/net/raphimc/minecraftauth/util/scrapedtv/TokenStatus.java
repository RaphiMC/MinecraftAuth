/*
 * This file is part of MinecraftAuth - https://github.com/RaphiMC/MinecraftAuth
 * Copyright (C) 2022-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.raphimc.minecraftauth.util.scrapedtv;

import com.google.gson.JsonObject;
import net.raphimc.minecraftauth.util.Expirable;
import net.raphimc.minecraftauth.util.holder.Holder;

public final class TokenStatus {

    private final String name;
    private final State state;
    private final long expireTimeMs;
    private final long remainingMs;

    public static TokenStatus inspect(final String name, final Holder<? extends Expirable> holder, final long nowMs, final long warningThresholdMs) {
        if (holder == null || !holder.hasValue()) {
            return new TokenStatus(name, State.MISSING, -1L, 0L);
        }
        final Expirable value = holder.getCached();
        final long expireTimeMs = value.getExpireTimeMs();
        if (expireTimeMs == Long.MAX_VALUE) {
            return new TokenStatus(name, State.PERPETUAL, Long.MAX_VALUE, Long.MAX_VALUE);
        }
        final long remainingMs = expireTimeMs - nowMs;
        final State state;
        if (remainingMs <= 0L) {
            state = State.EXPIRED;
        } else if (remainingMs <= warningThresholdMs) {
            state = State.EXPIRING_SOON;
        } else {
            state = State.VALID;
        }
        return new TokenStatus(name, state, expireTimeMs, Math.max(0L, remainingMs));
    }

    private TokenStatus(final String name, final State state, final long expireTimeMs, final long remainingMs) {
        this.name = name;
        this.state = state;
        this.expireTimeMs = expireTimeMs;
        this.remainingMs = remainingMs;
    }

    public String getName() {
        return this.name;
    }

    public State getState() {
        return this.state;
    }

    public long getExpireTimeMs() {
        return this.expireTimeMs;
    }

    public long getRemainingMs() {
        return this.remainingMs;
    }

    public boolean isPresent() {
        return this.state != State.MISSING;
    }

    public boolean isUsable() {
        return this.state == State.VALID || this.state == State.EXPIRING_SOON || this.state == State.PERPETUAL;
    }

    public JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("name", this.name);
        json.addProperty("state", this.state.name());
        json.addProperty("expireTimeMs", this.expireTimeMs);
        json.addProperty("remainingMs", this.remainingMs);
        return json;
    }

    public enum State {
        MISSING,
        EXPIRED,
        EXPIRING_SOON,
        VALID,
        PERPETUAL
    }

}
