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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.minecraftauth.java.JavaAuthManager;
import net.raphimc.minecraftauth.util.Expirable;
import net.raphimc.minecraftauth.util.holder.Holder;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class AuthHealthReport {

    public static final long DEFAULT_WARNING_THRESHOLD_MS = 5L * 60L * 1000L;

    private final AccountPlatform platform;
    private final long generatedAtMs;
    private final boolean hasRefreshableMsa;
    private final boolean sessionReady;
    private final Map<String, TokenStatus> tokens;
    private final TokenStatus soonestExpiring;

    public static AuthHealthReport inspect(final JavaAuthManager manager) {
        return inspect(manager, System.currentTimeMillis(), DEFAULT_WARNING_THRESHOLD_MS);
    }

    public static AuthHealthReport inspect(final JavaAuthManager manager, final long nowMs, final long warningThresholdMs) {
        if (manager == null) {
            throw new IllegalArgumentException("JavaAuthManager cannot be null");
        }
        final Map<String, TokenStatus> statuses = new LinkedHashMap<>();
        addStatus(statuses, "msaToken", manager.getMsaToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xblDeviceToken", manager.getXblDeviceToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xblUserToken", manager.getXblUserToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xblTitleToken", manager.getXblTitleToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "javaXstsToken", manager.getJavaXstsToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xboxLiveXstsToken", manager.getXboxLiveXstsToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xboxUserProfile", manager.getXboxUserProfile(), nowMs, warningThresholdMs);
        addStatus(statuses, "minecraftToken", manager.getMinecraftToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "minecraftEntitlements", manager.getMinecraftEntitlements(), nowMs, warningThresholdMs);
        addStatus(statuses, "minecraftProfile", manager.getMinecraftProfile(), nowMs, warningThresholdMs);
        addStatus(statuses, "minecraftPlayerCertificates", manager.getMinecraftPlayerCertificates(), nowMs, warningThresholdMs);

        final boolean hasRefreshableMsa = manager.getMsaToken().hasValue() && manager.getMsaToken().getCached().getRefreshToken() != null;
        final TokenStatus mcTokenStatus = statuses.get("minecraftToken");
        final boolean sessionReady = mcTokenStatus != null && mcTokenStatus.isUsable();
        return new AuthHealthReport(AccountPlatform.JAVA, nowMs, hasRefreshableMsa, sessionReady, statuses, findSoonestExpiring(statuses));
    }

    public static AuthHealthReport inspect(final BedrockAuthManager manager) {
        return inspect(manager, System.currentTimeMillis(), DEFAULT_WARNING_THRESHOLD_MS);
    }

    public static AuthHealthReport inspect(final BedrockAuthManager manager, final long nowMs, final long warningThresholdMs) {
        if (manager == null) {
            throw new IllegalArgumentException("BedrockAuthManager cannot be null");
        }
        final Map<String, TokenStatus> statuses = new LinkedHashMap<>();
        addStatus(statuses, "msaToken", manager.getMsaToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xblDeviceToken", manager.getXblDeviceToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xblUserToken", manager.getXblUserToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xblTitleToken", manager.getXblTitleToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "bedrockXstsToken", manager.getBedrockXstsToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "playFabXstsToken", manager.getPlayFabXstsToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "realmsXstsToken", manager.getRealmsXstsToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xboxLiveXstsToken", manager.getXboxLiveXstsToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "xboxUserProfile", manager.getXboxUserProfile(), nowMs, warningThresholdMs);
        addStatus(statuses, "playFabToken", manager.getPlayFabToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "playFabMasterToken", manager.getPlayFabMasterToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "minecraftSession", manager.getMinecraftSession(), nowMs, warningThresholdMs);
        addStatus(statuses, "minecraftMultiplayerToken", manager.getMinecraftMultiplayerToken(), nowMs, warningThresholdMs);
        addStatus(statuses, "minecraftCertificateChain", manager.getMinecraftCertificateChain(), nowMs, warningThresholdMs);

        final boolean hasRefreshableMsa = manager.getMsaToken().hasValue() && manager.getMsaToken().getCached().getRefreshToken() != null;
        final TokenStatus certChainStatus = statuses.get("minecraftCertificateChain");
        final boolean sessionReady = certChainStatus != null && certChainStatus.isUsable();
        return new AuthHealthReport(AccountPlatform.BEDROCK, nowMs, hasRefreshableMsa, sessionReady, statuses, findSoonestExpiring(statuses));
    }

    private static void addStatus(final Map<String, TokenStatus> target, final String name, final Holder<? extends Expirable> holder, final long nowMs, final long warningThresholdMs) {
        target.put(name, TokenStatus.inspect(name, holder, nowMs, warningThresholdMs));
    }

    private static TokenStatus findSoonestExpiring(final Map<String, TokenStatus> statuses) {
        TokenStatus soonest = null;
        for (final TokenStatus status : statuses.values()) {
            if (!status.isPresent() || status.getExpireTimeMs() == Long.MAX_VALUE) {
                continue;
            }
            if (soonest == null || status.getExpireTimeMs() < soonest.getExpireTimeMs()) {
                soonest = status;
            }
        }
        return soonest;
    }

    private AuthHealthReport(final AccountPlatform platform, final long generatedAtMs, final boolean hasRefreshableMsa, final boolean sessionReady, final Map<String, TokenStatus> tokens, final TokenStatus soonestExpiring) {
        this.platform = platform;
        this.generatedAtMs = generatedAtMs;
        this.hasRefreshableMsa = hasRefreshableMsa;
        this.sessionReady = sessionReady;
        this.tokens = Collections.unmodifiableMap(tokens);
        this.soonestExpiring = soonestExpiring;
    }

    public AccountPlatform getPlatform() {
        return this.platform;
    }

    public long getGeneratedAtMs() {
        return this.generatedAtMs;
    }

    public boolean isHasRefreshableMsa() {
        return this.hasRefreshableMsa;
    }

    public boolean isSessionReady() {
        return this.sessionReady;
    }

    public Map<String, TokenStatus> getTokens() {
        return this.tokens;
    }

    public TokenStatus getSoonestExpiring() {
        return this.soonestExpiring;
    }

    public boolean needsRefresh() {
        for (final TokenStatus status : this.tokens.values()) {
            if (status.getState() == TokenStatus.State.EXPIRED || status.getState() == TokenStatus.State.EXPIRING_SOON) {
                return true;
            }
        }
        return !this.sessionReady;
    }

    public JsonObject toJson() {
        final JsonObject json = new JsonObject();
        json.addProperty("platform", this.platform.name());
        json.addProperty("generatedAtMs", this.generatedAtMs);
        json.addProperty("hasRefreshableMsa", this.hasRefreshableMsa);
        json.addProperty("sessionReady", this.sessionReady);
        json.addProperty("needsRefresh", this.needsRefresh());
        if (this.soonestExpiring != null) {
            json.add("soonestExpiring", this.soonestExpiring.toJson());
        }
        final JsonArray tokenArray = new JsonArray();
        for (final TokenStatus status : this.tokens.values()) {
            tokenArray.add(status.toJson());
        }
        json.add("tokens", tokenArray);
        return json;
    }

}
