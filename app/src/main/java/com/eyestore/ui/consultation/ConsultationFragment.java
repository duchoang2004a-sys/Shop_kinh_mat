package com.eyestore.ui.consultation;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.eyestore.core.constants.IntentKeys;
import com.eyestore.databinding.FragmentConsultationBinding;
import com.eyestore.ui.common.UiState;
import com.eyestore.ui.product.ProductDetailActivity;

public class ConsultationFragment extends Fragment {
    private FragmentConsultationBinding binding;
    private ConsultationViewModel viewModel;
    private ConsultationAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentConsultationBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(ConsultationViewModel.class);

        adapter = new ConsultationAdapter(product -> {
            Intent detail = new Intent(requireContext(), ProductDetailActivity.class);
            detail.putExtra(IntentKeys.EXTRA_PRODUCT_ID, product.id);
            startActivity(detail);
        });
        binding.recyclerConsultRecommendations.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerConsultRecommendations.setAdapter(adapter);

        binding.btnSendConsult.setOnClickListener(v -> {
            String query = binding.edtConsultQuery.getText().toString().trim();
            viewModel.analyze(query);
        });

        viewModel.getConsultState().observe(getViewLifecycleOwner(), state -> {
            if (state == null) return;
            if (state.status == UiState.Status.LOADING) {
                binding.txtConsultReply.setText("Đang phân tích nhu cầu kính mắt...");
            } else if (state.status == UiState.Status.SUCCESS && state.data != null) {
                binding.txtConsultReply.setText(state.data.reply);
                if (state.data.analysis != null && state.data.analysis.medicalDisclaimer != null) {
                    binding.txtConsultDisclaimer.setText(state.data.analysis.medicalDisclaimer);
                }
                adapter.submitList(state.data.recommendations);
            } else if (state.message != null) {
                binding.txtConsultReply.setText(state.message);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
