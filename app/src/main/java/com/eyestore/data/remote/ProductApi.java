package com.eyestore.data.remote;

import com.eyestore.data.model.ApiResponse;
import com.eyestore.data.model.CatalogMetadataDto;
import com.eyestore.data.model.ProductClassificationDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.model.UploadedImageDto;
import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.POST;
import retrofit2.http.PUT;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;

import java.math.BigDecimal;
import java.util.Map;

public interface ProductApi {
    @GET("/api/products")
    Call<ApiResponse<ProductDto.PagedProducts>> getProducts(
            @Query("q") String query,
            @Query("categoryId") String categoryId,
            @Query("brandId") String brandId,
            @Query("material") String material,
            @Query("frameStyle") String frameStyle,
            @Query("color") String color,
            @Query("minPrice") BigDecimal minPrice,
            @Query("maxPrice") BigDecimal maxPrice,
            @Query("inStockOnly") Boolean inStockOnly,
            @Query("onSaleOnly") Boolean onSaleOnly,
            @Query("deepDiscountToday") Boolean deepDiscountToday,
            @Query("sort") String sort,
            @Query("includeInactive") Boolean includeInactive,
            @Query("page") Integer page,
            @Query("pageSize") Integer pageSize
    );

    @GET("/api/products/{id}")
    Call<ApiResponse<ProductDto>> getProductDetail(
            @Path("id") String productId,
            @Query("view") Boolean view
    );

    @GET("/api/products/suggestions")
    Call<ApiResponse<java.util.List<String>>> getSuggestions(@Query("q") String query);

    @Multipart
    @POST("/api/products/upload-image")
    Call<ApiResponse<UploadedImageDto>> uploadProductImage(@Part MultipartBody.Part file);

    @POST("/api/products")
    Call<ApiResponse<ProductDto>> createProduct(@Body Map<String, Object> body);

    @POST("/api/products/classify")
    Call<ApiResponse<ProductClassificationDto>> classifyProduct(@Body Map<String, Object> body);

    @PUT("/api/products/{id}")
    Call<ApiResponse<ProductDto>> updateProduct(@Path("id") String productId, @Body Map<String, Object> body);

    @DELETE("/api/products/{id}")
    Call<ApiResponse<Map<String, Boolean>>> deleteProduct(@Path("id") String productId);

    @GET("/api/categories")
    Call<ApiResponse<CatalogMetadataDto>> getCatalogMetadata();

    @POST("/api/categories")
    Call<ApiResponse<CatalogMetadataDto.CategoryItem>> createCategory(@Body Map<String, String> body);

    @PUT("/api/categories/{id}")
    Call<ApiResponse<CatalogMetadataDto.CategoryItem>> updateCategory(
            @Path("id") String categoryId,
            @Body Map<String, String> body
    );

    @POST("/api/brands")
    Call<ApiResponse<CatalogMetadataDto.BrandItem>> createBrand(@Body Map<String, String> body);

    @PUT("/api/brands/{id}")
    Call<ApiResponse<CatalogMetadataDto.BrandItem>> updateBrand(
            @Path("id") String brandId,
            @Body Map<String, String> body
    );
}
