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
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.lenni0451.commons.gson.GsonParser;
import net.lenni0451.commons.gson.elements.GsonObject;
import net.lenni0451.commons.httpclient.HttpClient;
import net.raphimc.minecraftauth.bedrock.BedrockAuthManager;
import net.raphimc.minecraftauth.java.JavaAuthManager;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

public final class EncryptedAuthStore {

    private static final int STORE_VERSION = 1;
    private static final int DEFAULT_ITERATIONS = 310_000;
    private static final int SALT_BYTES = 16;
    private static final int IV_BYTES = 12;
    private static final int KEY_BITS = 256;
    private static final int TAG_BITS = 128;
    private static final String KDF_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final int iterations;
    private final SecureRandom secureRandom;

    public static EncryptedAuthStore withDefaults() {
        return new EncryptedAuthStore(DEFAULT_ITERATIONS);
    }

    public EncryptedAuthStore(final int iterations) {
        if (iterations < 10_000) {
            throw new IllegalArgumentException("Iterations must be at least 10000");
        }
        this.iterations = iterations;
        this.secureRandom = new SecureRandom();
    }

    public int getIterations() {
        return this.iterations;
    }

    public JsonObject encryptJson(final JsonObject plainJson, final char[] passphrase) throws AuthStoreException {
        if (plainJson == null) {
            throw new IllegalArgumentException("Plain JSON cannot be null");
        }
        validatePassphrase(passphrase);

        final byte[] salt = new byte[SALT_BYTES];
        final byte[] iv = new byte[IV_BYTES];
        this.secureRandom.nextBytes(salt);
        this.secureRandom.nextBytes(iv);

        final byte[] keyBytes = deriveKey(passphrase, salt, this.iterations);
        try {
            final Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            final SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            final byte[] plainBytes = plainJson.toString().getBytes(StandardCharsets.UTF_8);
            final byte[] cipherBytes = cipher.doFinal(plainBytes);
            Arrays.fill(plainBytes, (byte) 0);

            final Base64.Encoder encoder = Base64.getEncoder();
            final JsonObject envelope = new JsonObject();
            envelope.addProperty("_storeVersion", STORE_VERSION);
            envelope.addProperty("kdf", KDF_ALGORITHM);
            envelope.addProperty("iterations", this.iterations);
            envelope.addProperty("cipher", CIPHER_TRANSFORMATION);
            envelope.addProperty("salt", encoder.encodeToString(salt));
            envelope.addProperty("iv", encoder.encodeToString(iv));
            envelope.addProperty("payload", encoder.encodeToString(cipherBytes));
            return envelope;
        } catch (final GeneralSecurityException e) {
            throw new AuthStoreException("Failed to encrypt auth data", e);
        } finally {
            Arrays.fill(keyBytes, (byte) 0);
        }
    }

    public JsonObject decryptJson(final JsonObject envelopeJson, final char[] passphrase) throws AuthStoreException {
        if (envelopeJson == null) {
            throw new IllegalArgumentException("Envelope JSON cannot be null");
        }
        validatePassphrase(passphrase);

        final GsonObject envelope = new GsonObject(envelopeJson);
        final int version = envelope.reqInt("_storeVersion");
        if (version != STORE_VERSION) {
            throw new AuthStoreException("Unsupported store version: " + version);
        }
        final String kdf = envelope.reqString("kdf");
        if (!KDF_ALGORITHM.equals(kdf)) {
            throw new AuthStoreException("Unsupported KDF algorithm: " + kdf);
        }
        final String cipherName = envelope.reqString("cipher");
        if (!CIPHER_TRANSFORMATION.equals(cipherName)) {
            throw new AuthStoreException("Unsupported cipher transformation: " + cipherName);
        }
        final int storedIterations = envelope.reqInt("iterations");
        if (storedIterations < 10_000) {
            throw new AuthStoreException("Invalid KDF iteration count: " + storedIterations);
        }

        final Base64.Decoder decoder = Base64.getDecoder();
        final byte[] salt;
        final byte[] iv;
        final byte[] cipherBytes;
        try {
            salt = decoder.decode(envelope.reqString("salt"));
            iv = decoder.decode(envelope.reqString("iv"));
            cipherBytes = decoder.decode(envelope.reqString("payload"));
        } catch (final IllegalArgumentException e) {
            throw new AuthStoreException("Corrupted base64 data in encrypted auth store", e);
        }

        final byte[] keyBytes = deriveKey(passphrase, salt, storedIterations);
        try {
            final Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            final SecretKeySpec keySpec = new SecretKeySpec(keyBytes, "AES");
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            final byte[] plainBytes = cipher.doFinal(cipherBytes);
            final String jsonText = new String(plainBytes, StandardCharsets.UTF_8);
            Arrays.fill(plainBytes, (byte) 0);
            return GsonParser.parse(jsonText).asObject().getJsonObject();
        } catch (final GeneralSecurityException | JsonParseException | IllegalStateException e) {
            throw new AuthStoreException("Failed to decrypt auth data (wrong passphrase or corrupted file)", e);
        } finally {
            Arrays.fill(keyBytes, (byte) 0);
        }
    }

    public void saveEncryptedJson(final Path targetFile, final char[] passphrase, final JsonObject plainJson) throws IOException {
        final JsonObject envelope = this.encryptJson(plainJson, passphrase);
        writeAtomically(targetFile, GSON.toJson(envelope));
    }

    public JsonObject loadEncryptedJson(final Path sourceFile, final char[] passphrase) throws IOException {
        final String content = new String(Files.readAllBytes(sourceFile), StandardCharsets.UTF_8);
        final JsonObject envelope;
        try {
            envelope = GsonParser.parse(content).asObject().getJsonObject();
        } catch (final JsonParseException | IllegalStateException e) {
            throw new AuthStoreException("Invalid JSON in encrypted auth store", e);
        }
        return this.decryptJson(envelope, passphrase);
    }

    public void saveJava(final Path targetFile, final char[] passphrase, final JavaAuthManager authManager) throws IOException {
        if (authManager == null) {
            throw new IllegalArgumentException("JavaAuthManager cannot be null");
        }
        this.saveEncryptedJson(targetFile, passphrase, JavaAuthManager.toJson(authManager));
    }

    public JavaAuthManager loadJava(final Path sourceFile, final char[] passphrase, final HttpClient httpClient) throws IOException {
        if (httpClient == null) {
            throw new IllegalArgumentException("HttpClient cannot be null");
        }
        final JsonObject plainJson = this.loadEncryptedJson(sourceFile, passphrase);
        return JavaAuthManager.fromJson(httpClient, plainJson);
    }

    public void saveBedrock(final Path targetFile, final char[] passphrase, final BedrockAuthManager authManager) throws IOException {
        if (authManager == null) {
            throw new IllegalArgumentException("BedrockAuthManager cannot be null");
        }
        this.saveEncryptedJson(targetFile, passphrase, BedrockAuthManager.toJson(authManager));
    }

    public BedrockAuthManager loadBedrock(final Path sourceFile, final char[] passphrase, final HttpClient httpClient, final String gameVersion) throws IOException {
        if (httpClient == null) {
            throw new IllegalArgumentException("HttpClient cannot be null");
        }
        final JsonObject plainJson = this.loadEncryptedJson(sourceFile, passphrase);
        return BedrockAuthManager.fromJson(httpClient, gameVersion, plainJson);
    }

    private static void validatePassphrase(final char[] passphrase) {
        if (passphrase == null || passphrase.length == 0) {
            throw new IllegalArgumentException("Passphrase cannot be null or empty");
        }
    }

    private static byte[] deriveKey(final char[] passphrase, final byte[] salt, final int iterations) throws AuthStoreException {
        final PBEKeySpec spec = new PBEKeySpec(passphrase, salt, iterations, KEY_BITS);
        try {
            final SecretKeyFactory factory = SecretKeyFactory.getInstance(KDF_ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (final GeneralSecurityException e) {
            throw new AuthStoreException("Failed to derive encryption key", e);
        } finally {
            spec.clearPassword();
        }
    }

    private static void writeAtomically(final Path targetFile, final String content) throws IOException {
        final Path normalizedTarget = targetFile.toAbsolutePath().normalize();
        final Path parentDir = normalizedTarget.getParent();
        if (parentDir != null) {
            Files.createDirectories(parentDir);
        }
        final Path tempFile = Files.createTempFile(parentDir != null ? parentDir : normalizedTarget.toAbsolutePath(), ".authstore-", ".tmp");
        try {
            Files.write(tempFile, content.getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(tempFile, normalizedTarget, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (final AtomicMoveNotSupportedException e) {
                Files.move(tempFile, normalizedTarget, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }

}
