package com.eyestore.ui.seller;

import android.content.ClipData;
import android.content.ClipDescription;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.DragEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.eyestore.R;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.utils.CurrencyUtils;
import com.eyestore.core.utils.ImageResourceMapper;
import com.eyestore.data.model.CatalogMetadataDto;
import com.eyestore.data.model.ProductClassificationDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.model.UploadedImageDto;
import com.eyestore.data.repository.ProductRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.databinding.ActivitySellerProductFormBinding;
import com.eyestore.domain.rules.ProductFormRules;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SellerProductFormActivity extends AppCompatActivity {
    private ActivitySellerProductFormBinding binding;
    private ProductRepository productRepository;
    private String editingProductId;
    private String pendingCategoryId;
    private String pendingBrandId;
    private int existingReservedQty = 0;
    private boolean isBusy = false;
    private boolean isUploadingImage = false;
    private Uri pendingLocalPreviewUri = null;
    private String uploadedImageMetaLabel = null;

    private final List<String> categoryIds = new ArrayList<>();
    private final List<String> categoryNames = new ArrayList<>();
    private final List<String> brandIds = new ArrayList<>();
    private final List<String> brandNames = new ArrayList<>();
    private final List<String> statusOptions = List.of("ACTIVE", "INACTIVE");

    private final ActivityResultLauncher<String> primaryImagePicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    handleSelectedImageUri(uri, true);
                }
            }
    );

    private final ActivityResultLauncher<String> galleryImagePicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    handleSelectedImageUri(uri, false);
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySellerProductFormBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        productRepository = new ProductRepository(this);

        editingProductId = getIntent() != null ? getIntent().getStringExtra(IntentKeys.EXTRA_PRODUCT_ID) : null;
        if (editingProductId != null && !editingProductId.isBlank()) {
            binding.txtProductFormTitle.setText("Chỉnh sửa sản phẩm kính");
        }

        binding.btnProductFormBack.setOnClickListener(v -> finish());
        setupDefaultCatalogOptions();
        setupImagePickerAndDragDrop();
        setupLivePreviewWatchers();
        loadCatalogMetadata();

        binding.radioClassificationMode.setOnCheckedChangeListener((group, checkedId) -> {
            boolean autoMode = checkedId == R.id.rb_mode_auto;
            binding.layoutAutoClassify.setVisibility(autoMode ? View.VISIBLE : View.GONE);
        });

        binding.btnAutoClassify.setOnClickListener(v -> runAutoClassification());
        binding.btnSaveProduct.setOnClickListener(v -> saveProduct());

        if (editingProductId != null && !editingProductId.isBlank()) {
            loadProductForEdit(editingProductId);
        } else {
            refreshMiniPreview();
        }
    }

    private void setupImagePickerAndDragDrop() {
        binding.layoutImageDropzone.setOnClickListener(v -> primaryImagePicker.launch("image/*"));
        binding.btnPickPrimaryImage.setOnClickListener(v -> primaryImagePicker.launch("image/*"));
        binding.btnPickGalleryImage.setOnClickListener(v -> galleryImagePicker.launch("image/*"));
        binding.btnClearPrimaryImage.setOnClickListener(v -> {
            pendingLocalPreviewUri = null;
            uploadedImageMetaLabel = null;
            binding.edtPrimaryImage.setText("");
            binding.txtImageUploadStatus.setText("Đã xóa ảnh chọn — sẽ dùng ảnh mẫu chuẩn nếu không tải ảnh mới.");
            binding.btnClearPrimaryImage.setVisibility(View.GONE);
            refreshMiniPreview();
        });

        binding.layoutImageDropzone.setOnDragListener((v, event) -> {
            switch (event.getAction()) {
                case DragEvent.ACTION_DRAG_STARTED -> {
                    ClipDescription desc = event.getClipDescription();
                    return desc == null
                            || desc.hasMimeType("image/*")
                            || desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_URILIST)
                            || desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN);
                }
                case DragEvent.ACTION_DRAG_ENTERED -> {
                    binding.layoutImageDropzone.setBackgroundResource(R.drawable.bg_dropzone_active);
                    binding.txtDropzoneTitle.setText("Thả ảnh vào đây để tải lên ngay!");
                    return true;
                }
                case DragEvent.ACTION_DRAG_EXITED, DragEvent.ACTION_DRAG_ENDED -> {
                    binding.layoutImageDropzone.setBackgroundResource(R.drawable.bg_dropzone_box);
                    binding.txtDropzoneTitle.setText("Kéo & thả ảnh vào khung này hoặc chạm để chọn");
                    return true;
                }
                case DragEvent.ACTION_DROP -> {
                    binding.layoutImageDropzone.setBackgroundResource(R.drawable.bg_dropzone_box);
                    binding.txtDropzoneTitle.setText("Kéo & thả ảnh vào khung này hoặc chạm để chọn");
                    try {
                        requestDragAndDropPermissions(event);
                    } catch (Exception ignored) {}

                    ClipData clip = event.getClipData();
                    if (clip == null || clip.getItemCount() == 0) return false;

                    boolean handled = false;
                    boolean needPrimary = textOf(binding.edtPrimaryImage).isEmpty();
                    for (int i = 0; i < clip.getItemCount(); i++) {
                        ClipData.Item item = clip.getItemAt(i);
                        if (item.getUri() != null) {
                            handleSelectedImageUri(item.getUri(), i == 0 && needPrimary || (i == 0 && clip.getItemCount() == 1));
                            handled = true;
                        } else if (item.getText() != null) {
                            String droppedText = item.getText().toString().trim();
                            if (droppedText.startsWith("http://") || droppedText.startsWith("https://") || droppedText.startsWith("/")) {
                                binding.edtPrimaryImage.setText(droppedText);
                                pendingLocalPreviewUri = null;
                                uploadedImageMetaLabel = "URL kéo thả";
                                binding.txtImageUploadStatus.setText("Đã nhận đường dẫn ảnh kéo thả.");
                                binding.btnClearPrimaryImage.setVisibility(View.VISIBLE);
                                refreshMiniPreview();
                                handled = true;
                                break;
                            }
                        }
                    }
                    if (!handled) {
                        Toast.makeText(this, "Vui lòng kéo thả tệp hình ảnh (JPG/PNG/WEBP).", Toast.LENGTH_SHORT).show();
                    }
                    return handled;
                }
                default -> {
                    return false;
                }
            }
        });
    }

    private void handleSelectedImageUri(Uri uri, boolean asPrimary) {
        if (isUploadingImage) {
            Toast.makeText(this, "Đang tải ảnh trước đó lên máy chủ, vui lòng chờ giây lát.", Toast.LENGTH_SHORT).show();
            return;
        }
        binding.txtProductFormError.setVisibility(View.GONE);
        isUploadingImage = true;
        binding.progressImageUpload.setVisibility(View.VISIBLE);
        binding.btnPickPrimaryImage.setEnabled(false);
        binding.btnPickGalleryImage.setEnabled(false);
        binding.txtImageUploadStatus.setText("Đang tải ảnh lên máy chủ...");

        if (asPrimary) {
            pendingLocalPreviewUri = uri;
            uploadedImageMetaLabel = "Đang tải ảnh lên...";
            ImageResourceMapper.loadLocalUri(binding.imgPreviewThumb, uri, R.drawable.img_product_titanium_round);
            binding.txtPreviewImageMeta.setText(uploadedImageMetaLabel);
        }

        productRepository.uploadProductImage(this, uri, new RepoCallback<>() {
            @Override
            public void onSuccess(UploadedImageDto data) {
                runOnUiThread(() -> {
                    isUploadingImage = false;
                    binding.progressImageUpload.setVisibility(View.GONE);
                    binding.btnPickPrimaryImage.setEnabled(true);
                    binding.btnPickGalleryImage.setEnabled(true);
                    if (data == null || data.url == null) return;

                    String sizeLabel = ProductFormRules.formatFileSizeLabel(data.sizeBytes);
                    String fileLabel = data.fileName != null ? data.fileName : "image";
                    if (asPrimary) {
                        binding.edtPrimaryImage.setText(data.url);
                        uploadedImageMetaLabel = fileLabel + (sizeLabel.isEmpty() ? "" : " • " + sizeLabel);
                        binding.txtImageUploadStatus.setText("Đã tải ảnh chính: " + uploadedImageMetaLabel);
                        binding.btnClearPrimaryImage.setVisibility(View.VISIBLE);
                    } else {
                        String existingGallery = textOf(binding.edtGalleryImages);
                        String updatedGallery = existingGallery.isEmpty()
                                ? data.url
                                : existingGallery + ", " + data.url;
                        binding.edtGalleryImages.setText(updatedGallery);
                        binding.txtImageUploadStatus.setText("Đã thêm ảnh phụ: " + fileLabel
                                + (sizeLabel.isEmpty() ? "" : " (" + sizeLabel + ")"));
                    }
                    refreshMiniPreview();
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    isUploadingImage = false;
                    binding.progressImageUpload.setVisibility(View.GONE);
                    binding.btnPickPrimaryImage.setEnabled(true);
                    binding.btnPickGalleryImage.setEnabled(true);
                    binding.txtImageUploadStatus.setText("Tải ảnh thất bại: " + message);
                    if (asPrimary) {
                        pendingLocalPreviewUri = null;
                        uploadedImageMetaLabel = null;
                        refreshMiniPreview();
                    }
                    showError(message);
                });
            }
        });
    }

    private void setupLivePreviewWatchers() {
        TextWatcher previewWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                updateDiscountPreview();
                refreshMiniPreview();
            }
        };
        binding.edtSku.addTextChangedListener(previewWatcher);
        binding.edtName.addTextChangedListener(previewWatcher);
        binding.edtOriginalPrice.addTextChangedListener(previewWatcher);
        binding.edtSalePrice.addTextChangedListener(previewWatcher);
        binding.edtStock.addTextChangedListener(previewWatcher);
        binding.edtMaterial.addTextChangedListener(previewWatcher);
        binding.edtFrameStyle.addTextChangedListener(previewWatcher);
        binding.edtColor.addTextChangedListener(previewWatcher);
        binding.edtWeightGrams.addTextChangedListener(previewWatcher);
        binding.edtHighlightBadge.addTextChangedListener(previewWatcher);
        binding.edtPrimaryImage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                String currentUrl = textOf(binding.edtPrimaryImage);
                if (currentUrl.isEmpty()) {
                    pendingLocalPreviewUri = null;
                    uploadedImageMetaLabel = null;
                    binding.btnClearPrimaryImage.setVisibility(View.GONE);
                } else {
                    binding.btnClearPrimaryImage.setVisibility(View.VISIBLE);
                }
                refreshMiniPreview();
            }
        });

        AdapterView.OnItemSelectedListener spinnerWatcher = new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                refreshMiniPreview();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        };
        binding.spinnerCategory.setOnItemSelectedListener(spinnerWatcher);
        binding.spinnerBrand.setOnItemSelectedListener(spinnerWatcher);
        binding.spinnerStatus.setOnItemSelectedListener(spinnerWatcher);
    }

    private void refreshMiniPreview() {
        String name = textOf(binding.edtName);
        binding.txtPreviewName.setText(name.isEmpty() ? "Tên sản phẩm kính mới" : name);

        String sku = textOf(binding.edtSku);
        int catPos = Math.max(0, binding.spinnerCategory.getSelectedItemPosition());
        int brandPos = Math.max(0, binding.spinnerBrand.getSelectedItemPosition());
        int statusPos = Math.max(0, binding.spinnerStatus.getSelectedItemPosition());
        String catName = catPos < categoryNames.size() ? categoryNames.get(catPos) : "Kính mắt";
        String brandName = brandPos < brandNames.size() ? brandNames.get(brandPos) : "EyeStore";
        String status = statusPos < statusOptions.size() ? statusOptions.get(statusPos) : "ACTIVE";

        binding.txtPreviewSkuCat.setText((sku.isEmpty() ? "Chưa có SKU" : sku) + " • " + catName + " • " + brandName);
        binding.txtPreviewStatus.setText(status);
        binding.txtPreviewStatus.setTextColor(getColor("ACTIVE".equals(status) ? R.color.eyestore_sage : R.color.eyestore_muted));

        BigDecimal orig = parseDecimalOrNull(textOf(binding.edtOriginalPrice));
        BigDecimal sale = parseDecimalOrNull(textOf(binding.edtSalePrice));
        int discountPct = ProductFormRules.computeDiscountPercent(orig, sale);
        if (sale != null && sale.compareTo(BigDecimal.ZERO) > 0) {
            binding.txtPreviewPrice.setText(CurrencyUtils.formatVnd(sale));
        } else {
            binding.txtPreviewPrice.setText("0 đ");
        }
        if (orig != null && sale != null && orig.compareTo(sale) > 0) {
            binding.txtPreviewOriginalPrice.setText(CurrencyUtils.formatVnd(orig));
            binding.txtPreviewOriginalPrice.setPaintFlags(
                    binding.txtPreviewOriginalPrice.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            binding.txtPreviewOriginalPrice.setVisibility(View.VISIBLE);
        } else {
            binding.txtPreviewOriginalPrice.setVisibility(View.GONE);
        }

        String badge = textOf(binding.edtHighlightBadge);
        if (!badge.isEmpty()) {
            binding.txtPreviewBadge.setText(badge);
            binding.txtPreviewBadge.setVisibility(View.VISIBLE);
        } else if (discountPct > 0) {
            binding.txtPreviewBadge.setText("-" + discountPct + "%");
            binding.txtPreviewBadge.setVisibility(View.VISIBLE);
        } else {
            binding.txtPreviewBadge.setText("Mới");
            binding.txtPreviewBadge.setVisibility(View.VISIBLE);
        }

        int weight = parseIntOrDefault(textOf(binding.edtWeightGrams), 15);
        int stock = parseIntOrDefault(textOf(binding.edtStock), 0);
        binding.txtPreviewSpecs.setText(ProductFormRules.formatCompactSpecs(
                textOf(binding.edtMaterial),
                textOf(binding.edtFrameStyle),
                textOf(binding.edtColor),
                weight,
                stock
        ));

        String primaryImage = textOf(binding.edtPrimaryImage);
        if (pendingLocalPreviewUri != null) {
            ImageResourceMapper.loadLocalUri(binding.imgPreviewThumb, pendingLocalPreviewUri,
                    ImageResourceMapper.resolveDrawableByHint(textOf(binding.edtFrameStyle) + " " + name));
            binding.txtPreviewImageMeta.setText(uploadedImageMetaLabel != null ? uploadedImageMetaLabel : "Ảnh vừa chọn");
        } else if (!primaryImage.isEmpty()) {
            ImageResourceMapper.loadImageUrl(binding.imgPreviewThumb, primaryImage,
                    ImageResourceMapper.resolveDrawableByHint(primaryImage + " " + textOf(binding.edtFrameStyle) + " " + name));
            if (uploadedImageMetaLabel != null) {
                binding.txtPreviewImageMeta.setText(uploadedImageMetaLabel);
            } else if (primaryImage.startsWith("/uploads/")) {
                binding.txtPreviewImageMeta.setText("Ảnh đã tải lên");
            } else if (primaryImage.startsWith("/assets/")) {
                binding.txtPreviewImageMeta.setText("Ảnh mẫu sẵn");
            } else {
                binding.txtPreviewImageMeta.setText("Ảnh từ URL");
            }
        } else {
            binding.imgPreviewThumb.setTag(null);
            binding.imgPreviewThumb.setImageResource(
                    ImageResourceMapper.resolveDrawableByHint(textOf(binding.edtFrameStyle) + " " + name));
            binding.txtPreviewImageMeta.setText("Ảnh mặc định");
        }
    }

    private BigDecimal parseDecimalOrNull(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int parseIntOrDefault(String raw, int fallback) {
        if (raw == null || raw.isEmpty()) return fallback;
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void setupDefaultCatalogOptions() {
        categoryIds.clear();
        categoryIds.add("cat_prescription");
        categoryIds.add("cat_bluelight");
        categoryIds.add("cat_sunglasses");
        categoryIds.add("cat_fashion");
        categoryNames.clear();
        categoryNames.addAll(List.of("Kính cận", "Kính chống ánh sáng xanh", "Kính râm", "Kính thời trang"));
        binding.spinnerCategory.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, categoryNames
        ));

        brandIds.clear();
        brandIds.add("brand_kyoto");
        brandIds.add("brand_milano");
        brandIds.add("brand_nordic");
        brandNames.clear();
        brandNames.addAll(List.of("Kyoto Atelier", "Milano Optical", "Nordic Optics"));
        binding.spinnerBrand.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, brandNames
        ));

        binding.spinnerStatus.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item,
                List.of("ACTIVE (Đang bán)", "INACTIVE (Tạm ẩn)")
        ));
    }

    private void loadCatalogMetadata() {
        productRepository.getCatalogMetadata(new RepoCallback<>() {
            @Override
            public void onSuccess(CatalogMetadataDto data) {
                runOnUiThread(() -> {
                    if (data == null) return;
                    if (data.categories != null && !data.categories.isEmpty()) {
                        categoryIds.clear();
                        categoryNames.clear();
                        for (CatalogMetadataDto.CategoryItem c : data.categories) {
                            categoryIds.add(c.id);
                            categoryNames.add(c.name);
                        }
                        binding.spinnerCategory.setAdapter(new ArrayAdapter<>(
                                SellerProductFormActivity.this,
                                android.R.layout.simple_spinner_dropdown_item,
                                categoryNames
                        ));
                        applyPendingSelections();
                    }
                    if (data.brands != null && !data.brands.isEmpty()) {
                        brandIds.clear();
                        brandNames.clear();
                        for (CatalogMetadataDto.BrandItem b : data.brands) {
                            brandIds.add(b.id);
                            brandNames.add(b.name);
                        }
                        binding.spinnerBrand.setAdapter(new ArrayAdapter<>(
                                SellerProductFormActivity.this,
                                android.R.layout.simple_spinner_dropdown_item,
                                brandNames
                        ));
                        applyPendingSelections();
                    }
                    refreshMiniPreview();
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {}
        });
    }

    private void applyPendingSelections() {
        if (pendingCategoryId != null) {
            int catIdx = categoryIds.indexOf(pendingCategoryId);
            if (catIdx >= 0) binding.spinnerCategory.setSelection(catIdx);
        }
        if (pendingBrandId != null) {
            int brandIdx = brandIds.indexOf(pendingBrandId);
            if (brandIdx >= 0) binding.spinnerBrand.setSelection(brandIdx);
        }
    }

    private void loadProductForEdit(String id) {
        setBusy(true);
        productRepository.getProductDetail(id, false, new RepoCallback<>() {
            @Override
            public void onSuccess(ProductDto p) {
                runOnUiThread(() -> {
                    setBusy(false);
                    if (p == null) return;
                    pendingCategoryId = p.categoryId;
                    pendingBrandId = p.brandId;
                    existingReservedQty = p.reservedQuantity;

                    binding.edtSku.setText(p.sku);
                    binding.edtName.setText(p.name);
                    binding.edtDescription.setText(p.description);
                    if (p.originalPrice != null) binding.edtOriginalPrice.setText(p.originalPrice.toBigInteger().toString());
                    if (p.salePrice != null) binding.edtSalePrice.setText(p.salePrice.toBigInteger().toString());
                    binding.edtStock.setText(String.valueOf(p.stockOnHand));
                    binding.txtInventoryMeta.setText(
                            "Thực tồn: " + p.stockOnHand
                                    + " • Đang giữ chỗ: " + p.reservedQuantity
                                    + " • Khả dụng: " + p.availableQuantity
                    );
                    binding.txtInventoryMeta.setVisibility(View.VISIBLE);

                    binding.edtMaterial.setText(p.material);
                    binding.edtFrameStyle.setText(p.frameStyle);
                    binding.edtColor.setText(p.color);
                    binding.edtFrameSize.setText(p.frameSize);
                    if (p.weightGrams > 0) binding.edtWeightGrams.setText(String.valueOf(p.weightGrams));
                    if (p.lensType != null) binding.edtLensType.setText(p.lensType);
                    if (p.highlightBadge != null) binding.edtHighlightBadge.setText(p.highlightBadge);

                    if (p.images != null && !p.images.isEmpty()) {
                        binding.edtPrimaryImage.setText(p.images.get(0));
                        binding.txtImageUploadStatus.setText("Đang dùng ảnh hiện tại của sản phẩm. Bạn có thể chọn hoặc kéo ảnh mới để thay.");
                        binding.btnClearPrimaryImage.setVisibility(View.VISIBLE);
                        if (p.images.size() > 1) {
                            binding.edtGalleryImages.setText(String.join(", ", p.images.subList(1, p.images.size())));
                        }
                    }
                    if (p.features != null && !p.features.isEmpty()) {
                        binding.edtFeatures.setText(String.join(", ", p.features));
                    }
                    int statusIdx = "INACTIVE".equalsIgnoreCase(p.status) ? 1 : 0;
                    binding.spinnerStatus.setSelection(statusIdx);

                    applyPendingSelections();
                    updateDiscountPreview();
                    refreshMiniPreview();
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    setBusy(false);
                    showError(message);
                });
            }
        });
    }

    private void runAutoClassification() {
        if (isBusy) return;
        String name = textOf(binding.edtName);
        String desc = textOf(binding.edtDescription);
        if (name.isEmpty() && desc.isEmpty()) {
            showError("Vui lòng nhập Tên hoặc Mô tả sản phẩm trước khi chạy phân loại tự động.");
            return;
        }
        binding.txtProductFormError.setVisibility(View.GONE);
        setBusy(true);

        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("description", desc);
        body.put("material", textOf(binding.edtMaterial));
        body.put("frameStyle", textOf(binding.edtFrameStyle));
        body.put("color", textOf(binding.edtColor));
        body.put("lensType", textOf(binding.edtLensType));
        body.put("features", ProductFormRules.parseCommaOrLineList(textOf(binding.edtFeatures)));
        try {
            String orig = textOf(binding.edtOriginalPrice);
            if (!orig.isEmpty()) body.put("originalPrice", new BigDecimal(orig));
            String sale = textOf(binding.edtSalePrice);
            if (!sale.isEmpty()) body.put("salePrice", new BigDecimal(sale));
        } catch (NumberFormatException ignored) {}

        productRepository.classifyProduct(body, new RepoCallback<>() {
            @Override
            public void onSuccess(ProductClassificationDto s) {
                runOnUiThread(() -> {
                    setBusy(false);
                    if (s == null) return;
                    applyClassificationSuggestion(s);
                });
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                runOnUiThread(() -> {
                    setBusy(false);
                    binding.txtClassifyResult.setText("Lỗi phân loại tự động: " + message);
                });
            }
        });
    }

    private void applyClassificationSuggestion(ProductClassificationDto s) {
        if (s.suggestedCategoryId != null) {
            int idx = categoryIds.indexOf(s.suggestedCategoryId);
            if (idx >= 0) binding.spinnerCategory.setSelection(idx);
        }
        if (s.suggestedBrandId != null) {
            int idx = brandIds.indexOf(s.suggestedBrandId);
            if (idx >= 0) binding.spinnerBrand.setSelection(idx);
        }
        if (s.suggestedMaterial != null && !s.suggestedMaterial.isBlank()) {
            binding.edtMaterial.setText(s.suggestedMaterial);
        }
        if (s.suggestedFrameStyle != null && !s.suggestedFrameStyle.isBlank()) {
            binding.edtFrameStyle.setText(s.suggestedFrameStyle);
        }
        if (s.suggestedColor != null && !s.suggestedColor.isBlank()) {
            binding.edtColor.setText(s.suggestedColor);
        }
        if (s.suggestedLensType != null && !s.suggestedLensType.isBlank()) {
            binding.edtLensType.setText(s.suggestedLensType);
        }
        if (s.suggestedHighlightBadge != null && !s.suggestedHighlightBadge.isBlank()
                && textOf(binding.edtHighlightBadge).isEmpty()) {
            binding.edtHighlightBadge.setText(s.suggestedHighlightBadge);
        }
        if (s.suggestedFeatures != null && !s.suggestedFeatures.isEmpty()) {
            binding.edtFeatures.setText(String.join(", ", s.suggestedFeatures));
        }

        StringBuilder summary = new StringBuilder();
        summary.append("Kết quả phân loại tự động (Độ tin cậy: ").append(s.overallConfidence).append("%)");
        if (s.needsManualReview) {
            summary.append(" • Cần kiểm tra thủ công");
        }
        summary.append("\n• Danh mục gợi ý: ").append(s.suggestedCategoryName)
                .append(" (").append(s.categoryConfidence).append("%)")
                .append("\n• Thương hiệu gợi ý: ").append(s.suggestedBrandName)
                .append(" (").append(s.brandConfidence).append("%)")
                .append("\n• Phân khúc giá: ").append(s.suggestedPriceSegment);
        if (s.reasons != null && !s.reasons.isEmpty()) {
            summary.append("\n• Lý do: ").append(String.join("; ", s.reasons));
        }
        summary.append("\nBạn có thể chỉnh sửa lại bất kỳ trường nào trước khi Lưu.");
        binding.txtClassifyResult.setText(summary.toString());
        refreshMiniPreview();
    }

    private void updateDiscountPreview() {
        try {
            String origRaw = textOf(binding.edtOriginalPrice);
            String saleRaw = textOf(binding.edtSalePrice);
            if (origRaw.isEmpty() || saleRaw.isEmpty()) {
                binding.txtDiscountPreview.setText("Mức giảm giá tự tính: 0%");
                return;
            }
            BigDecimal orig = new BigDecimal(origRaw);
            BigDecimal sale = new BigDecimal(saleRaw);
            int pct = ProductFormRules.computeDiscountPercent(orig, sale);
            binding.txtDiscountPreview.setText("Mức giảm giá tự tính: -" + pct + "%");
        } catch (NumberFormatException ignored) {
            binding.txtDiscountPreview.setText("Mức giảm giá tự tính: --");
        }
    }

    private void saveProduct() {
        if (isBusy) return;
        if (isUploadingImage) {
            showError("Đang tải ảnh lên máy chủ, vui lòng đợi hoàn tất trước khi lưu.");
            return;
        }
        binding.txtProductFormError.setVisibility(View.GONE);

        String sku = textOf(binding.edtSku);
        String name = textOf(binding.edtName);
        String desc = textOf(binding.edtDescription);
        String origRaw = textOf(binding.edtOriginalPrice);
        String saleRaw = textOf(binding.edtSalePrice);
        String stockRaw = textOf(binding.edtStock);
        String material = textOf(binding.edtMaterial);
        String frameStyle = textOf(binding.edtFrameStyle);
        String color = textOf(binding.edtColor);
        String frameSize = textOf(binding.edtFrameSize);
        String weightRaw = textOf(binding.edtWeightGrams);
        String lensType = textOf(binding.edtLensType);
        String highlightBadge = textOf(binding.edtHighlightBadge);
        String primaryImage = textOf(binding.edtPrimaryImage);
        String galleryImages = textOf(binding.edtGalleryImages);
        String featuresRaw = textOf(binding.edtFeatures);

        try {
            BigDecimal orig = origRaw.isEmpty() ? null : new BigDecimal(origRaw);
            BigDecimal sale = saleRaw.isEmpty() ? null : new BigDecimal(saleRaw);
            int stock = stockRaw.isEmpty() ? -1 : Integer.parseInt(stockRaw);
            int weight = weightRaw.isEmpty() ? 15 : Integer.parseInt(weightRaw);
            boolean isEdit = editingProductId != null && !editingProductId.isBlank();

            String validationErr = ProductFormRules.validateProductInput(
                    sku, name, orig, sale, stock, existingReservedQty, isEdit, weight, lensType
            );
            if (validationErr != null) {
                showError(validationErr);
                return;
            }

            int catPos = Math.max(0, binding.spinnerCategory.getSelectedItemPosition());
            int brandPos = Math.max(0, binding.spinnerBrand.getSelectedItemPosition());
            int statusPos = Math.max(0, binding.spinnerStatus.getSelectedItemPosition());
            String categoryId = catPos < categoryIds.size() ? categoryIds.get(catPos) : "cat_prescription";
            String brandId = brandPos < brandIds.size() ? brandIds.get(brandPos) : "brand_kyoto";
            String status = statusPos < statusOptions.size() ? statusOptions.get(statusPos) : "ACTIVE";

            List<String> images = ProductFormRules.buildImageList(
                    primaryImage, galleryImages, "/assets/images/product_titanium_round.jpg"
            );
            List<String> features = ProductFormRules.parseCommaOrLineList(featuresRaw);
            if (features.isEmpty()) {
                features = List.of("Siêu nhẹ", "Chống ánh sáng xanh");
            }

            Map<String, Object> body = new HashMap<>();
            body.put("sku", sku);
            body.put("name", name);
            body.put("categoryId", categoryId);
            body.put("brandId", brandId);
            body.put("originalPrice", orig);
            body.put("salePrice", sale);
            body.put("currency", "VND");
            body.put("description", desc.isEmpty()
                    ? ("Gọng kính " + name + " chất liệu " + (material.isEmpty() ? "Titanium" : material) + " chính hãng EyeStore.")
                    : desc);
            body.put("material", material.isEmpty() ? "Titanium" : material);
            body.put("frameStyle", frameStyle.isEmpty() ? "Tròn" : frameStyle);
            body.put("color", color.isEmpty() ? "Đen" : color);
            body.put("frameSize", frameSize.isEmpty() ? "50-19-145" : frameSize);
            body.put("weightGrams", weight);
            body.put("lensType", lensType);
            body.put("highlightBadge", highlightBadge.isEmpty() ? null : highlightBadge);
            body.put("stockOnHand", stock);
            body.put("status", status);
            body.put("features", features);
            body.put("images", images);

            setBusy(true);
            RepoCallback<ProductDto> cb = new RepoCallback<>() {
                @Override
                public void onSuccess(ProductDto data) {
                    runOnUiThread(() -> {
                        setBusy(false);
                        Toast.makeText(SellerProductFormActivity.this,
                                "Đã lưu sản phẩm: " + data.name, Toast.LENGTH_SHORT).show();
                        finish();
                    });
                }

                @Override
                public void onError(String errorCode, String message, boolean offline) {
                    runOnUiThread(() -> {
                        setBusy(false);
                        showError(message);
                    });
                }
            };

            if (isEdit) {
                productRepository.updateProduct(editingProductId, body, cb);
            } else {
                productRepository.createProduct(body, cb);
            }
        } catch (NumberFormatException e) {
            showError("Giá, trọng lượng hoặc tồn kho phải là số hợp lệ.");
        }
    }

    private String textOf(android.widget.EditText edt) {
        return edt.getText() != null ? edt.getText().toString().trim() : "";
    }

    private void setBusy(boolean busy) {
        isBusy = busy;
        binding.progressProductForm.setVisibility(busy ? View.VISIBLE : View.GONE);
        binding.btnSaveProduct.setEnabled(!busy);
        binding.btnAutoClassify.setEnabled(!busy);
    }

    private void showError(String msg) {
        binding.txtProductFormError.setText(msg);
        binding.txtProductFormError.setVisibility(View.VISIBLE);
    }
}
