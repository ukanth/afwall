package dev.ukanth.ufirewall.util;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the per-app data usage out of {@code dumpsys netstats full detail}, which has the apps of
 * all users (work profile, dual apps).
 * No Android dependencies, so it can be unit tested.
 */
final class NetstatsDump {

    // ident=[{type=1, ...}] uid=10137 set=DEFAULT tag=0x0; before Android 12: {type=WIFI, ...
    // Greedy up to the last "] uid=": the network name in front may contain anything.
    private static final Pattern IDENT = Pattern.compile(
            "^ident=\\[(.*)] uid=(-?\\d+) set=(\\w+) tag=0x([0-9a-fA-F]+)$");
    private static final Pattern TYPE = Pattern.compile("^\\{type=(\\w+)");
    private static final Pattern DURATION = Pattern.compile("bucketDuration=(\\d+)");
    private static final Pattern BUCKET = Pattern.compile("^st=(\\d+) rb=(\\d+) rp=\\d+ tb=(\\d+) ");

    private NetstatsDump() {
    }

    /**
     * @param startMillis count from here; a bucket (2 hours) that began earlier counts in part
     * @return usage by UID; null if the output has no per-app section (no root, unknown format)
     */
    static Map<Integer, DataUsage.Usage> parse(Iterable<String> lines, long startMillis) {
        Map<Integer, DataUsage.Usage> result = null;
        DataUsage.Usage current = null;
        boolean wifi = false;
        boolean background = false;
        long duration = 7200;
        double start = startMillis / 1000d;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.equals("UID stats:")) {
                result = new HashMap<>();
                continue;
            }
            if (result == null) {
                continue;
            }
            if (line.equals("UID tag stats:")) {
                break; // parts of the same traffic again
            }
            if (line.startsWith("ident=")) {
                current = null;
                Matcher ident = IDENT.matcher(line);
                if (!ident.matches() || !ident.group(4).matches("0+")) {
                    continue;
                }
                String set = ident.group(3);
                Matcher type = TYPE.matcher(ident.group(1));
                // the other sets are the VPN's own bookkeeping
                if (!type.find() || !(set.equals("DEFAULT") || set.equals("FOREGROUND"))) {
                    continue;
                }
                String network = type.group(1);
                wifi = network.equals("1") || network.equals("WIFI");
                if (!wifi && !network.equals("0") && !network.startsWith("MOBILE")) {
                    continue;
                }
                background = set.equals("DEFAULT");
                int uid = Integer.parseInt(ident.group(2));
                current = result.get(uid);
                if (current == null) {
                    current = new DataUsage.Usage();
                    result.put(uid, current);
                }
            } else if (line.startsWith("NetworkStatsHistory:")) {
                Matcher m = DURATION.matcher(line);
                if (m.find()) {
                    duration = Math.max(1, Long.parseLong(m.group(1)));
                }
            } else if (current != null) {
                Matcher bucket = BUCKET.matcher(line);
                if (bucket.find()) {
                    long from = Long.parseLong(bucket.group(1));
                    double part = Math.min(1, (from + duration - start) / duration);
                    if (part > 0) {
                        long bytes = Long.parseLong(bucket.group(2)) + Long.parseLong(bucket.group(3));
                        current.add(wifi, background, Math.round(bytes * part));
                    }
                }
            }
        }
        return result;
    }
}
