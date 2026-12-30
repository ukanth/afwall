package dev.ukanth.ufirewall.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;

public class TetherRulesTest {

    @Test
    public void everyTetherChainContinuesToThePerAppRules() {
        // -usb-tether was missing: blocked apps could use mobile data during USB tethering
        assertEquals(Arrays.asList(
                "-A afwall-wifi-tether -j afwall-wifi-fork",
                "-A afwall-3g-tether -j afwall-3g-fork",
                "-A afwall-usb-tether -j afwall-3g-fork"),
                TetherRules.fallThrough("afwall"));
    }
}
