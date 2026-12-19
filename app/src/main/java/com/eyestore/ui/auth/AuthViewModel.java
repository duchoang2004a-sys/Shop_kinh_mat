package com.eyestore.ui.auth;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.eyestore.data.model.UserDto;
import com.eyestore.data.repository.AuthRepository;
import com.eyestore.data.repository.RepoCallback;
import com.eyestore.ui.common.UiState;

import java.util.Map;

public class AuthViewModel extends AndroidViewModel {
    private final AuthRepository repository;
    private final MutableLiveData<UiState<UserDto.AuthPayload>> authState = new MutableLiveData<>();
    private final MutableLiveData<UiState<String>> resetState = new MutableLiveData<>();

    public AuthViewModel(@NonNull Application application) {
        super(application);
        this.repository = new AuthRepository(application);
    }

    public LiveData<UiState<UserDto.AuthPayload>> getAuthState() { return authState; }
    public LiveData<UiState<String>> getResetState() { return resetState; }

    public void login(String identifier, String password) {
        authState.setValue(UiState.loading());
        repository.login(identifier, password, new RepoCallback<>() {
            @Override
            public void onSuccess(UserDto.AuthPayload data) {
                authState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                authState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void register(String fullName, String email, String phone, String password,
                         String confirmPassword, boolean agreedToTerms) {
        authState.setValue(UiState.loading());
        repository.register(fullName, email, phone, password, confirmPassword, agreedToTerms, new RepoCallback<>() {
            @Override
            public void onSuccess(UserDto.AuthPayload data) {
                authState.postValue(UiState.success(data));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                authState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void forgotPassword(String email) {
        resetState.setValue(UiState.loading());
        repository.forgotPassword(email, new RepoCallback<>() {
            @Override
            public void onSuccess(Map<String, String> data) {
                String sandbox = data != null ? data.get("sandboxResetCode") : null;
                String msg = sandbox != null
                        ? "Mã xác nhận (Sandbox): " + sandbox
                        : "Nếu email tồn tại, mã xác nhận đã được gửi.";
                resetState.postValue(UiState.success(msg));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                resetState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }

    public void resetPassword(String email, String code, String newPassword) {
        resetState.setValue(UiState.loading());
        repository.resetPassword(email, code, newPassword, new RepoCallback<>() {
            @Override
            public void onSuccess(Boolean data) {
                resetState.postValue(UiState.success("Đặt lại mật khẩu thành công. Bạn có thể đăng nhập lại."));
            }

            @Override
            public void onError(String errorCode, String message, boolean offline) {
                resetState.postValue(UiState.error(errorCode, message, offline));
            }
        });
    }
}
