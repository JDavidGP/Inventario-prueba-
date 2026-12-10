package com.inventaux.inventory

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.inventaux.inventory.core.ui.theme.InventoryTheme
import com.inventaux.inventory.feature.setup.SetupScreen
import com.inventaux.inventory.navigation.InventoryApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InventoryTheme {
                Surface(Modifier.fillMaxSize()) {
                    val viewModel: MainViewModel = hiltViewModel()
                    val state by viewModel.appState.collectAsStateWithLifecycle()
                    val problems by viewModel.integrityProblems.collectAsStateWithLifecycle()
                    when (val s = state) {
                        AppState.Loading -> Box(Modifier.fillMaxSize())
                        AppState.NeedsSetup -> SetupScreen()
                        is AppState.Ready -> InventoryApp(
                            businessName = s.settings.name,
                            integrityProblems = problems,
                            onDismissIntegrity = viewModel::dismissIntegrityWarning,
                        )
                    }
                }
            }
        }
    }
}
