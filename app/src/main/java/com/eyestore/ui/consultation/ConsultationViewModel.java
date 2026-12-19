package com.eyestore.ui.consultation;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.eyestore.data.model.ConsultationDto;
import com.eyestore.data.model.ProductDto;
import com.eyestore.data.repository.ConsultationRepository;
import com.eyestore.data.repository.ProductRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.domain.usecase.ConsultEyewearLocalUseCase;
import com.eyestore.ui.common.UiState;

import java.util.Collections;
import java.util.List;

public class ConsultationViewModel extends AndroidViewModel {
    private final ConsultationRepository consultationRepository = new ConsultationRepository();
    private final ProductRepository productRepository;
    private final ConsultEyewearLocalUseCase localUseCase = new ConsultEyewearLocalUseCase();
    private final MutableLiveData<UiState<ConsultationDto>> consultState = new MutableLiveData<>();

    public ConsultationViewModel(@NonNull Application application) {
        super(application);
        this.productRepository = new ProductRepository(application);
    }

    public LiveData<UiState<ConsultationDto>> getConsultState() { return consultState; }

    public void analyze(String query) {
        if (query == null || query.isBlank()) {
            consultState.setValue(UiState.error("VALIDATION_ERROR", "Vui lòng nhập nhu cầu tìm kính của bạn.", false));
            return;
        }
        consultState.setValue(UiState.loading());
        consultationRepository.analyze(query, new RepoCallback<>() {
            @Override
            public void onSuccess(ConsultationDto data) {
                consultState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                if (offline) {
                    productRepository.getProducts(null, null, null, null, null, null,
                            null, null, true, null, null, "featured", false,
                            new RepoCallback<>() {
                                @Override
                                public void onSuccess(ProductDto.PagedProducts cached) {
                                    List<ProductDto> catalog = cached != null ? cached.items : Collections.emptyList();
                                    consultState.postValue(UiState.success(localUseCase.analyzeOffline(query, catalog)));
                                }

                                @Override
                                public void onError(String c, String m, boolean off) {
                                    consultState.postValue(UiState.success(localUseCase.analyzeOffline(query, Collections.emptyList())));
                                }
                            });
                } else {
                    consultState.postValue(UiState.error(errorCode, message, false));
                }
            }
        });
    }
}
