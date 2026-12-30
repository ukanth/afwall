package dev.ukanth.ufirewall.util;

import java.util.ArrayList;
import java.util.List;

/**
 * The last rule of each chain that stands in for the normal Wi-Fi / mobile chain while tethering.
 */
public final class TetherRules {

    private TetherRules() {
    }

    /**
     * Packets that are not tethering DHCP/DNS go on to the normal per-app rules. Without this rule
     * a chain returns to the main chain, which accepts them: no app is blocked while tethering.
     * Must be added after all other rules of these chains.
     */
    public static List<String> fallThrough(String chainName) {
        List<String> cmds = new ArrayList<>();
        cmds.add("-A " + chainName + "-wifi-tether -j " + chainName + "-wifi-fork");
        cmds.add("-A " + chainName + "-3g-tether -j " + chainName + "-3g-fork");
        // replaces the mobile chain, not the USB interface (that one is "-tether")
        cmds.add("-A " + chainName + "-usb-tether -j " + chainName + "-3g-fork");
        return cmds;
    }
}
