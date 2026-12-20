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

import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.minecraftauth.java.JavaAuthManager;
import net.raphimc.minecraftauth.java.model.MinecraftProfile;
import net.raphimc.minecraftauth.xbl.model.XblUserProfile;

public final class AccountEntry {

    private final String id;
    private final AccountPlatform platform;
    private final String label;
    private final JavaAuthManager javaAuthManager;
    private final BedrockAuthManager bedrockAuthManager;
    private final long addedAtMs;

    public AccountEntry(final String id, final String label, final JavaAuthManager javaAuthManager, final long addedAtMs) {
        this.id = id;
        this.platform = AccountPlatform.JAVA;
        this.label = label;
        this.javaAuthManager = javaAuthManager;
        this.bedrockAuthManager = null;
        this.addedAtMs = addedAtMs;
    }

    public AccountEntry(final String id, final String label, final BedrockAuthManager bedrockAuthManager, final long addedAtMs) {
        this.id = id;
        this.platform = AccountPlatform.BEDROCK;
        this.label = label;
        this.javaAuthManager = null;
        this.bedrockAuthManager = bedrockAuthManager;
        this.addedAtMs = addedAtMs;
    }

    public String getId() {
        return this.id;
    }

    public AccountPlatform getPlatform() {
        return this.platform;
    }

    public String getLabel() {
        return this.label;
    }

    public JavaAuthManager getJavaAuthManager() {
        return this.javaAuthManager;
    }

    public BedrockAuthManager getBedrockAuthManager() {
        return this.bedrockAuthManager;
    }

    public long getAddedAtMs() {
        return this.addedAtMs;
    }

    public String resolveDisplayName() {
        if (this.platform == AccountPlatform.JAVA && this.javaAuthManager != null) {
            final MinecraftProfile profile = this.javaAuthManager.getMinecraftProfile().getCached();
            if (profile != null && profile.getName() != null) {
                return profile.getName();
            }
            final XblUserProfile xblProfile = this.javaAuthManager.getXboxUserProfile().getCached();
            if (xblProfile != null && xblProfile.getSettings() != null && xblProfile.getSettings().get("Gamertag") != null) {
                return xblProfile.getSettings().get("Gamertag");
            }
        } else if (this.platform == AccountPlatform.BEDROCK && this.bedrockAuthManager != null) {
            final XblUserProfile xblProfile = this.bedrockAuthManager.getXboxUserProfile().getCached();
            if (xblProfile != null && xblProfile.getSettings() != null && xblProfile.getSettings().get("Gamertag") != null) {
                return xblProfile.getSettings().get("Gamertag");
            }
        }
        return this.label != null && !this.label.isEmpty() ? this.label : this.id;
    }

}
