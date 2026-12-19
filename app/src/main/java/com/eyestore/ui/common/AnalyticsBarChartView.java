package com.eyestore.ui.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import com.eyestore.R;
import com.eyestore.domain.rules.DashboardChartRules;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class AnalyticsBarChartView extends View {
    public static class BarEntry {
        public final String label;
        public final BigDecimal value;

        public BarEntry(String label, BigDecimal value) {
            this.label = label;
            this.value = value != null ? value : BigDecimal.ZERO;
        }
    }

    private final List<BarEntry> entries = new ArrayList<>();
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barMutedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF barRect = new RectF();

    public AnalyticsBarChartView(Context context) {
        super(context);
        init(context);
    }

    public AnalyticsBarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AnalyticsBarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        barPaint.setColor(ContextCompat.getColor(context, R.color.eyestore_chart_sage));
        barMutedPaint.setColor(ContextCompat.getColor(context, R.color.eyestore_chart_teal));
        gridPaint.setColor(ContextCompat.getColor(context, R.color.eyestore_chart_grid));
        gridPaint.setStrokeWidth(dp(1));

        labelPaint.setColor(ContextCompat.getColor(context, R.color.eyestore_muted));
        labelPaint.setTextSize(sp(11));
        labelPaint.setTextAlign(Paint.Align.CENTER);

        valuePaint.setColor(ContextCompat.getColor(context, R.color.eyestore_obsidian));
        valuePaint.setTextSize(sp(10));
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setFakeBoldText(true);
    }

    public void setEntries(List<BarEntry> data) {
        entries.clear();
        if (data != null) entries.addAll(data);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float padLeft = dp(12);
        float padRight = dp(12);
        float padTop = dp(24);
        float padBottom = dp(26);
        float chartW = Math.max(1f, w - padLeft - padRight);
        float chartH = Math.max(1f, h - padTop - padBottom);
        float baselineY = padTop + chartH;

        for (int i = 0; i <= 3; i++) {
            float y = padTop + (chartH * i / 3f);
            canvas.drawLine(padLeft, y, w - padRight, y, gridPaint);
        }

        if (entries.isEmpty()) {
            labelPaint.setTextSize(sp(12));
            canvas.drawText("Chưa có dữ liệu doanh thu", w / 2f, padTop + chartH / 2f, labelPaint);
            return;
        }

        double maxVal = 0d;
        for (BarEntry e : entries) {
            maxVal = Math.max(maxVal, e.value.doubleValue());
        }
        if (maxVal <= 0d) maxVal = 1d;

        int n = entries.size();
        float slotW = chartW / n;
        float barW = Math.min(dp(26), slotW * 0.54f);
        float corner = dp(6);

        for (int i = 0; i < n; i++) {
            BarEntry e = entries.get(i);
            double v = Math.max(0d, e.value.doubleValue());
            float ratio = (float) (v / maxVal);
            float barH = v > 0d ? Math.max(dp(6), chartH * ratio) : dp(2);
            float cx = padLeft + slotW * i + slotW / 2f;
            float left = cx - barW / 2f;
            float right = cx + barW / 2f;
            float top = baselineY - barH;

            barRect.set(left, top, right, baselineY);
            Paint p = (i == n - 1) ? barMutedPaint : barPaint;
            canvas.drawRoundRect(barRect, corner, corner, p);

            if (v > 0d) {
                String valText = DashboardChartRules.formatCompactVnd(e.value);
                canvas.drawText(valText, cx, Math.max(sp(11), top - dp(5)), valuePaint);
            }
            if (e.label != null) {
                canvas.drawText(e.label, cx, h - dp(6), labelPaint);
            }
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
