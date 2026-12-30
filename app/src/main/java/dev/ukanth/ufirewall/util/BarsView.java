package dev.ukanth.ufirewall.util;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/**
 * A few bars side by side, the highest as high as the view; with labels, the value is written
 * above each bar and its label below.
 */
public class BarsView extends View {

    private final Paint bars = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] values = new int[0];
    private String[] labels;

    public BarsView(Context context, AttributeSet attrs) {
        super(context, attrs);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(12 * getResources().getDisplayMetrics().density
                * getResources().getConfiguration().fontScale);
    }

    /** @param labels one per value, or null for bars only */
    public void show(int[] values, String[] labels, int barColor, int textColor) {
        this.values = values;
        this.labels = labels;
        bars.setColor(barColor);
        text.setColor(textColor);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int n = values.length;
        if (n == 0) {
            return;
        }
        float dp = getResources().getDisplayMetrics().density;
        float line = labels != null ? text.getFontSpacing() + 2 * dp : 0;
        float bottom = getHeight() - line;
        float room = bottom - line;
        float slot = (getWidth() + 8 * dp) / n;
        int max = 1;
        for (int value : values) {
            max = Math.max(max, value);
        }
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = 0; i < n; i++) {
            float left = slot * (rtl ? n - 1 - i : i);
            float width = slot - 8 * dp;
            // a day without any is a thin line, one with a few is still higher than that
            float height = values[i] == 0 ? dp : Math.max(3 * dp, room * values[i] / max);
            canvas.drawRoundRect(left, bottom - height, left + width, bottom, dp, dp, bars);
            if (labels != null) {
                float center = left + width / 2;
                canvas.drawText(String.valueOf(values[i]), center, bottom - height - 4 * dp, text);
                canvas.drawText(labels[i], center, getHeight() - text.descent(), text);
            }
        }
    }
}
