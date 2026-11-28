package com.freshmart.app.core;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.viewbinding.ViewBinding;

import com.freshmart.app.FreshMartApplication;
import com.freshmart.app.di.AppContainer;
import com.google.android.material.snackbar.Snackbar;

/**
 * Base Fragment encapsulating ViewBinding lifecycle, AppContainer access, and feedback helpers.
 */
public abstract class BaseFragment<VB extends ViewBinding> extends Fragment {
    protected VB binding;

    @NonNull
    protected abstract VB inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container);

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = inflateBinding(inflater, container);
        return binding.getRoot();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @NonNull
    protected AppContainer appContainer() {
        return ((FreshMartApplication) requireActivity().getApplication()).getAppContainer();
    }

    @NonNull
    protected NavController navController() {
        return NavHostFragment.findNavController(this);
    }

    protected void showSnackbar(@NonNull String message) {
        View root = getView();
        if (root != null) {
            Snackbar.make(root, message, Snackbar.LENGTH_SHORT).show();
        } else if (getContext() != null) {
            Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
        }
    }

    protected void showToast(@NonNull String message) {
        if (getContext() != null) {
            Toast.makeText(getContext(), message, Toast.LENGTH_SHORT).show();
        }
    }
}
