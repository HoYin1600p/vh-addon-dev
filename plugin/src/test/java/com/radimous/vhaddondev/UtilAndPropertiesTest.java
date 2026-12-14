package com.radimous.vhaddondev;

import com.radimous.vhaddondev.tasks.UpdateVHJarVersionTask;
import com.radimous.vhaddondev.tasks.configs.B_UnzipPackTask;
import com.radimous.vhaddondev.util.HttpUtil;
import com.radimous.vhaddondev.util.MetadataClient;
import com.radimous.vhaddondev.util.PathSafety;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class UtilAndPropertiesTest {

    @Test
    void pathSafetyBlocksTraversalAndAbsolutePaths(@TempDir Path base) {
        Path ok = PathSafety.resolveInside(base, "run/config/the_vault");
        assertTrue(ok.startsWith(base.toAbsolutePath().normalize()));

        assertThrows(IllegalArgumentException.class, () -> PathSafety.resolveInside(base, "../outside"));
        assertThrows(IllegalArgumentException.class, () -> PathSafety.resolveInside(base, "a/../../outside"));
        assertThrows(IllegalArgumentException.class, () -> PathSafety.resolveInside(base, "/etc/passwd"));
        assertThrows(IllegalArgumentException.class, () -> PathSafety.resolveInside(base, "C:/Windows/System32"));
    }

    @Test
    void stageFromZipRejectsZipSlipAndFiltersEntries(@TempDir Path dir) throws Exception {
        // 1. Zip Slip rejection
        Path evilZip = dir.resolve("evil.zip");
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(evilZip))) {
            zos.putNextEntry(new ZipEntry("../../escaped.txt"));
            zos.write("nope".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        Path stagedEvil = dir.resolve("staged-evil");
        assertThrows(IllegalArgumentException.class,
                () -> B_UnzipPackTask.stageFromZip(evilZip, stagedEvil, "overrides", true));

        // 2. Filtered extraction & missing defaultconfigs is allowed
        Path goodZip = dir.resolve("good.zip");
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(goodZip))) {
            zos.putNextEntry(new ZipEntry("manifest.json"));
            zos.write("{}".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("overrides/scripts/unrelated.zs"));
            zos.write("// ignored".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("overrides/config/the_vault/shop_pedestal.json"));
            zos.write("{\"LEVELS\":[]}".getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
        }
        Path stagedGood = dir.resolve("staged-good");
        B_UnzipPackTask.stageFromZip(goodZip, stagedGood, "overrides", true);
        assertTrue(Files.isRegularFile(stagedGood.resolve("config/the_vault/shop_pedestal.json")));
        assertFalse(Files.exists(stagedGood.resolve("manifest.json")));
        assertFalse(Files.exists(stagedGood.resolve("scripts/unrelated.zs")));
        assertFalse(Files.exists(stagedGood.resolve("defaultconfigs")));
    }

    @Test
    void updatePropertiesPreservesLineEndingsDelimitersAndIsAtomicOnMissing(@TempDir Path dir) throws Exception {
        Path props = dir.resolve("gradle.properties");
        String original = "# Header\r\nvault_hunters_remastered_version = 111\r\nvault_hunters_regular_version: 222\r\nother=keep\r\n";
        Files.writeString(props, original, StandardCharsets.ISO_8859_1);

        // Missing property must throw without mutating file
        Map<String, String> badMap = new LinkedHashMap<>();
        badMap.put("vault_hunters_remastered_version", "999");
        badMap.put("does_not_exist", "888");
        assertThrows(IOException.class, () -> UpdateVHJarVersionTask.updatePropertiesFile(props, badMap));
        assertEquals(original, Files.readString(props, StandardCharsets.ISO_8859_1));

        // Valid multi-profile update preserves CRLF and delimiters
        Map<String, String> goodMap = new LinkedHashMap<>();
        goodMap.put("vault_hunters_remastered_version", "10202754");
        goodMap.put("vault_hunters_regular_version", "10202757");
        UpdateVHJarVersionTask.updatePropertiesFile(props, goodMap);

        String expected = "# Header\r\nvault_hunters_remastered_version = 10202754\r\nvault_hunters_regular_version: 10202757\r\nother=keep\r\n";
        assertEquals(expected, Files.readString(props, StandardCharsets.ISO_8859_1));
    }

    @Test
    void httpUtilSchemeValidationAndMetadataClientResolveBothTracks() throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> HttpUtil.validateScheme(URI.create("http://example.com/pack.zip"), false));
        assertDoesNotThrow(() -> HttpUtil.validateScheme(URI.create("https://example.com/pack.zip"), false));
        assertDoesNotThrow(() -> HttpUtil.validateScheme(URI.create("http://example.com/pack.zip"), true));
        assertEquals("https://example.com/vh/", HttpUtil.normalizeBaseUrl("https://example.com/vh"));

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            int port = server.getAddress().getPort();
            String baseNoSlash = "http://127.0.0.1:" + port + "/meta";

            server.createContext("/meta/info.json", ex -> respond(ex, 200, """
                    {
                      "latest": "remastered-4.0.3",
                      "latest-remastered": "remastered-4.0.3",
                      "latest-regular": "3.22.3",
                      "versions": ["remastered-4.0.3", "3.22.3"]
                    }
                    """));
            server.createContext("/meta/versions/remastered-4.0.3.json", ex -> respond(ex, 200, """
                    {
                      "vault_pack_url": "https://example.com/remastered.zip",
                      "vault_hunters_version": "10202754"
                    }
                    """));
            server.createContext("/meta/versions/3.22.3.json", ex -> respond(ex, 200, """
                    {
                      "vault_pack_url": "https://example.com/regular.zip",
                      "vault_hunters_version": "10202757"
                    }
                    """));
            server.start();

            MetadataClient.VersionInfo rem = MetadataClient.fetchVersionInfo("latest-remastered", baseNoSlash, false);
            assertEquals("remastered-4.0.3", rem.resolvedVersion());
            assertEquals("10202754", rem.vaultHuntersVersion());

            MetadataClient.VersionInfo reg = MetadataClient.fetchVersionInfo("latest-regular", baseNoSlash, false);
            assertEquals("3.22.3", reg.resolvedVersion());
            assertEquals("10202757", reg.vaultHuntersVersion());

            // Redirect edge cases: missing Location, redirect loop, and non-loopback HTTP downgrade
            server.createContext("/redir-no-loc", ex -> {
                ex.sendResponseHeaders(302, -1);
                ex.close();
            });
            server.createContext("/redir-loop", ex -> {
                ex.getResponseHeaders().add("Location", "/redir-loop");
                ex.sendResponseHeaders(302, -1);
                ex.close();
            });
            server.createContext("/redir-insecure", ex -> {
                ex.getResponseHeaders().add("Location", "http://example.com/secret.zip");
                ex.sendResponseHeaders(302, -1);
                ex.close();
            });
            assertThrows(IOException.class, () -> HttpUtil.getText("http://127.0.0.1:" + port + "/redir-no-loc", false));
            assertThrows(IOException.class, () -> HttpUtil.getText("http://127.0.0.1:" + port + "/redir-loop", false));
            assertThrows(IllegalArgumentException.class, () -> HttpUtil.getText("http://127.0.0.1:" + port + "/redir-insecure", false));
        } finally {
            server.stop(0);
        }
    }

    private static void respond(com.sun.net.httpserver.HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
