package de.baumann.browser.browser;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.preference.PreferenceManager;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.StringReader;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@SuppressWarnings("ResultOfMethodCallIgnored")
public class AdBlock {
    private static final String TAG = "AdBlock";
    private static final String FILE_NAME = "hosts.txt";
    private static final String DEFAULT_HOSTS_URL = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/domains/light.txt";

    private static volatile Set<String> hosts = new HashSet<>();
    private static volatile boolean isLoading;

    @SuppressLint("ConstantLocale")
    private static final Locale locale = Locale.getDefault();
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    public interface OnHostsUpdatedListener {
        void onHostsUpdated();
    }

    public AdBlock(Context context) {
        Context appContext = context.getApplicationContext();
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(appContext);

        boolean isEnabled = false;
        for (Map.Entry<String, ?> entry : sp.getAll().entrySet()) {
            if (entry.getKey().endsWith("_adBlock") && entry.getValue() instanceof Boolean) {
                if ((Boolean) entry.getValue()) {
                    isEnabled = true;
                    break;
                }
            }
        }

        if (!isEnabled) {
            hosts = new HashSet<>();
            return;
        }

        File file = new File(appContext.getFilesDir(), FILE_NAME);

        if (!file.exists()) {
            try {
                AssetManager manager = appContext.getAssets();
                try (InputStream in = manager.open(FILE_NAME);
                     OutputStream out = new FileOutputStream(file)) {
                    copyFile(in, out);
                }
                triggerHostsDownload(appContext, null);
            } catch (IOException e) {
                Log.e(TAG, "Failed to copy asset file", e);
            }
        }

        Calendar time = Calendar.getInstance();
        int days = sp.getBoolean("sp_savedata", false) ? -7 : -1;
        time.add(Calendar.DAY_OF_YEAR, days);

        Date lastModified = new Date(file.lastModified());
        if (lastModified.before(time.getTime()) || getHostsDate(appContext).isEmpty()) {
            triggerHostsDownload(appContext, null);
        }

        if (hosts.isEmpty() && !isLoading) {
            loadHosts(appContext);
        }
    }

    public static String getHostsDate(Context context) {
        File file = new File(context.getFilesDir(), FILE_NAME);
        if (!file.exists()) return "";

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains("Date:")) {
                    return line.substring(line.indexOf("Date:") + 5).trim();
                } else if (line.contains("Last modified:")) {
                    return line.substring(line.indexOf("Last modified:") + 14).trim();
                }
            }
        } catch (IOException e) {
            Log.w(TAG, "Error getting hosts date", e);
        }
        return "";
    }

    private static void loadHosts(final Context context) {
        if (isLoading) return;
        isLoading = true;

        executor.execute(() -> {
            File file = new File(context.getFilesDir(), FILE_NAME);
            if (!file.exists()) {
                isLoading = false;
                return;
            }

            Set<String> localHosts = new HashSet<>();
            try (FileInputStream fis = new FileInputStream(file)) {
                byte[] bytes = new byte[(int) file.length()];
                int read = fis.read(bytes);
                if (read != -1) {
                    String dataString = new String(bytes, StandardCharsets.UTF_8);
                    try (BufferedReader reader = new BufferedReader(new StringReader(dataString))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            line = line.trim();
                            if (line.startsWith("#") || line.isEmpty() || line.equals("localhost")) {
                                continue;
                            }
                            localHosts.add(line.toLowerCase(locale));
                        }
                    }
                    hosts = localHosts;
                    Log.d(TAG, "AdBlock hosts loaded. Total domains: " + hosts.size());
                }
            } catch (IOException e) {
                Log.w(TAG, "Error loading banner hosts", e);
            } finally {
                isLoading = false;
            }
        });
    }

    private void downloadHosts(final Context context, final OnHostsUpdatedListener listener) {
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(context);
        String hostURL = sp.getString("ab_hosts", DEFAULT_HOSTS_URL);

        File tempFile = new File(context.getFilesDir(), "temp.txt");
        File outFile = new File(context.getFilesDir(), FILE_NAME);

        try {
            URL url = new URL(hostURL);
            URLConnection connection = url.openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);

            try (InputStream is = connection.getInputStream();
                 BufferedInputStream inStream = new BufferedInputStream(is, 1024 * 8);
                 FileOutputStream outStream = new FileOutputStream(tempFile)) {

                byte[] buff = new byte[1024 * 8];
                int len;
                while ((len = inStream.read(buff)) != -1) {
                    outStream.write(buff, 0, len);
                }
                outStream.flush();
            }

            try (BufferedReader reader = new BufferedReader(new FileReader(tempFile));
                 FileWriter out = new FileWriter(outFile)) {

                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();

                    if (line.contains("Date:") || line.contains("Last modified:")) {
                        out.write(line + "\n");
                        continue;
                    }
                    if (line.startsWith("#") || line.startsWith("!") || line.isEmpty()) {
                        continue;
                    }
                    int commentIdx = line.indexOf('#');
                    if (commentIdx != -1) {
                        line = line.substring(0, commentIdx).trim();
                    }
                    if (line.startsWith("0.0.0.0 ")) {
                        line = line.substring(8).trim();
                    } else if (line.startsWith("127.0.0.1 ")) {
                        line = line.substring(10).trim();
                    } else if (line.startsWith("||") && line.endsWith("^")) {
                        line = line.substring(2, line.length() - 1).trim();
                    }
                    if (!line.isEmpty() && !line.equals("localhost")) {
                        out.write(line.toLowerCase(locale) + "\n");
                    }
                }
            }

            loadHosts(context);

            if (listener != null) {
                new Handler(Looper.getMainLooper()).post(listener::onHostsUpdated);
            }
        } catch (IOException e) {
            Log.w(TAG, "Error updating AdBlock hosts", e);
        } finally {
            if (tempFile.exists()) {
                tempFile.delete();
            }
        }
    }

    private static String extractDomain(String url) {
        if (url == null || url.isEmpty()) return "";

        int start = 0;
        if (url.startsWith("https://")) start = 8;
        else if (url.startsWith("http://")) start = 7;

        int end = url.indexOf('/', start);
        if (end == -1) end = url.length();

        int portIndex = url.indexOf(':', start);
        if (portIndex != -1 && portIndex < end) {
            end = portIndex;
        }

        String domain = url.substring(start, end).toLowerCase(locale);
        if (domain.startsWith("www.")) {
            domain = domain.substring(4);
        }
        return domain;
    }

    public void triggerHostsDownload(Context context) {
        triggerHostsDownload(context, null);
    }

    public void triggerHostsDownload(Context context, OnHostsUpdatedListener listener) {
        Context appContext = context.getApplicationContext();
        executor.execute(() -> downloadHosts(appContext, listener));
    }

    private void copyFile(InputStream in, OutputStream out) throws IOException {
        byte[] buffer = new byte[1024 * 8];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
    }

    public boolean isAd(String url) {
        if (url == null || url.isEmpty() || hosts.isEmpty()) {
            return false;
        }
        String domain = extractDomain(url);
        if (domain.isEmpty()) return false;

        while (true) {
            if (hosts.contains(domain)) {
                return true;
            }
            int dotIndex = domain.indexOf('.');
            if (dotIndex == -1) break;
            domain = domain.substring(dotIndex + 1);
            if (domain.indexOf('.') == -1) break;
        }
        return false;
    }
}
