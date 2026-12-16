package com.aciknamaz.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aciknamaz.app.App
import com.aciknamaz.app.AppContainer

@Composable
inline fun <reified T : ViewModel> containerViewModel(
    key: String? = null,
    crossinline create: (AppContainer) -> T,
): T {
    val container = (LocalContext.current.applicationContext as App).container
    return viewModel(
        key = key,
        factory = viewModelFactory {
            initializer { create(container) }
        },
    )
}
