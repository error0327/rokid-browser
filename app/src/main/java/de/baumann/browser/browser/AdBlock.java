package de.baumann.browser.browser;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.preference.PreferenceManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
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
    private static final String DEFAULT_HOSTS_URL = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/adblock/light.txt";

    private static volatile Set<String> hosts = new HashSet<>();
    private static volatile boolean isLoading;
    private static final java.util.concurrent.atomic.AtomicBoolean updating = new java.util.concurrent.atomic.AtomicBoolean();

    @SuppressLint("ConstantLocale")
    private static final Locale locale = Locale.ROOT;
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();

    public interface OnHostsUpdatedListener {
        void onHostsUpdated(boolean success);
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

        String oldList = sp.getString("ab_hosts", "");
        String oldBase = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/domains/";
        if ((oldBase + "light.txt").equals(oldList) || (oldBase + "pro.txt").equals(oldList)) {
            sp.edit().putString("ab_hosts", oldList.replace("/domains/", "/adblock/")).apply();
        }

        Calendar time = Calendar.getInstance();
        int days = sp.getBoolean("profileStandard_saveData", true) ? -7 : -1;
        time.add(Calendar.DAY_OF_YEAR, days);

        if (file.exists() && hosts.isEmpty() && !isLoading) loadHosts(appContext);
        Date lastModified = new Date(file.lastModified());
        if ((lastModified.before(time.getTime()) || file.length() == 0 || !isCurrent(sp)) && updating.compareAndSet(false, true)) {
            executor.execute(() -> {
                try {
                    downloadHosts(appContext, null);
                } finally {
                    updating.set(false);
                }
            });
        }

    }

    public static boolean isCurrent(SharedPreferences sp) {
        return sp.getString("ab_hosts", DEFAULT_HOSTS_URL).equals(sp.getString("ab_active_url", ""));
    }

    public static String getHostsDate(Context context) {
        File file = new File(context.getFilesDir(), FILE_NAME);
        if (!file.exists()) return "";

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            for (int i = 0; i < 16 && (line = reader.readLine()) != null; i++) {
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
            try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (DOMAIN.matcher(line).matches()) localHosts.add(line);
                }
                hosts = localHosts;
            } catch (IOException e) {
                Log.w(TAG, "Error loading ad block hosts", e);
            } finally {
                isLoading = false;
            }
        });
    }

    private static final java.util.regex.Pattern DOMAIN =
            java.util.regex.Pattern.compile("[a-z0-9_-]+(?:\\.[a-z0-9_-]+)+");

    private static void downloadHosts(Context context, OnHostsUpdatedListener listener) {
        SharedPreferences sp = PreferenceManager.getDefaultSharedPreferences(context);
        String hostURL = sp.getString("ab_hosts", DEFAULT_HOSTS_URL);
        File pending = new File(context.getFilesDir(), FILE_NAME + ".tmp");
        File outFile = new File(context.getFilesDir(), FILE_NAME);
        boolean success = false;
        try {
            URL url = new URL(hostURL);
            if (!url.getProtocol().equals("https") && !url.getProtocol().equals("http")) {
                throw new IOException("Unsupported blocklist URL");
            }
            URLConnection connection = url.openConnection();
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            Set<String> next = new HashSet<>();
            try (InputStream is = connection.getInputStream();
                 BufferedReader reader = new BufferedReader(new java.io.InputStreamReader(is, StandardCharsets.UTF_8));
                 java.io.BufferedWriter out = new java.io.BufferedWriter(new FileWriter(pending))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.contains("Date:") || line.contains("Last modified:")) {
                        out.write("# " + line + "\n");
                        continue;
                    }
                    int comment = line.indexOf('#');
                    if (comment >= 0) line = line.substring(0, comment).trim();
                    if (line.startsWith("0.0.0.0 ") || line.startsWith("0.0.0.0\t")) {
                        line = line.substring(8).trim();
                    } else if (line.startsWith("127.0.0.1 ") || line.startsWith("127.0.0.1\t")) {
                        line = line.substring(10).trim();
                    } else if (line.startsWith("||") && line.endsWith("^")) {
                        line = line.substring(2, line.length() - 1);
                    }
                    line = line.toLowerCase(locale);
                    if (line.length() <= 253 && DOMAIN.matcher(line).matches() && next.add(line)) {
                        out.write(line + "\n");
                    }
                }
            }
            if (next.isEmpty()) throw new IOException("No domains in blocklist");
            if (!hostURL.equals(sp.getString("ab_hosts", DEFAULT_HOSTS_URL))) return;
            java.nio.file.Files.move(pending.toPath(), outFile.toPath(), java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            hosts = next;
            sp.edit().putString("ab_active_url", hostURL).apply();
            success = true;
        } catch (IOException e) {
            Log.w(TAG, "Error updating AdBlock hosts", e);
        } finally {
            pending.delete();
            if (listener != null && hostURL.equals(sp.getString("ab_hosts", DEFAULT_HOSTS_URL))) {
                boolean updated = success;
                new Handler(Looper.getMainLooper()).post(() -> listener.onHostsUpdated(updated));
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

    public static void triggerHostsDownload(Context context, OnHostsUpdatedListener listener) {
        Context appContext = context.getApplicationContext();
        executor.execute(() -> downloadHosts(appContext, listener));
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
