package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.feature.LockerViewModel
import com.example.navigation.InvisibleLockerAppRoot
import com.example.ui.theme.InvisibleLockerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LockerViewModel by viewModels {
        LockerViewModel.factory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            InvisibleLockerTheme(themePreference = state.preferences.themePreference) {
                InvisibleLockerAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.reconcileSessions()
    }
}
