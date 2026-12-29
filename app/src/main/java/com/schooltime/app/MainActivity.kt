package com.schooltime.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.schooltime.app.domain.model.ThemeMode
import com.schooltime.app.ui.navigation.SchoolTimeNavGraph
import com.schooltime.app.ui.theme.SchoolTimeTheme
import com.schooltime.app.ui.viewmodel.MainViewModel
import com.schooltime.app.ui.viewmodel.MainViewModelFactory

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as SchoolTimeApp

        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModelFactory(
                    app = app,
                    schoolRepo = app.schoolRepository,
                    prefsRepo = app.preferencesRepository,
                    backupRepo = app.backupRepository,
                    syncDataSource = app.syncDataSource
                )
            )
            val uiState by viewModel.uiState.collectAsState()
            val darkTheme = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            SchoolTimeTheme(darkTheme = darkTheme) {
                SchoolTimeNavGraph(viewModel = viewModel)
            }
        }
    }
}
