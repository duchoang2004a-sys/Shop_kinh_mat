package com.eyestore.ui.checkout;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import androidx.annotation.Nullable;
import com.eyestore.domain.rules.VietnamAddressCatalog;

import java.util.List;

public class VietnamInteractiveMapView extends View {
    public interface OnPinChangedListener {
        void onPinChanged(double lat, double lng, boolean withinVietnam, double distanceKm);
    }

    private static final double MIN_LNG = 100.5;
    private static final double MAX_LNG = 112.5;
    private static final double MIN_LAT = 7.5;
    private static final double MAX_LAT = 24.5;

    private double centerLat = 15.8;
    private double centerLng = 106.6;
    private float zoom = 1.15f;

    private double warehouseLat = 10.7745;
    private double warehouseLng = 106.7036;
    private double pinLat = 10.7769;
    private double pinLng = 106.7009;

    private final Paint seaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint landFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint landStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashedLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hubPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hubLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint warehousePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mainlandPath = new Path();

    private final ScaleGestureDetector scaleDetector;
    private OnPinChangedListener listener;

    private float downX;
    private float downY;
    private float lastX;
    private float lastY;
    private boolean draggingPin = false;
    private boolean movedSignificantly = false;

    public VietnamInteractiveMapView(Context context) {
        this(context, null);
    }

    public VietnamInteractiveMapView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public VietnamInteractiveMapView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        seaPaint.setColor(Color.parseColor("#EAF2F8"));
        seaPaint.setStyle(Paint.Style.FILL);

        gridPaint.setColor(Color.parseColor("#D4E4F1"));
        gridPaint.setStrokeWidth(1.5f);

        landFillPaint.setColor(Color.parseColor("#E3EFE7"));
        landFillPaint.setStyle(Paint.Style.FILL);

        landStrokePaint.setColor(Color.parseColor("#2D4F44"));
        landStrokePaint.setStrokeWidth(3f);
        landStrokePaint.setStyle(Paint.Style.STROKE);

        dashedLinePaint.setColor(Color.parseColor("#B45309"));
        dashedLinePaint.setStrokeWidth(3.5f);
        dashedLinePaint.setStyle(Paint.Style.STROKE);
        dashedLinePaint.setPathEffect(new DashPathEffect(new float[]{14f, 10f}, 0f));

        hubPaint.setColor(Color.parseColor("#2D4F44"));
        hubPaint.setStyle(Paint.Style.FILL);

        hubLabelPaint.setColor(Color.parseColor("#1F2937"));
        hubLabelPaint.setTextSize(26f);

        warehousePaint.setColor(Color.parseColor("#B45309"));
        warehousePaint.setStyle(Paint.Style.FILL);

        pinPaint.setColor(Color.parseColor("#15803D"));
        pinPaint.setStyle(Paint.Style.FILL);

        pinRingPaint.setColor(Color.WHITE);
        pinRingPaint.setStyle(Paint.Style.STROKE);
        pinRingPaint.setStrokeWidth(5f);

        badgeTextPaint.setColor(Color.parseColor("#2D4F44"));
        badgeTextPaint.setTextSize(28f);
        badgeTextPaint.setFakeBoldText(true);

        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                zoom = Math.max(0.8f, Math.min(8.0f, zoom * detector.getScaleFactor()));
                invalidate();
                return true;
            }
        });
    }

    public void setOnPinChangedListener(OnPinChangedListener listener) {
        this.listener = listener;
    }

    public void setWarehouseCoordinates(double lat, double lng) {
        this.warehouseLat = lat;
        this.warehouseLng = lng;
        invalidate();
    }

    public void setPinCoordinates(double lat, double lng, boolean recenter, boolean notify) {
        this.pinLat = Math.max(-85.0, Math.min(85.0, lat));
        this.pinLng = Math.max(-180.0, Math.min(180.0, lng));
        if (recenter) {
            this.centerLat = this.pinLat;
            this.centerLng = this.pinLng;
        }
        invalidate();
        if (notify) {
            notifyListener();
        }
    }

    public void zoomIn() {
        zoom = Math.min(8.0f, zoom * 1.45f);
        invalidate();
    }

    public void zoomOut() {
        zoom = Math.max(0.8f, zoom / 1.45f);
        invalidate();
    }

    public void resetToVietnam() {
        centerLat = 15.8;
        centerLng = 106.6;
        zoom = 1.15f;
        invalidate();
    }

    public double getPinLat() { return pinLat; }
    public double getPinLng() { return pinLng; }
    public float getZoom() { return zoom; }

    private void notifyListener() {
        if (listener != null) {
            boolean inside = VietnamAddressCatalog.isWithinVietnamServiceArea(pinLat, pinLng);
            double km = VietnamAddressCatalog.haversineKm(warehouseLat, warehouseLng, pinLat, pinLng);
            listener.onPinChanged(pinLat, pinLng, inside, km);
        }
    }

    private float projectX(double lng) {
        float w = Math.max(1, getWidth());
        double lngSpan = (MAX_LNG - MIN_LNG) / zoom;
        return (float) ((lng - (centerLng - lngSpan / 2.0)) / lngSpan * w);
    }

    private float projectY(double lat) {
        float h = Math.max(1, getHeight());
        double latSpan = (MAX_LAT - MIN_LAT) / zoom;
        return (float) ((1.0 - (lat - (centerLat - latSpan / 2.0)) / latSpan) * h);
    }

    private double unprojectLng(float x) {
        float w = Math.max(1, getWidth());
        double lngSpan = (MAX_LNG - MIN_LNG) / zoom;
        return (centerLng - lngSpan / 2.0) + (x / (double) w) * lngSpan;
    }

    private double unprojectLat(float y) {
        float h = Math.max(1, getHeight());
        double latSpan = (MAX_LAT - MIN_LAT) / zoom;
        return (centerLat - latSpan / 2.0) + (1.0 - (y / (double) h)) * latSpan;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        canvas.drawRect(0, 0, w, h, seaPaint);

        for (int lat = 8; lat <= 24; lat += 2) {
            float y = projectY(lat);
            canvas.drawLine(0, y, w, y, gridPaint);
        }
        for (int lng = 102; lng <= 112; lng += 2) {
            float x = projectX(lng);
            canvas.drawLine(x, 0, x, h, gridPaint);
        }

        double[][] poly = VietnamAddressCatalog.getMainlandPolygon();
        mainlandPath.reset();
        for (int i = 0; i < poly.length; i++) {
            float px = projectX(poly[i][1]);
            float py = projectY(poly[i][0]);
            if (i == 0) mainlandPath.moveTo(px, py);
            else mainlandPath.lineTo(px, py);
        }
        mainlandPath.close();
        canvas.drawPath(mainlandPath, landFillPaint);
        canvas.drawPath(mainlandPath, landStrokePaint);

        // Phu Quoc & Con Dao islands
        float pqX = projectX(103.97), pqY = projectY(10.22);
        canvas.drawCircle(pqX, pqY, 8f * Math.min(zoom, 3f), landFillPaint);
        canvas.drawCircle(pqX, pqY, 8f * Math.min(zoom, 3f), landStrokePaint);

        float cdX = projectX(106.60), cdY = projectY(8.68);
        canvas.drawCircle(cdX, cdY, 5f * Math.min(zoom, 3f), landFillPaint);
        canvas.drawCircle(cdX, cdY, 5f * Math.min(zoom, 3f), landStrokePaint);

        // Hub city pins
        List<VietnamAddressCatalog.ProvinceItem> provinces = VietnamAddressCatalog.getActiveProvinces();
        for (VietnamAddressCatalog.ProvinceItem p : provinces) {
            float px = projectX(p.centerLng);
            float py = projectY(p.centerLat);
            canvas.drawCircle(px, py, 7f, hubPaint);
            if (zoom >= 1.05f) {
                String shortLabel = p.name.replace("Thành phố ", "").replace("Tỉnh ", "");
                canvas.drawText(shortLabel, px + 10f, py + 8f, hubLabelPaint);
            }
        }

        // Sea label
        canvas.drawText("Biển Đông (Việt Nam)", projectX(109.2), projectY(14.0), hubLabelPaint);

        // Warehouse & geodesic straight line
        float whX = projectX(warehouseLng);
        float whY = projectY(warehouseLat);
        float pinX = projectX(pinLng);
        float pinY = projectY(pinLat);

        canvas.drawLine(whX, whY, pinX, pinY, dashedLinePaint);
        canvas.drawCircle(whX, whY, 13f, warehousePaint);
        canvas.drawCircle(whX, whY, 13f, pinRingPaint);
        canvas.drawText("Kho EyeStore", whX + 16f, whY - 10f, badgeTextPaint);

        boolean inside = VietnamAddressCatalog.isWithinVietnamServiceArea(pinLat, pinLng);
        pinPaint.setColor(inside ? Color.parseColor("#15803D") : Color.parseColor("#B91C1C"));
        canvas.drawCircle(pinX, pinY, 19f, pinPaint);
        canvas.drawCircle(pinX, pinY, 19f, pinRingPaint);
        canvas.drawCircle(pinX, pinY, 6f, pinRingPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        scaleDetector.onTouchEvent(event);
        if (event.getPointerCount() > 1) {
            draggingPin = false;
            return true;
        }

        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                downX = event.getX();
                downY = event.getY();
                lastX = downX;
                lastY = downY;
                movedSignificantly = false;
                float pinX = projectX(pinLng);
                float pinY = projectY(pinLat);
                double distPx = Math.hypot(downX - pinX, downY - pinY);
                draggingPin = distPx <= 64f;
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            case MotionEvent.ACTION_MOVE -> {
                float dx = event.getX() - lastX;
                float dy = event.getY() - lastY;
                if (Math.hypot(event.getX() - downX, event.getY() - downY) > 10f) {
                    movedSignificantly = true;
                }
                if (draggingPin) {
                    pinLat = Math.max(-85.0, Math.min(85.0, unprojectLat(event.getY())));
                    pinLng = Math.max(-180.0, Math.min(180.0, unprojectLng(event.getX())));
                    invalidate();
                    notifyListener();
                } else {
                    float w = Math.max(1, getWidth());
                    float h = Math.max(1, getHeight());
                    double lngSpan = (MAX_LNG - MIN_LNG) / zoom;
                    double latSpan = (MAX_LAT - MIN_LAT) / zoom;
                    centerLng = Math.max(95.0, Math.min(118.0, centerLng - (dx / w) * lngSpan));
                    centerLat = Math.max(4.0, Math.min(28.0, centerLat + (dy / h) * latSpan));
                    invalidate();
                }
                lastX = event.getX();
                lastY = event.getY();
                return true;
            }
            case MotionEvent.ACTION_UP -> {
                getParent().requestDisallowInterceptTouchEvent(false);
                if (!movedSignificantly && !scaleDetector.isInProgress()) {
                    pinLat = Math.max(-85.0, Math.min(85.0, unprojectLat(event.getY())));
                    pinLng = Math.max(-180.0, Math.min(180.0, unprojectLng(event.getX())));
                    invalidate();
                    notifyListener();
                }
                draggingPin = false;
                return true;
            }
        }
        return super.onTouchEvent(event);
    }
}
