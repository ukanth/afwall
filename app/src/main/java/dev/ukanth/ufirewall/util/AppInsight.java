package dev.ukanth.ufirewall.util;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateUtils;

import com.raizlabs.android.dbflow.sql.language.SQLite;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dev.ukanth.ufirewall.InterfaceTracker;
import dev.ukanth.ufirewall.R;
import dev.ukanth.ufirewall.log.Log;
import dev.ukanth.ufirewall.log.LogData;
import dev.ukanth.ufirewall.log.LogData_Table;
import dev.ukanth.ufirewall.log.LogHistory;
import dev.ukanth.ufirewall.log.LogHistoryBuckets;

/**
 * What an app did: data used, blocked connections and its direct rules, for the app list's quick
 * view and the app details.
 */
public final class AppInsight {

    // its own thread: the first query can wait for root
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());

    /** null: not available */
    public DataUsage.Usage usage;
    public LogHistory.Summary blocked;
    /** the last blocked connection; null: none known */
    public LogHistory.Target last;
    public int rules;

    public interface Callback {
        void onLoaded(AppInsight insight);
    }

    private AppInsight() {
    }

    /**
     * @param days period of the data usage, see {@link DataUsage#get}
     * @param callback called on the main thread
     */
    public static void load(Context ctx, int uid, int days, Callback callback) {
        Context app = ctx.getApplicationContext();
        executor.execute(() -> {
            AppInsight insight = new AppInsight();
            insight.blocked = LogHistory.get(app).summary(uid);
            insight.last = newest(lastLogged(uid), insight.blocked.last);
            insight.rules = AppRuleHelper.getRulesForUid(uid).size();
            try {
                insight.usage = DataUsage.get(uid, days);
            } catch (Exception e) {
                Log.e(G.TAG, "Unable to get the data usage of uid " + uid, e);
            }
            main.post(() -> callback.onLoaded(insight));
        });
    }

    /** Only the data usage, for another period. */
    public static void loadUsage(int uid, int days, Callback callback) {
        executor.execute(() -> {
            AppInsight insight = new AppInsight();
            try {
                insight.usage = DataUsage.get(uid, days);
            } catch (Exception e) {
                Log.e(G.TAG, "Unable to get the data usage of uid " + uid, e);
            }
            main.post(() -> callback.onLoaded(insight));
        });
    }

    // the history only knows the hour, the log the exact time (but is kept for a few hours only)
    private static LogHistory.Target lastLogged(int uid) {
        try {
            LogData entry = SQLite.select().from(LogData.class)
                    .where(LogData_Table.uid.eq(uid))
                    .orderBy(LogData_Table.timestamp, false)
                    .querySingle();
            if (entry == null || entry.getDst() == null) {
                return null;
            }
            String iface = entry.getOut() != null && !entry.getOut().isEmpty() ? entry.getOut() : entry.getIn();
            LogHistory.Target target = new LogHistory.Target(entry.getDst(), entry.getDpt(),
                    LogHistoryBuckets.protoCode(entry.getProto()),
                    LogHistoryBuckets.networkCode(iface, InterfaceTracker.ITFS_WIFI, InterfaceTracker.ITFS_3G,
                            InterfaceTracker.ITFS_VPN, InterfaceTracker.ITFS_TETHER));
            target.time = entry.getTimestamp();
            return target;
        } catch (Exception e) {
            Log.e(G.TAG, "Unable to read the log of uid " + uid, e);
            return null;
        }
    }

    private static LogHistory.Target newest(LogHistory.Target a, LogHistory.Target b) {
        if (a == null || b == null) {
            return a != null ? a : b;
        }
        return b.time > a.time ? b : a;
    }

    /** "2 hours ago" */
    public static CharSequence ago(long time) {
        return DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS);
    }

    /** @return "Wi-Fi", "Mobile data", ...; null if the network isn't known */
    public static String networkName(Context ctx, int net) {
        switch (net) {
            case LogHistoryBuckets.NET_WIFI:
                return ctx.getString(R.string.wifi);
            case LogHistoryBuckets.NET_MOBILE:
                return ctx.getString(R.string.mobile_data);
            case LogHistoryBuckets.NET_VPN:
                return ctx.getString(R.string.vpn);
            case LogHistoryBuckets.NET_TETHER:
                return ctx.getString(R.string.tether);
            default:
                return null;
        }
    }

    /** "TCP 443 · Mobile data" */
    public static String describe(Context ctx, LogHistory.Target target) {
        List<String> parts = new ArrayList<>();
        String proto = protocolName(target.proto);
        String port = target.port > 0 ? String.valueOf(target.port) : null;
        if (proto != null && port != null) {
            parts.add(proto + " " + port);
        } else if (proto != null) {
            parts.add(proto);
        } else if (port != null) {
            parts.add(ctx.getString(R.string.direct_rules_port_value, port));
        }
        String network = networkName(ctx, target.net);
        if (network != null) {
            parts.add(network);
        }
        return android.text.TextUtils.join(" · ", parts);
    }

    private static String protocolName(int proto) {
        switch (proto) {
            case LogHistoryBuckets.PROTO_TCP:
                return "TCP";
            case LogHistoryBuckets.PROTO_UDP:
                return "UDP";
            case LogHistoryBuckets.PROTO_ICMP:
                return "ICMP";
            case LogHistoryBuckets.PROTO_ICMPV6:
                return "ICMPv6";
            default:
                return null;
        }
    }
}
