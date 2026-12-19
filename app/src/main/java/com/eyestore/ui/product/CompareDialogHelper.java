package com.eyestore.ui.product;

import android.content.Context;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.CompareRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.domain.rules.CompareManager;

import java.util.List;

public final class CompareDialogHelper {
    private CompareDialogHelper() {}

    public static void handleAddOrToggleCompare(
            Context context,
            CompareRepository compareRepository,
            ProductDto product,
            @Nullable Runnable onUpdated
    ) {
        if (context == null || product == null || product.id == null) return;
        compareRepository.getItems(new RepoCallback<>() {
            @Override
            public void onSuccess(List<ProductDto> current) {
                if (context instanceof android.app.Activity act && act.isFinishing()) return;
                Runnable uiAction = () -> {
                    for (ProductDto existing : current) {
                        if (product.id.equals(existing.id)) {
                            compareRepository.removeProduct(product.id, new RepoCallback<>() {
                                @Override
                                public void onSuccess(List<ProductDto> data) {
                                    postUpdate(context, "Đã bỏ khỏi so sánh.", onUpdated);
                                }
                                @Override
                                public void onError(String c, String m, boolean o) {}
                            });
                            return;
                        }
                    }
                    compareRepository.addOrCheckCompare(product, new RepoCallback<>() {
                        @Override
                        public void onSuccess(CompareManager.AddResult result) {
                            postOnUi(context, () -> {
                                if (result.status == CompareManager.AddStatus.FULL_NEEDS_REPLACE) {
                                    showReplaceDialog(context, compareRepository, current, product, onUpdated);
                                } else {
                                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show();
                                    if (onUpdated != null) onUpdated.run();
                                }
                            });
                        }
                        @Override
                        public void onError(String c, String m, boolean o) {}
                    });
                };
                postOnUi(context, uiAction);
            }

            @Override
            public void onError(String c, String m, boolean o) {}
        });
    }

    private static void showReplaceDialog(
            Context context,
            CompareRepository repo,
            List<ProductDto> current,
            ProductDto replacement,
            @Nullable Runnable onUpdated
    ) {
        String[] labels = new String[current.size()];
        for (int i = 0; i < current.size(); i++) {
            labels[i] = "Thay thế: " + current.get(i).name;
        }
        new AlertDialog.Builder(context)
                .setTitle("So sánh tối đa 3 mẫu kính")
                .setItems(labels, (dialog, which) -> {
                    ProductDto old = current.get(which);
                    repo.replaceItem(old.id, replacement, new RepoCallback<>() {
                        @Override
                        public void onSuccess(List<ProductDto> data) {
                            postUpdate(context, "Đã thay thế sản phẩm trong so sánh.", onUpdated);
                        }
                        @Override
                        public void onError(String c, String m, boolean o) {}
                    });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private static void postUpdate(Context context, String msg, @Nullable Runnable onUpdated) {
        postOnUi(context, () -> {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show();
            if (onUpdated != null) onUpdated.run();
        });
    }

    private static void postOnUi(Context context, Runnable r) {
        if (context instanceof android.app.Activity act) {
            act.runOnUiThread(r);
        }
    }
}
