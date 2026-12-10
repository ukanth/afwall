package dev.ukanth.ufirewall.util;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DumpTextTest {

    private static String lines(int from, int to) {
        StringBuilder b = new StringBuilder();
        for (int i = from; i <= to; i++) {
            if (b.length() > 0) b.append('\n');
            b.append("line").append(i);
        }
        return b.toString();
    }

    @Test
    public void shortTextUnchanged() {
        DumpText.Capped c = DumpText.cap(lines(1, 3), 3, false);
        assertEquals(lines(1, 3), c.text);
        assertEquals(0, c.hidden);
        assertEquals(0, DumpText.cap(null, 3, false).hidden);
    }

    @Test
    public void keepsFirstLines() {
        DumpText.Capped c = DumpText.cap(lines(1, 10), 4, false);
        assertEquals(lines(1, 4), c.text);
        assertEquals(6, c.hidden);
    }

    @Test
    public void keepsLastLines() {
        DumpText.Capped c = DumpText.cap(lines(1, 10), 4, true);
        assertEquals(lines(7, 10), c.text);
        assertEquals(6, c.hidden);
    }
}
