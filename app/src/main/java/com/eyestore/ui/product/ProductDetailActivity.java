package com.eyestore.ui.product;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.eyestore.core.constants.ApiConstants;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.core.utils.ImageResourceMapper;
import com.eyestore.data.model.CartItemDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.CartRepository;
import com.eyestore.data.repository.CompareRepository;
import com.eyestore.data.repository.FavoriteRepository;
import com.eyestore.data.repository.RecentlyViewedManager;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivityProductDetailBinding;
import com.eyestore.domain.usecase.CheckGuestPurchaseAccessUseCase;
import com.eyestore.ui.checkout.CheckoutActivity;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.guest.GuestLoginPromptDialog;

import java.util.Set;

public class ProductDetailActivity extends AppCompatActivity {
    private ActivityProductDetailBinding binding;
    private ProductViewModel viewModel;
    private CartRepository cartRepository;
    private FavoriteRepository favoriteRepository;
    private CompareRepository compareRepository;
    private RecentlyViewedManager recentlyViewedManager;
    private final CheckGuestPurchaseAccessUseCase accessUseCase = new CheckGuestPurchaseAccessUseCase();

    private String productId;
    private ProductDto currentProduct;
    private int quantity = 1;
    private String pendingActionAfterLoad;
    private boolean isFavorite = false;
    private boolean isCompared = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProductDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        productId = getIntent() != null ? getIntent().getStringExtra(IntentKeys.EXTRA_PRODUCT_ID) : null;
        if (productId == null || productId.isBlank()) {
            Toast.makeText(this, "Không tìm thấy mã sản phẩm hợp lệ.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        int pendingQty = getIntent().getIntExtra(IntentKeys.EXTRA_PENDING_QTY, 1);
        if (pendingQty > 0) quantity = pendingQty;
        pendingActionAfterLoad = getIntent().getStringExtra(IntentKeys.EXTRA_PENDING_ACTION);

        viewModel = new ViewModelProvider(this).get(ProductViewModel.class);
        cartRepository = new CartRepository();
        favoriteRepository = new FavoriteRepository(this);
        compareRepository = new CompareRepository(this);
        recentlyViewedManager = new RecentlyViewedManager(this);

        ArrayAdapter<String> lensAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Tròng chuẩn không độ", "Chống ánh sáng xanh", "Cắt tròng cận theo đơn"}
        );
        binding.spinnerLensOption.setAdapter(lensAdapter);
        binding.txtQuantity.setText(String.valueOf(quantity));

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnQtyMinus.setOnClickListener(v -> {
            if (quantity > 1) {
                quantity--;
                binding.txtQuantity.setText(String.valueOf(quantity));
            }
        });
        binding.btnQtyPlus.setOnClickListener(v -> {
            int maxStock = currentProduct != null ? Math.max(1, currentProduct.availableQuantity) : 99;
            if (quantity < maxStock) {
                quantity++;
                binding.txtQuantity.setText(String.valueOf(quantity));
            }
        });

        binding.btnDetailFav.setOnClickListener(v -> {
            if (currentProduct == null) return;
            favoriteRepository.toggleFavorite(currentProduct, isFavorite, new RepoCallback<>() {
                @Override
                public void onSuccess(Boolean added) {
                    runOnUiThread(() -> {
                        isFavorite = Boolean.TRUE.equals(added);
                        updateActionButtons();
                        Toast.makeText(ProductDetailActivity.this,
                                isFavorite ? "Đã lưu yêu thích." : "Đã bỏ khỏi yêu thích.",
                                Toast.LENGTH_SHORT).show();
                    });
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    runOnUiThread(() -> Toast.makeText(ProductDetailActivity.this, message, Toast.LENGTH_SHORT).show());
                }
            });
        });

        binding.btnDetailCompare.setOnClickListener(v -> {
            if (currentProduct == null) return;
            CompareDialogHelper.handleAddOrToggleCompare(this, compareRepository, currentProduct, this::refreshStateBadges);
        });

        binding.btnAddToCart.setOnClickListener(v -> handlePurchaseAction(ApiConstants.ACTION_ADD_TO_CART));
        binding.btnBuyNow.setOnClickListener(v -> handlePurchaseAction(ApiConstants.ACTION_BUY_NOW));

        viewModel.getDetailState().observe(this, state -> {
            if (state == null) return;
            binding.progressDetail.setVisibility(state.status == UiState.Status.LOADING ? View.VISIBLE : View.GONE);
            if (state.status == UiState.Status.SUCCESS && state.data != null) {
                bindProduct(state.data);
                if (pendingActionAfterLoad != null) {
                    String act = pendingActionAfterLoad;
                    pendingActionAfterLoad = null;
                    handlePurchaseAction(act);
                }
            } else if (state.message != null) {
                binding.txtDetailError.setText(state.message);
                binding.txtDetailError.setVisibility(View.VISIBLE);
            }
        });

        viewModel.loadDetail(productId);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStateBadges();
    }

    private void bindProduct(ProductDto p) {
        currentProduct = p;
        recentlyViewedManager.recordView(p);
        ImageResourceMapper.loadProductImage(binding.imgProductDetail, p);

        binding.layoutGalleryThumbs.removeAllViews();
        if (p.images != null && p.images.size() > 1) {
            binding.layoutGalleryThumbs.setVisibility(View.VISIBLE);
            int sizePx = (int) (54 * getResources().getDisplayMetrics().density);
            int marginPx = (int) (8 * getResources().getDisplayMetrics().density);
            for (int i = 0; i < Math.min(5, p.images.size()); i++) {
                String url = p.images.get(i);
                ImageView thumb = new ImageView(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sizePx, sizePx);
                lp.setMarginEnd(marginPx);
                thumb.setLayoutParams(lp);
                thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                ImageResourceMapper.loadImageUrl(thumb, url, ImageResourceMapper.resolveProductDrawable(p));
                thumb.setOnClickListener(v -> ImageResourceMapper.loadImageUrl(
                        binding.imgProductDetail, url, ImageResourceMapper.resolveProductDrawable(p)));
                binding.layoutGalleryThumbs.addView(thumb);
            }
        } else {
            binding.layoutGalleryThumbs.setVisibility(View.GONE);
        }

        binding.txtProductName.setText(p.name);
        binding.txtBrandCategory.setText((p.brandName != null ? p.brandName : "") + " • "
                + (p.categoryName != null ? p.categoryName : ""));
        binding.txtSalePrice.setText(CurrencyUtils.formatVnd(p.salePrice));
        binding.txtOriginalPrice.setText(CurrencyUtils.formatVnd(p.originalPrice));
        binding.txtDescription.setText(p.description != null ? p.description : "");
        binding.txtBadge.setText(p.highlightBadge != null && !p.highlightBadge.isBlank()
                ? p.highlightBadge : ("-" + p.discountPercent + "%"));
        binding.txtStockStatus.setText(p.availableQuantity > 0
                ? "Còn " + p.availableQuantity + " chiếc sẵn kho"
                : "Tạm hết hàng");
        binding.txtSpecs.setText("Chất liệu: " + p.material
                + "\nKiểu gọng: " + p.frameStyle
                + "\nMàu sắc: " + p.color
                + "\nKích thước: " + p.frameSize
                + "\nTrọng lượng: " + p.weightGrams + "g");

        boolean inStock = p.availableQuantity > 0 && "ACTIVE".equals(p.status);
        binding.btnAddToCart.setEnabled(inStock);
        binding.btnBuyNow.setEnabled(inStock);
        refreshStateBadges();
    }

    private void refreshStateBadges() {
        if (productId == null) return;
        favoriteRepository.getFavoriteIds(new RepoCallback<>() {
            @Override
            public void onSuccess(Set<String> ids) {
                runOnUiThread(() -> {
                    isFavorite = ids.contains(productId);
                    updateActionButtons();
                });
            }
            @Override public void onError(String c, String m, boolean o) {}
        });
        compareRepository.getCompareIds(new RepoCallback<>() {
            @Override
            public void onSuccess(Set<String> ids) {
                runOnUiThread(() -> {
                    isCompared = ids.contains(productId);
                    updateActionButtons();
                });
            }
            @Override public void onError(String c, String m, boolean o) {}
        });
    }

    private void updateActionButtons() {
        binding.btnDetailFav.setText(isFavorite ? "♥ Đã thích" : "♡ Lưu");
        binding.btnDetailCompare.setText(isCompared ? "✓ Đang so sánh" : "+ So sánh");
    }

    private void handlePurchaseAction(String action) {
        if (currentProduct == null) return;
        SessionManager session = SessionManager.getInstance(this);
        CheckGuestPurchaseAccessUseCase.Result access =
                accessUseCase.checkAccess(session.isLoggedIn(), session.getPrimaryRole());

        String lens = binding.spinnerLensOption.getSelectedItem() != null
                ? binding.spinnerLensOption.getSelectedItem().toString() : "Standard";

        if (!access.allowed) {
            GuestLoginPromptDialog.newInstance(currentProduct.id, quantity, action, lens)
                    .show(getSupportFragmentManager(), "guest_prompt");
            return;
        }

        if (ApiConstants.ACTION_ADD_TO_CART.equals(action)) {
            cartRepository.addItem(currentProduct.id, quantity, lens, new RepoCallback<>() {
                @Override
                public void onSuccess(CartItemDto.CartPayload data) {
                    runOnUiThread(() -> Toast.makeText(ProductDetailActivity.this,
                            "Đã thêm vào giỏ hàng.", Toast.LENGTH_SHORT).show());
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    runOnUiThread(() -> {
                        binding.txtDetailError.setText(message);
                        binding.txtDetailError.setVisibility(View.VISIBLE);
                    });
                }
            });
        } else {
            cartRepository.addItem(currentProduct.id, quantity, lens, new RepoCallback<>() {
                @Override
                public void onSuccess(CartItemDto.CartPayload data) {
                    runOnUiThread(() -> {
                        Intent checkout = new Intent(ProductDetailActivity.this, CheckoutActivity.class);
                        checkout.putExtra(IntentKeys.EXTRA_PRODUCT_ID, currentProduct.id);
                        checkout.putExtra(IntentKeys.EXTRA_PENDING_QTY, quantity);
                        startActivity(checkout);
                    });
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    runOnUiThread(() -> {
                        binding.txtDetailError.setText(message);
                        binding.txtDetailError.setVisibility(View.VISIBLE);
                    });
                }
            });
        }
    }
}
