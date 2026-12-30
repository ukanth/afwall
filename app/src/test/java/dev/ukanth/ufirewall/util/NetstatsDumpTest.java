package dev.ukanth.ufirewall.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

public class NetstatsDumpTest {

    private static final String[] DUMP = {
            "Xt stats:",
            "  ident=[{type=1, ratType=COMBINED}] uid=-1 set=ALL tag=0x0",
            "    NetworkStatsHistory: bucketDuration=3600",
            "      st=1000000 rb=999 rp=1 tb=999 tp=1 op=0",
            "UID stats:",
            "  Pending bytes: 18841",
            "  Complete history:",
            "  ident=[{type=1, ratType=COMBINED, wifiNetworkKey=\"a] uid=5 set=DEFAULT\"wpa2, metered=false}] uid=10137 set=DEFAULT tag=0x0",
            "    NetworkStatsHistory: bucketDuration=7200",
            "      st=1000000 rb=100 rp=1 tb=20 tp=1 op=0",
            "      st=1007200 rb=1000 rp=1 tb=200 tp=1 op=0",
            "  ident=[{type=1, ratType=COMBINED, metered=false}] uid=10137 set=FOREGROUND tag=0x0",
            "    NetworkStatsHistory: bucketDuration=7200",
            "      st=1007200 rb=5000 rp=1 tb=0 tp=0 op=0",
            "  ident=[{type=0, ratType=20, subscriberId=310260..., metered=true, subId=1}] uid=1010137 set=DEFAULT tag=0x0",
            "    NetworkStatsHistory: bucketDuration=7200",
            "      st=1007200 rb=7 rp=1 tb=3 tp=1 op=0",
            "  ident=[{type=17, metered=false}] uid=10137 set=DEFAULT tag=0x0",
            "    NetworkStatsHistory: bucketDuration=7200",
            "      st=1007200 rb=777 rp=1 tb=0 tp=1 op=0",
            "UID tag stats:",
            "  ident=[{type=1, metered=false}] uid=10137 set=DEFAULT tag=0x5",
            "      st=1007200 rb=888 rp=1 tb=0 tp=1 op=0"};

    @Test
    public void addsUpByAppNetworkAndState() {
        Map<Integer, DataUsage.Usage> all = NetstatsDump.parse(Arrays.asList(DUMP), 0);
        assertEquals(2, all.size());
        DataUsage.Usage app = all.get(10137);
        assertEquals(6320, app.wifi);
        assertEquals(0, app.mobile);
        assertEquals(1320, app.background);
        // the same app in a work profile
        assertEquals(10, all.get(1010137).mobile);
        assertEquals(10, all.get(1010137).total());
    }

    @Test
    public void onlyCountsThePeriod() {
        // starts in the middle of the second bucket
        DataUsage.Usage app = NetstatsDump.parse(Arrays.asList(DUMP), 1010800_000L).get(10137);
        assertEquals(3100, app.wifi);
        assertEquals(600, app.background);
        assertEquals(0, NetstatsDump.parse(Arrays.asList(DUMP), 1014400_000L).get(10137).total());
    }

    @Test
    public void networkNamesOfOlderVersions() {
        Map<Integer, DataUsage.Usage> all = NetstatsDump.parse(Arrays.asList(
                "UID stats:",
                "  ident=[{type=WIFI, subType=COMBINED, networkId=\"home\"}] uid=10001 set=DEFAULT tag=0x0",
                "    NetworkStatsHistory: bucketDuration=7200",
                "      st=1000000 rb=1 rp=1 tb=2 tp=1 op=0",
                "  ident=[{type=MOBILE, subType=COMBINED, subscriberId=310260...}] uid=10001 set=FOREGROUND tag=0x0",
                "    NetworkStatsHistory: bucketDuration=7200",
                "      st=1000000 rb=10 rp=1 tb=20 tp=1 op=0"), 0);
        assertEquals(3, all.get(10001).wifi);
        assertEquals(30, all.get(10001).mobile);
    }

    @Test
    public void notAvailable() {
        assertNull(NetstatsDump.parse(Collections.emptyList(), 0));
        assertNull(NetstatsDump.parse(Collections.singletonList("Permission Denial: can't dump netstats"), 0));
    }
}
