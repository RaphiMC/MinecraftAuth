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
import net.raphimc.minecraftauth.util.Expirable;
import net.raphimc.minecraftauth.util.holder.Holder;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

public final class PreemptiveTokenRefresher implements AutoCloseable {

    private final long checkIntervalMs;
    private final long refreshLeadTimeMs;
    private final ScheduledExecutorService executor;
    private final Map<String, TrackedAccount> trackedAccounts = new ConcurrentHashMap<>();
    private final List<Consumer<RefreshEvent>> listeners = new CopyOnWriteArrayList<>();
    private final AtomicBoolean paused = new AtomicBoolean(false);
    private final AtomicBoolean started = new AtomicBoolean(false);
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final AtomicInteger successCount = new AtomicInteger(0);
    private final AtomicInteger failureCount = new AtomicInteger(0);
    private final AtomicLong lastRunTimestampMs = new AtomicLong(0L);

    public PreemptiveTokenRefresher(final long checkIntervalMs, final long refreshLeadTimeMs) {
        if (checkIntervalMs < 100L) {
            throw new IllegalArgumentException("Check interval must be at least 100ms");
        }
        if (refreshLeadTimeMs < 0L) {
            throw new IllegalArgumentException("Refresh lead time cannot be negative");
        }
        this.checkIntervalMs = checkIntervalMs;
        this.refreshLeadTimeMs = refreshLeadTimeMs;
        this.executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "MinecraftAuth-PreemptiveRefresher");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void registerJava(final String id, final JavaAuthManager manager) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Account id cannot be null or empty");
        }
        if (manager == null) {
            throw new IllegalArgumentException("JavaAuthManager cannot be null");
        }
        this.trackedAccounts.put(id, new TrackedAccount(id, AccountPlatform.JAVA, manager, null));
    }

    public void registerBedrock(final String id, final BedrockAuthManager manager) {
        if (id == null || id.isEmpty()) {
            throw new IllegalArgumentException("Account id cannot be null or empty");
        }
        if (manager == null) {
            throw new IllegalArgumentException("BedrockAuthManager cannot be null");
        }
        this.trackedAccounts.put(id, new TrackedAccount(id, AccountPlatform.BEDROCK, null, manager));
    }

    public boolean unregister(final String id) {
        return this.trackedAccounts.remove(id) != null;
    }

    public void addListener(final Consumer<RefreshEvent> listener) {
        if (listener != null) {
            this.listeners.add(listener);
        }
    }

    public boolean removeListener(final Consumer<RefreshEvent> listener) {
        return this.listeners.remove(listener);
    }

    public void start() {
        if (this.closed.get()) {
            throw new IllegalStateException("Refresher is already closed");
        }
        if (this.started.compareAndSet(false, true)) {
            this.executor.scheduleAtFixedRate(this::runSafely, this.checkIntervalMs, this.checkIntervalMs, TimeUnit.MILLISECONDS);
        }
    }

    public void pause() {
        this.paused.set(true);
    }

    public void resume() {
        this.paused.set(false);
    }

    public boolean isPaused() {
        return this.paused.get();
    }

    public int checkNow() {
        if (this.closed.get() || this.paused.get()) {
            return 0;
        }
        this.lastRunTimestampMs.set(System.currentTimeMillis());
        int refreshedCount = 0;
        for (final TrackedAccount account : this.trackedAccounts.values()) {
            if (account.inFlight.compareAndSet(false, true)) {
                try {
                    if (this.processAccount(account)) {
                        refreshedCount++;
                    }
                } finally {
                    account.inFlight.set(false);
                }
            }
        }
        return refreshedCount;
    }

    public int getSuccessCount() {
        return this.successCount.get();
    }

    public int getFailureCount() {
        return this.failureCount.get();
    }

    public long getLastRunTimestampMs() {
        return this.lastRunTimestampMs.get();
    }

    @Override
    public void close() {
        if (this.closed.compareAndSet(false, true)) {
            this.executor.shutdownNow();
            this.trackedAccounts.clear();
        }
    }

    private void runSafely() {
        try {
            this.checkNow();
        } catch (final Throwable ignored) {
        }
    }

    private boolean processAccount(final TrackedAccount account) {
        final long nowMs = System.currentTimeMillis();
        final long startedAtNs = System.nanoTime();
        try {
            boolean refreshed = false;
            if (account.platform == AccountPlatform.JAVA) {
                refreshed |= this.refreshHolderIfNearExpiry(account.javaAuthManager.getMsaToken(), nowMs);
                refreshed |= this.refreshHolderIfNearExpiry(account.javaAuthManager.getMinecraftToken(), nowMs);
            } else {
                refreshed |= this.refreshHolderIfNearExpiry(account.bedrockAuthManager.getMsaToken(), nowMs);
                refreshed |= this.refreshHolderIfNearExpiry(account.bedrockAuthManager.getMinecraftCertificateChain(), nowMs);
            }
            if (refreshed) {
                this.successCount.incrementAndGet();
                final long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAtNs);
                this.notifyListeners(new RefreshEvent(account.id, account.platform, true, durationMs, null));
            }
            return refreshed;
        } catch (final Throwable t) {
            this.failureCount.incrementAndGet();
            final long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAtNs);
            this.notifyListeners(new RefreshEvent(account.id, account.platform, false, durationMs, t));
            return false;
        }
    }

    private boolean refreshHolderIfNearExpiry(final Holder<? extends Expirable> holder, final long nowMs) throws Exception {
        if (!holder.hasValue()) {
            return false;
        }
        final long expireTimeMs = holder.getCached().getExpireTimeMs();
        if (expireTimeMs != Long.MAX_VALUE && expireTimeMs - nowMs <= this.refreshLeadTimeMs) {
            holder.refresh();
            return true;
        }
        return false;
    }

    private void notifyListeners(final RefreshEvent event) {
        for (final Consumer<RefreshEvent> listener : this.listeners) {
            try {
                listener.accept(event);
            } catch (final Throwable ignored) {
            }
        }
    }

    private static final class TrackedAccount {

        private final String id;
        private final AccountPlatform platform;
        private final JavaAuthManager javaAuthManager;
        private final BedrockAuthManager bedrockAuthManager;
        private final AtomicBoolean inFlight = new AtomicBoolean(false);

        private TrackedAccount(final String id, final AccountPlatform platform, final JavaAuthManager javaAuthManager, final BedrockAuthManager bedrockAuthManager) {
            this.id = id;
            this.platform = platform;
            this.javaAuthManager = javaAuthManager;
            this.bedrockAuthManager = bedrockAuthManager;
        }

    }

    public static final class RefreshEvent {

        private final String accountId;
        private final AccountPlatform platform;
        private final boolean success;
        private final long durationMs;
        private final Throwable error;

        public RefreshEvent(final String accountId, final AccountPlatform platform, final boolean success, final long durationMs, final Throwable error) {
            this.accountId = accountId;
            this.platform = platform;
            this.success = success;
            this.durationMs = durationMs;
            this.error = error;
        }

        public String getAccountId() {
            return this.accountId;
        }

        public AccountPlatform getPlatform() {
            return this.platform;
        }

        public boolean isSuccess() {
            return this.success;
        }

        public long getDurationMs() {
            return this.durationMs;
        }

        public Throwable getError() {
            return this.error;
        }

    }

}
