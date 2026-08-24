package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevExtension;
import com.radimous.vhaddondev.VhAddonDevPlugin;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;


@DisableCachingByDefault(because = "Gets version info from the API, which can change at any time.")
public class GetVersionInfoTask extends DefaultTask {
    public GetVersionInfoTask() {
        this.setGroup("vh-addon-dev");
        this.setDescription("Gets version info for the specified VH version and prints it to the console.");
    }

    @TaskAction
    public void perform() {
        // perform get request to https://api.vhaddon.dev/versions.json, parse the response as json and print the available versions to the console

        String vhVersion = getProject().getExtensions().getByType(VhAddonDevExtension.class).getVhVersion().get();
        String metadataProvider = getProject().getExtensions().getByType(VhAddonDevExtension.class).getMetadataProvider().get();
        JSONObject versionInfo = getInfo(vhVersion, metadataProvider);
        String zipUrl = versionInfo.getString("vault_pack_url");
        getProject().getExtensions().getByType(VhAddonDevExtension.class).getZipUrl().set(zipUrl);
        VhAddonDevPlugin.LOGGER.lifecycle("Version info for version {}:", vhVersion);
        VhAddonDevPlugin.LOGGER.lifecycle("Zip URL: {}", zipUrl);
        VhAddonDevPlugin.LOGGER.lifecycle("VH version: {}", versionInfo.getString("vault_hunters_version"));

    }

    public static JSONObject getInfo(String vhVersion, String metadataProvider) {
        try {
            if ("latest".equals(vhVersion) || "latest-remastered".equals(vhVersion) || "latest-regular".equals(vhVersion)) {
                vhVersion = getSpecialVersion(metadataProvider, vhVersion);
            }

            URL url = new URL(metadataProvider + "versions/" + vhVersion + ".json");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(conn.getInputStream()));
                String inputLine;
                StringBuilder response = new StringBuilder();
                while ((inputLine = in.readLine()) != null) {
                    response.append(inputLine);
                }
                in.close();
                // parse the response as json and print the available versions to the console
                return new org.json.JSONObject(response.toString());
            } else {
                throw new RuntimeException("Failed to get version info for version " + vhVersion + ". Response code: " + responseCode);
            }
        } catch (Exception e) {
            throw new RuntimeException("An error occurred while getting version info for version " + vhVersion, e);
        }
    }

    public static String getSpecialVersion(String metadataProvider, String versionType) {
        try {
            URL url = new URL(metadataProvider + "info.json");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(conn.getInputStream()));
                String inputLine;
                StringBuilder response = new StringBuilder();
                while ((inputLine = in.readLine()) != null) {
                    response.append(inputLine);
                }
                in.close();
                // parse the response as json and print the available versions to the console
                JSONObject jsonResponse = new JSONObject(response.toString());
                return jsonResponse.getString(versionType);
            } else {
                throw new RuntimeException("Failed to get latest version. Response code: " + responseCode);
            }
        } catch (Exception e) {
            throw new RuntimeException("An error occurred while getting latest version: {}", e);
        }
    }

}
