package com.radimous.vhaddondev.util;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

/**
 * HTTP helper using {@link HttpClient} with timeouts, explicit UTF-8 decoding,
 * HTTPS enforcement, redirect validation, and atomic file downloads.
 */
public final class HttpUtil {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration TEXT_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofSeconds(180);
    private static final int MAX_REDIRECTS = 5;
    private static final String USER_AGENT = "vh-addon-dev-gradle-plugin";

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private HttpUtil() {
    }

    /**
     * Ensures a base provider URL ends with a trailing {@code /}.
     *
     * @param baseUrl base metadata provider URL
     * @return normalized base URL with trailing slash
     */
    public static String normalizeBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("Metadata provider URL must not be blank");
        }
        String trimmed = baseUrl.trim();
        return trimmed.endsWith("/") ? trimmed : trimmed + "/";
    }

    /**
     * Encodes a single URL path segment (preserving path-safe characters).
     *
     * @param segment raw path segment
     * @return percent-encoded path segment
     */
    public static String encodePathSegment(String segment) {
        return URLEncoder.encode(segment, StandardCharsets.UTF_8).replace("+", "%20");
    }

    /**
     * Validates that a URI uses {@code https} unless insecure HTTP is opted into or host is loopback.
     *
     * @param uri target URI
     * @param allowInsecureHttp whether plain HTTP to remote hosts is allowed
     */
    public static void validateScheme(URI uri, boolean allowInsecureHttp) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if ("https".equals(scheme)) {
            return;
        }
        if ("http".equals(scheme)) {
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            boolean loopback = "localhost".equals(host) || "127.0.0.1".equals(host) || "::1".equals(host) || "[::1]".equals(host);
            if (allowInsecureHttp || loopback) {
                return;
            }
            throw new IllegalArgumentException(
                    "Refusing insecure HTTP URL: " + uri + " (use https:// or set vhaddon.allowInsecureHttp = true)");
        }
        throw new IllegalArgumentException("Unsupported URL scheme '" + scheme + "' in " + uri);
    }

    /**
     * Fetches a UTF-8 text response body from the given URL.
     *
     * @param url target URL
     * @param allowInsecureHttp whether plain HTTP is permitted
     * @return response body text
     * @throws IOException on transport or non-200 HTTP errors
     */
    public static String getText(String url, boolean allowInsecureHttp) throws IOException {
        HttpResponse<String> response = sendWithRedirects(
                URI.create(url),
                allowInsecureHttp,
                TEXT_TIMEOUT,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode() + " fetching " + response.uri());
        }
        return response.body();
    }

    /**
     * Downloads a URL atomically to {@code destination} via a temporary {@code .part} file.
     *
     * @param url target URL
     * @param destination destination file path
     * @param allowInsecureHttp whether plain HTTP is permitted
     * @throws IOException on transport, status, or filesystem errors
     */
    public static void downloadFile(String url, Path destination, boolean allowInsecureHttp) throws IOException {
        Path parent = destination.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path partFile = Files.createTempFile(parent, ".vh-pack-", ".part");
        HttpResponse<InputStream> response = sendWithRedirects(
                URI.create(url),
                allowInsecureHttp,
                DOWNLOAD_TIMEOUT,
                HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream body = response.body()) {
            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode() + " downloading " + response.uri());
            }
            Files.copy(body, partFile, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Files.deleteIfExists(partFile);
            throw e;
        }
        try {
            Files.move(partFile, destination, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicUnsupported) {
            Files.move(partFile, destination, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(partFile);
        }
    }

    /**
     * Computes a stable lowercase hex SHA-256 hash of the given string for cache keys.
     *
     * @param input string to hash
     * @return 64-character lowercase hex digest
     */
    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static <T> HttpResponse<T> sendWithRedirects(
            URI initialUri,
            boolean allowInsecureHttp,
            Duration timeout,
            HttpResponse.BodyHandler<T> bodyHandler) throws IOException {
        URI current = initialUri;
        for (int hops = 0; hops <= MAX_REDIRECTS; hops++) {
            validateScheme(current, allowInsecureHttp);
            HttpRequest request = HttpRequest.newBuilder(current)
                    .GET()
                    .timeout(timeout)
                    .header("User-Agent", USER_AGENT)
                    .build();
            HttpResponse<T> response;
            try {
                response = CLIENT.send(request, bodyHandler);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IOException("Interrupted while requesting " + current, e);
            }
            int code = response.statusCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                closeIfStream(response.body());
                String location = response.headers().firstValue("Location").orElse(null);
                if (location == null || location.isBlank()) {
                    throw new IOException("Redirect (" + code + ") without Location header from " + current);
                }
                current = current.resolve(location);
                continue;
            }
            return response;
        }
        throw new IOException("Too many redirects (>" + MAX_REDIRECTS + ") fetching " + initialUri);
    }

    private static void closeIfStream(Object body) {
        if (body instanceof InputStream in) {
            try {
                in.close();
            } catch (IOException ignored) {
                // Best-effort cleanup before following redirect
            }
        }
    }
}
