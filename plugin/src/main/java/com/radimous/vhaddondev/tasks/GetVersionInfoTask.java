package com.radimous.vhaddondev.tasks;

import com.radimous.vhaddondev.VhAddonDevExtension;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;
import org.json.JSONObject;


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
        if (versionInfo != null) {
            String zipUrl = versionInfo.getString("vault_pack_url");
            getProject().getExtensions().getByType(VhAddonDevExtension.class).getZipUrl().set(zipUrl);
            System.out.println("Version info for version " + vhVersion + ":");
            System.out.println("Zip URL: " + zipUrl);
            System.out.println("VH version: " + versionInfo.getString("vault_hunters_version"));
        }
    }

    public static JSONObject getInfo(String vhVersion, String metadataProvider) {
        try {
            if ("latest".equals(vhVersion)) {
                vhVersion = getLatestVersion(metadataProvider);
            }

            java.net.URL url = new java.net.URL(metadataProvider + "versions/" + vhVersion + ".json");
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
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
                System.out.println("Failed to get version info for version " + vhVersion + ". Response code: " + responseCode);
                return null;
            }
        } catch (Exception e) {
            System.out.println("An error occurred while getting version info for version " + vhVersion + ": " + e.getMessage());
            return null;
        }
    }

    public static String getLatestVersion(String metadataProvider) {
        try {
            java.net.URL url = new java.net.URL(metadataProvider + "info.json");
            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) url.openConnection();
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
                return jsonResponse.getString("latest");
            } else {
                System.out.println("Failed to get latest version. Response code: " + responseCode);
                return null;
            }
        } catch (Exception e) {
            System.out.println("An error occurred while getting latest version: " + e.getMessage());
            return null;
        }
    }

}
