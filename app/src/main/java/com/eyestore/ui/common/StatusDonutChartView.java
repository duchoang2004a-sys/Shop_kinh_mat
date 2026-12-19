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

import java.util.ArrayList;
import java.util.List;

public class StatusDonutChartView extends View {
    public static class Slice {
        public final String label;
        public final long count;
        public final int colorRes;

        public Slice(String label, long count, int colorRes) {
            this.label = label;
            this.count = count;
            this.colorRes = colorRes;
        }
    }

    private final List<Slice> slices = new ArrayList<>();
    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerNumPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerSubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint legendPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    public StatusDonutChartView(Context context) {
        super(context);
        init(context);
    }

    public StatusDonutChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public StatusDonutChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.BUTT);

        bgRingPaint.setStyle(Paint.Style.STROKE);
        bgRingPaint.setColor(ContextCompat.getColor(context, R.color.eyestore_chart_grid));

        centerNumPaint.setColor(ContextCompat.getColor(context, R.color.eyestore_obsidian));
        centerNumPaint.setTextSize(sp(18));
        centerNumPaint.setTextAlign(Paint.Align.CENTER);
        centerNumPaint.setFakeBoldText(true);

        centerSubPaint.setColor(ContextCompat.getColor(context, R.color.eyestore_muted));
        centerSubPaint.setTextSize(sp(11));
        centerSubPaint.setTextAlign(Paint.Align.CENTER);

        legendPaint.setColor(ContextCompat.getColor(context, R.color.eyestore_obsidian));
        legendPaint.setTextSize(sp(11));
    }

    public void setSlices(List<Slice> items) {
        slices.clear();
        if (items != null) slices.addAll(items);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        long total = 0;
        for (Slice s : slices) total += Math.max(0L, s.count);

        float diameter = Math.min(w * 0.40f, h - dp(16));
        diameter = Math.max(dp(96), Math.min(diameter, dp(148)));
        float stroke = dp(18);
        arcPaint.setStrokeWidth(stroke);
        bgRingPaint.setStrokeWidth(stroke);

        float cx = dp(12) + diameter / 2f;
        float cy = h / 2f;
        float r = (diameter - stroke) / 2f;
        oval.set(cx - r, cy - r, cx + r, cy + r);

        canvas.drawArc(oval, 0, 360, false, bgRingPaint);

        if (total > 0) {
            float startAngle = -90f;
            for (Slice s : slices) {
                if (s.count <= 0) continue;
                float sweep = (s.count * 360f) / total;
                arcPaint.setColor(ContextCompat.getColor(getContext(), s.colorRes));
                canvas.drawArc(oval, startAngle, Math.max(2f, sweep - 1.5f), false, arcPaint);
                startAngle += sweep;
            }
        }

        canvas.drawText(String.valueOf(total), cx, cy + dp(3), centerNumPaint);
        canvas.drawText("đơn", cx, cy + dp(17), centerSubPaint);

        float legendX = cx + diameter / 2f + dp(18);
        float availW = w - legendX - dp(8);
        if (availW < dp(60)) return;

        int shown = Math.min(slices.size(), 6);
        float rowH = dp(20);
        float startY = Math.max(dp(18), cy - (shown * rowH) / 2f + dp(10));

        for (int i = 0; i < shown; i++) {
            Slice s = slices.get(i);
            float y = startY + i * rowH;
            dotPaint.setColor(ContextCompat.getColor(getContext(), s.colorRes));
            canvas.drawCircle(legendX + dp(4), y - dp(4), dp(4.5f), dotPaint);
            int pct = DashboardChartRules.calculateSlicePercent(s.count, total);
            String txt = s.label + ": " + s.count + (total > 0 ? " (" + pct + "%)" : "");
            canvas.drawText(txt, legendX + dp(14), y, legendPaint);
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
