package com.eyestore.ui.guest;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.core.network.SessionManager;
import com.eyestore.core.utils.PendingPurchaseIntent;
import com.eyestore.databinding.DialogGuestLoginPromptBinding;
import com.eyestore.domain.usecase.CheckGuestPurchaseAccessUseCase;
import com.eyestore.ui.auth.LoginActivity;
import com.eyestore.ui.auth.RegisterActivity;

public class GuestLoginPromptDialog extends DialogFragment {
    public static GuestLoginPromptDialog newInstance(String productId, int quantity, String action, String lensOption) {
        GuestLoginPromptDialog dialog = new GuestLoginPromptDialog();
        Bundle args = new Bundle();
        args.putString(IntentKeys.EXTRA_PRODUCT_ID, productId);
        args.putInt(IntentKeys.EXTRA_PENDING_QTY, quantity);
        args.putString(IntentKeys.EXTRA_PENDING_ACTION, action);
        args.putString("lens_option", lensOption);
        dialog.setArguments(args);
        return dialog;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        DialogGuestLoginPromptBinding binding = DialogGuestLoginPromptBinding.inflate(LayoutInflater.from(requireContext()));
        binding.txtGuestPromptMessage.setText(CheckGuestPurchaseAccessUseCase.GUEST_PROMPT_MESSAGE);

        Bundle args = getArguments();
        if (args != null) {
            SessionManager.getInstance(requireContext()).setPendingPurchaseIntent(
                    new PendingPurchaseIntent(
                            args.getString(IntentKeys.EXTRA_PRODUCT_ID),
                            args.getInt(IntentKeys.EXTRA_PENDING_QTY, 1),
                            args.getString(IntentKeys.EXTRA_PENDING_ACTION),
                            args.getString("lens_option", "Standard")
                    )
            );
        }

        binding.btnPromptLogin.setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), LoginActivity.class));
            dismiss();
        });

        binding.btnPromptRegister.setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), RegisterActivity.class));
            dismiss();
        });

        binding.btnPromptCancel.setOnClickListener(v -> dismiss());

        return new AlertDialog.Builder(requireContext())
                .setView(binding.getRoot())
                .create();
    }
}
