package com.eyestore.core.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import androidx.annotation.DrawableRes;
import com.eyestore.BuildConfig;
import com.eyestore.R;
import com.eyestore.data.model.ProductDto;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ImageResourceMapper {
    private static final int MAX_DECODE_DIM = 720;
    private static final ExecutorService IMAGE_EXECUTOR = Executors.newFixedThreadPool(4);
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> MEMORY_CACHE = new LruCache<>(32);

    private ImageResourceMapper() {}

    @DrawableRes
    public static int resolveProductDrawable(ProductDto product) {
        if (product == null) return R.drawable.img_product_titanium_round;
        String hint = ((product.images != null && !product.images.isEmpty()) ? product.images.get(0) : "")
                + " " + (product.frameStyle != null ? product.frameStyle : "")
                + " " + (product.name != null ? product.name : "");
        return resolveDrawableByHint(hint);
    }

    @DrawableRes
    public static int resolveDrawableByHint(String hint) {
        String lower = hint != null ? hint.toLowerCase() : "";
        if (lower.contains("aviator") || lower.contains("ram") || lower.contains("râm")) {
            return R.drawable.img_product_aviator_sun;
        }
        if (lower.contains("cat_eye") || lower.contains("cat-eye") || lower.contains("oval") || lower.contains("champagne")) {
            return R.drawable.img_product_cat_eye_pearl;
        }
        if (lower.contains("acetate") || lower.contains("square") || lower.contains("vuong") || lower.contains("vuông")) {
            return R.drawable.img_product_acetate_square;
        }
        return R.drawable.img_product_titanium_round;
    }

    public static void loadProductImage(ImageView target, ProductDto product) {
        if (target == null) return;
        int fallback = resolveProductDrawable(product);
        String primaryUrl = (product != null && product.images != null && !product.images.isEmpty())
                ? product.images.get(0) : null;
        loadImageUrl(target, primaryUrl, fallback);
    }

    public static void loadImageUrl(ImageView target, String rawUrl, @DrawableRes int fallbackRes) {
        if (target == null) return;
        String trimmed = rawUrl != null ? rawUrl.trim() : "";
        if (trimmed.isEmpty() || trimmed.startsWith("/assets/images/")) {
            target.setTag(null);
            target.setImageResource(trimmed.isEmpty() ? fallbackRes : resolveDrawableByHint(trimmed));
            return;
        }

        String resolvedUrl = resolveFullUrl(trimmed);
        if (resolvedUrl == null) {
            target.setTag(null);
            target.setImageResource(fallbackRes);
            return;
        }

        Bitmap cached = MEMORY_CACHE.get(resolvedUrl);
        if (cached != null && !cached.isRecycled()) {
            target.setTag(resolvedUrl);
            target.setImageBitmap(cached);
            return;
        }

        target.setTag(resolvedUrl);
        target.setImageResource(fallbackRes);
        IMAGE_EXECUTOR.execute(() -> {
            Bitmap loaded = fetchBitmap(target.getContext(), resolvedUrl);
            if (loaded != null) {
                MEMORY_CACHE.put(resolvedUrl, loaded);
                MAIN_HANDLER.post(() -> {
                    Object tag = target.getTag();
                    if (resolvedUrl.equals(tag)) {
                        target.setImageBitmap(loaded);
                    }
                });
            }
        });
    }

    public static void loadLocalUri(ImageView target, Uri uri, @DrawableRes int fallbackRes) {
        if (target == null || uri == null) return;
        String key = uri.toString();
        target.setTag(key);
        IMAGE_EXECUTOR.execute(() -> {
            Bitmap loaded = decodeUriBitmap(target.getContext(), uri);
            if (loaded != null) {
                MAIN_HANDLER.post(() -> {
                    if (key.equals(target.getTag())) {
                        target.setImageBitmap(loaded);
                    }
                });
            } else {
                MAIN_HANDLER.post(() -> {
                    if (key.equals(target.getTag())) {
                        target.setImageResource(fallbackRes);
                    }
                });
            }
        });
    }

    public static String resolveFullUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) return null;
        String t = rawUrl.trim();
        if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("content://") || t.startsWith("file://")) {
            return t;
        }
        if (t.startsWith("/")) {
            String base = BuildConfig.API_BASE_URL;
            if (base.endsWith("/")) {
                base = base.substring(0, base.length() - 1);
            }
            return base + t;
        }
        return null;
    }

    private static Bitmap fetchBitmap(Context context, String urlStr) {
        if (urlStr.startsWith("content://") || urlStr.startsWith("file://")) {
            return decodeUriBitmap(context, Uri.parse(urlStr));
        }
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(8000);
            conn.setDoInput(true);
            conn.connect();
            if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return null;
            }
            try (InputStream in = conn.getInputStream()) {
                byte[] bytes = readAllBytes(in, 6 * 1024 * 1024);
                return decodeSampledBitmap(bytes);
            }
        } catch (Exception ignored) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static Bitmap decodeUriBitmap(Context context, Uri uri) {
        if (context == null || uri == null) return null;
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            byte[] bytes = readAllBytes(in, 8 * 1024 * 1024);
            return decodeSampledBitmap(bytes);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Bitmap decodeSampledBitmap(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        int inSampleSize = 1;
        while ((bounds.outHeight / inSampleSize) > MAX_DECODE_DIM
                || (bounds.outWidth / inSampleSize) > MAX_DECODE_DIM) {
            inSampleSize *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = Math.max(1, inSampleSize);
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opts);
    }

    private static byte[] readAllBytes(InputStream in, int maxBytes) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) {
                throw new IllegalArgumentException("Image exceeds limit");
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }
}
