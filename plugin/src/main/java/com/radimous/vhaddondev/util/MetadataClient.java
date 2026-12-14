package com.radimous.vhaddondev.util;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Client for VH version metadata providers exposing {@code info.json} and {@code versions/<version>.json}.
 */
public final class MetadataClient {
    private static final Set<String> SPECIAL_VERSION_ALIASES = Set.of(
            "latest",
            "latest-remastered",
            "latest-regular"
    );

    private MetadataClient() {
    }

    /**
     * Metadata index returned by {@code info.json}.
     *
     * @param latest default latest version alias (may be empty)
     * @param latestRemastered latest remastered version alias (may be empty)
     * @param latestRegular latest regular VH3 version alias (may be empty)
     * @param versions ordered list of available versions
     */
    public record MetadataInfo(
            String latest,
            String latestRemastered,
            String latestRegular,
            List<String> versions
    ) {
    }

    /**
     * Resolved version entry returned by {@code versions/<version>.json}.
     *
     * @param resolvedVersion concrete resolved version string
     * @param vaultPackUrl modpack zip download URL
     * @param vaultHuntersVersion CurseForge file ID / jar version string
     */
    public record VersionInfo(
            String resolvedVersion,
            String vaultPackUrl,
            String vaultHuntersVersion
    ) {
    }

    /**
     * Fetches and parses {@code info.json} from the metadata provider.
     *
     * @param metadataProvider base metadata provider URL
     * @param allowInsecureHttp whether plain HTTP is permitted
     * @return parsed metadata index
     * @throws IOException on HTTP or JSON errors
     */
    public static MetadataInfo fetchMetadataInfo(String metadataProvider, boolean allowInsecureHttp) throws IOException {
        String base = HttpUtil.normalizeBaseUrl(metadataProvider);
        String body = HttpUtil.getText(base + "info.json", allowInsecureHttp);
        JSONObject json = new JSONObject(body);
        String latest = json.optString("latest", "");
        String latestRemastered = json.optString("latest-remastered", "");
        String latestRegular = json.optString("latest-regular", "");
        List<String> versions = new ArrayList<>();
        JSONArray versionsArray = json.optJSONArray("versions");
        if (versionsArray != null) {
            for (int i = 0; i < versionsArray.length(); i++) {
                String v = versionsArray.optString(i, null);
                if (v != null && !v.isBlank()) {
                    versions.add(v);
                }
            }
        }
        return new MetadataInfo(latest, latestRemastered, latestRegular, List.copyOf(versions));
    }

    /**
     * Resolves an alias such as {@code latest}, {@code latest-remastered}, or {@code latest-regular}
     * via {@code info.json}, or returns concrete version strings unchanged.
     *
     * @param vhVersion version string or alias
     * @param metadataProvider base metadata provider URL
     * @param allowInsecureHttp whether plain HTTP is permitted
     * @return concrete version string
     * @throws IOException on HTTP or missing alias errors
     */
    public static String resolveVersion(String vhVersion, String metadataProvider, boolean allowInsecureHttp) throws IOException {
        if (!SPECIAL_VERSION_ALIASES.contains(vhVersion)) {
            return vhVersion;
        }
        String base = HttpUtil.normalizeBaseUrl(metadataProvider);
        String body = HttpUtil.getText(base + "info.json", allowInsecureHttp);
        JSONObject json = new JSONObject(body);
        String resolved = json.optString(vhVersion, "");
        if (resolved.isBlank()) {
            throw new IOException("Metadata provider " + base + "info.json does not define '" + vhVersion + "'");
        }
        return resolved;
    }

    /**
     * Fetches version metadata for a concrete version or special alias.
     *
     * @param vhVersion concrete version or alias
     * @param metadataProvider base metadata provider URL
     * @param allowInsecureHttp whether plain HTTP is permitted
     * @return resolved version metadata
     * @throws IOException on HTTP or JSON errors
     */
    public static VersionInfo fetchVersionInfo(String vhVersion, String metadataProvider, boolean allowInsecureHttp) throws IOException {
        String base = HttpUtil.normalizeBaseUrl(metadataProvider);
        String resolved = resolveVersion(vhVersion, base, allowInsecureHttp);
        String encoded = HttpUtil.encodePathSegment(resolved);
        String body = HttpUtil.getText(base + "versions/" + encoded + ".json", allowInsecureHttp);
        JSONObject json = new JSONObject(body);
        String packUrl = json.optString("vault_pack_url", "");
        String jarVersion = json.optString("vault_hunters_version", "");
        if (packUrl.isBlank() || jarVersion.isBlank()) {
            throw new IOException("Incomplete version metadata for '" + resolved + "' from " + base);
        }
        return new VersionInfo(resolved, packUrl, jarVersion);
    }
}
