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

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.lenni0451.commons.gson.GsonParser;
import net.lenni0451.commons.gson.elements.GsonArray;
import net.lenni0451.commons.gson.elements.GsonObject;
import net.lenni0451.commons.httpclient.HttpClient;
import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.minecraftauth.java.JavaAuthManager;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public final class MultiAccountRegistry {

    private static final int REGISTRY_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();
    private final Map<String, AccountEntry> accounts = new LinkedHashMap<>();
    private String activeJavaAccountId;
    private String activeBedrockAccountId;

    public static MultiAccountRegistry fromJson(final HttpClient httpClient, final String bedrockGameVersion, final JsonObject jsonObject) {
        if (httpClient == null) {
            throw new IllegalArgumentException("HttpClient cannot be null");
        }
        final GsonObject root = new GsonObject(jsonObject);
        final int version = root.reqInt("_registryVersion");
        if (version != REGISTRY_VERSION) {
            throw new IllegalArgumentException("Unsupported registry version: " + version);
        }

        final MultiAccountRegistry registry = new MultiAccountRegistry();
        final JsonArray accountsArray = root.optArray("accounts").map(GsonArray::getJsonArray).orElseGet(JsonArray::new);
        for (final JsonElement element : accountsArray) {
            final GsonObject entryJson = new GsonObject(element.getAsJsonObject());
            final String id = entryJson.reqString("id");
            final AccountPlatform platform = AccountPlatform.valueOf(entryJson.reqString("platform"));
            final String label = entryJson.getString("label", "");
            final long addedAtMs = entryJson.getLong("addedAtMs", System.currentTimeMillis());
            final JsonObject managerJson = entryJson.reqObject("manager").getJsonObject();

            if (platform == AccountPlatform.JAVA) {
                final JavaAuthManager javaManager = JavaAuthManager.fromJson(httpClient, managerJson);
                registry.accounts.put(id, new AccountEntry(id, label, javaManager, addedAtMs));
            } else {
                if (bedrockGameVersion == null || bedrockGameVersion.isEmpty()) {
                    throw new IllegalArgumentException("Bedrock gameVersion is required when loading Bedrock accounts");
                }
                final BedrockAuthManager bedrockManager = BedrockAuthManager.fromJson(httpClient, bedrockGameVersion, managerJson);
                registry.accounts.put(id, new AccountEntry(id, label, bedrockManager, addedAtMs));
            }
        }

        final String activeJava = root.getString("activeJavaAccountId", null);
        if (activeJava != null && registry.accounts.containsKey(activeJava)) {
            registry.activeJavaAccountId = activeJava;
        }
        final String activeBedrock = root.getString("activeBedrockAccountId", null);
        if (activeBedrock != null && registry.accounts.containsKey(activeBedrock)) {
            registry.activeBedrockAccountId = activeBedrock;
        }

        return registry;
    }

    public static JsonObject toJson(final MultiAccountRegistry registry) {
        registry.lock.readLock().lock();
        try {
            final JsonObject root = new JsonObject();
            root.addProperty("_registryVersion", REGISTRY_VERSION);
            if (registry.activeJavaAccountId != null) {
                root.addProperty("activeJavaAccountId", registry.activeJavaAccountId);
            }
            if (registry.activeBedrockAccountId != null) {
                root.addProperty("activeBedrockAccountId", registry.activeBedrockAccountId);
            }

            final JsonArray accountsArray = new JsonArray();
            for (final AccountEntry entry : registry.accounts.values()) {
                final JsonObject item = new JsonObject();
                item.addProperty("id", entry.getId());
                item.addProperty("platform", entry.getPlatform().name());
                item.addProperty("label", entry.getLabel() != null ? entry.getLabel() : "");
                item.addProperty("addedAtMs", entry.getAddedAtMs());
                if (entry.getPlatform() == AccountPlatform.JAVA) {
                    item.add("manager", JavaAuthManager.toJson(entry.getJavaAuthManager()));
                } else {
                    item.add("manager", BedrockAuthManager.toJson(entry.getBedrockAuthManager()));
                }
                accountsArray.add(item);
            }
            root.add("accounts", accountsArray);
            return root;
        } finally {
            registry.lock.readLock().unlock();
        }
    }

    public static MultiAccountRegistry loadPlain(final Path file, final HttpClient httpClient, final String bedrockGameVersion) throws IOException {
        final String content = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        return fromJson(httpClient, bedrockGameVersion, GsonParser.parse(content).asObject().getJsonObject());
    }

    public static MultiAccountRegistry loadEncrypted(final Path file, final char[] passphrase, final EncryptedAuthStore store, final HttpClient httpClient, final String bedrockGameVersion) throws IOException {
        final JsonObject plainJson = store.loadEncryptedJson(file, passphrase);
        return fromJson(httpClient, bedrockGameVersion, plainJson);
    }

    public void savePlain(final Path file) throws IOException {
        final Path parent = file.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.write(file, GSON.toJson(toJson(this)).getBytes(StandardCharsets.UTF_8));
    }

    public void saveEncrypted(final Path file, final char[] passphrase, final EncryptedAuthStore store) throws IOException {
        store.saveEncryptedJson(file, passphrase, toJson(this));
    }

    public AccountEntry addJavaAccount(final String id, final String label, final JavaAuthManager authManager) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Account id cannot be null or empty");
        }
        if (authManager == null) {
            throw new IllegalArgumentException("JavaAuthManager cannot be null");
        }
        this.lock.writeLock().lock();
        try {
            final AccountEntry entry = new AccountEntry(id, label != null ? label : "", authManager, System.currentTimeMillis());
            this.accounts.put(id, entry);
            if (this.activeJavaAccountId == null) {
                this.activeJavaAccountId = id;
            }
            return entry;
        } finally {
            this.lock.writeLock().unlock();
        }
    }

    public AccountEntry addBedrockAccount(final String id, final String label, final BedrockAuthManager authManager) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Account id cannot be null or empty");
        }
        if (authManager == null) {
            throw new IllegalArgumentException("BedrockAuthManager cannot be null");
        }
        this.lock.writeLock().lock();
        try {
            final AccountEntry entry = new AccountEntry(id, label != null ? label : "", authManager, System.currentTimeMillis());
            this.accounts.put(id, entry);
            if (this.activeBedrockAccountId == null) {
                this.activeBedrockAccountId = id;
            }
            return entry;
        } finally {
            this.lock.writeLock().unlock();
        }
    }

    public boolean removeAccount(final String id) {
        this.lock.writeLock().lock();
        try {
            final AccountEntry removed = this.accounts.remove(id);
            if (removed == null) {
                return false;
            }
            if (id.equals(this.activeJavaAccountId)) {
                this.activeJavaAccountId = this.findFirstIdForPlatform(AccountPlatform.JAVA);
            }
            if (id.equals(this.activeBedrockAccountId)) {
                this.activeBedrockAccountId = this.findFirstIdForPlatform(AccountPlatform.BEDROCK);
            }
            return true;
        } finally {
            this.lock.writeLock().unlock();
        }
    }

    public boolean setActiveJavaAccount(final String id) {
        this.lock.writeLock().lock();
        try {
            final AccountEntry entry = this.accounts.get(id);
            if (entry == null || entry.getPlatform() != AccountPlatform.JAVA) {
                return false;
            }
            this.activeJavaAccountId = id;
            return true;
        } finally {
            this.lock.writeLock().unlock();
        }
    }

    public boolean setActiveBedrockAccount(final String id) {
        this.lock.writeLock().lock();
        try {
            final AccountEntry entry = this.accounts.get(id);
            if (entry == null || entry.getPlatform() != AccountPlatform.BEDROCK) {
                return false;
            }
            this.activeBedrockAccountId = id;
            return true;
        } finally {
            this.lock.writeLock().unlock();
        }
    }

    public Optional<AccountEntry> getActiveJava() {
        this.lock.readLock().lock();
        try {
            return Optional.ofNullable(this.activeJavaAccountId).map(this.accounts::get);
        } finally {
            this.lock.readLock().unlock();
        }
    }

    public Optional<AccountEntry> getActiveBedrock() {
        this.lock.readLock().lock();
        try {
            return Optional.ofNullable(this.activeBedrockAccountId).map(this.accounts::get);
        } finally {
            this.lock.readLock().unlock();
        }
    }

    public Optional<AccountEntry> getAccount(final String id) {
        this.lock.readLock().lock();
        try {
            return Optional.ofNullable(this.accounts.get(id));
        } finally {
            this.lock.readLock().unlock();
        }
    }

    public Optional<AccountEntry> rotateJava(final boolean skipExpiredMsaWithoutRefresh) {
        this.lock.writeLock().lock();
        try {
            final List<AccountEntry> javaEntries = this.getAccountsByPlatformUnlocked(AccountPlatform.JAVA);
            if (javaEntries.isEmpty()) {
                return Optional.empty();
            }
            final int startIndex = this.findIndex(javaEntries, this.activeJavaAccountId);
            for (int offset = 1; offset <= javaEntries.size(); offset++) {
                final AccountEntry candidate = javaEntries.get((startIndex + offset) % javaEntries.size());
                if (skipExpiredMsaWithoutRefresh && !canSustainSession(candidate.getJavaAuthManager())) {
                    continue;
                }
                this.activeJavaAccountId = candidate.getId();
                return Optional.of(candidate);
            }
            return Optional.empty();
        } finally {
            this.lock.writeLock().unlock();
        }
    }

    public Optional<AccountEntry> rotateBedrock(final boolean skipExpiredMsaWithoutRefresh) {
        this.lock.writeLock().lock();
        try {
            final List<AccountEntry> bedrockEntries = this.getAccountsByPlatformUnlocked(AccountPlatform.BEDROCK);
            if (bedrockEntries.isEmpty()) {
                return Optional.empty();
            }
            final int startIndex = this.findIndex(bedrockEntries, this.activeBedrockAccountId);
            for (int offset = 1; offset <= bedrockEntries.size(); offset++) {
                final AccountEntry candidate = bedrockEntries.get((startIndex + offset) % bedrockEntries.size());
                if (skipExpiredMsaWithoutRefresh && !canSustainSession(candidate.getBedrockAuthManager())) {
                    continue;
                }
                this.activeBedrockAccountId = candidate.getId();
                return Optional.of(candidate);
            }
            return Optional.empty();
        } finally {
            this.lock.writeLock().unlock();
        }
    }

    public List<AccountEntry> findByDisplayName(final String query) {
        final String normalized = query == null ? "" : query.toLowerCase();
        this.lock.readLock().lock();
        try {
            final List<AccountEntry> matches = new ArrayList<>();
            for (final AccountEntry entry : this.accounts.values()) {
                if (entry.resolveDisplayName().toLowerCase().contains(normalized) || entry.getId().toLowerCase().contains(normalized)) {
                    matches.add(entry);
                }
            }
            return matches;
        } finally {
            this.lock.readLock().unlock();
        }
    }

    public List<AccountEntry> getAccounts() {
        this.lock.readLock().lock();
        try {
            return new ArrayList<>(this.accounts.values());
        } finally {
            this.lock.readLock().unlock();
        }
    }

    public List<AccountEntry> getJavaAccounts() {
        this.lock.readLock().lock();
        try {
            return this.getAccountsByPlatformUnlocked(AccountPlatform.JAVA);
        } finally {
            this.lock.readLock().unlock();
        }
    }

    public List<AccountEntry> getBedrockAccounts() {
        this.lock.readLock().lock();
        try {
            return this.getAccountsByPlatformUnlocked(AccountPlatform.BEDROCK);
        } finally {
            this.lock.readLock().unlock();
        }
    }

    public Map<String, Throwable> refreshAll(final boolean force) {
        final List<AccountEntry> snapshot = this.getAccounts();
        final Map<String, Throwable> errors = new LinkedHashMap<>();
        for (final AccountEntry entry : snapshot) {
            try {
                if (entry.getPlatform() == AccountPlatform.JAVA) {
                    if (force) {
                        entry.getJavaAuthManager().getMinecraftToken().refresh();
                    } else {
                        entry.getJavaAuthManager().getMinecraftToken().getUpToDate();
                    }
                } else {
                    if (force) {
                        entry.getBedrockAuthManager().getMinecraftSession().refresh();
                    } else {
                        entry.getBedrockAuthManager().getMinecraftSession().getUpToDate();
                    }
                }
            } catch (final Throwable t) {
                errors.put(entry.getId(), t);
            }
        }
        return errors;
    }

    public CompletableFuture<Map<String, Throwable>> refreshAllAsync(final boolean force) {
        return CompletableFuture.supplyAsync(() -> this.refreshAll(force));
    }

    public int size() {
        this.lock.readLock().lock();
        try {
            return this.accounts.size();
        } finally {
            this.lock.readLock().unlock();
        }
    }

    public void clear() {
        this.lock.writeLock().lock();
        try {
            this.accounts.clear();
            this.activeJavaAccountId = null;
            this.activeBedrockAccountId = null;
        } finally {
            this.lock.writeLock().unlock();
        }
    }

    private List<AccountEntry> getAccountsByPlatformUnlocked(final AccountPlatform platform) {
        final List<AccountEntry> list = new ArrayList<>();
        for (final AccountEntry entry : this.accounts.values()) {
            if (entry.getPlatform() == platform) {
                list.add(entry);
            }
        }
        return list;
    }

    private String findFirstIdForPlatform(final AccountPlatform platform) {
        for (final AccountEntry entry : this.accounts.values()) {
            if (entry.getPlatform() == platform) {
                return entry.getId();
            }
        }
        return null;
    }

    private int findIndex(final List<AccountEntry> list, final String id) {
        if (id == null) {
            return -1;
        }
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean canSustainSession(final JavaAuthManager manager) {
        return !manager.getMsaToken().isExpired() || (manager.getMsaToken().hasValue() && manager.getMsaToken().getCached().getRefreshToken() != null);
    }

    private static boolean canSustainSession(final BedrockAuthManager manager) {
        return !manager.getMsaToken().isExpired() || (manager.getMsaToken().hasValue() && manager.getMsaToken().getCached().getRefreshToken() != null);
    }

}
