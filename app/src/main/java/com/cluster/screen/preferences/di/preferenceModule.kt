package com.cluster.screen.preferences.di

import com.cluster.screen.preferences.PreferenceViewModel
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.dsl.module

val preferenceModule = module {
    viewModel { PreferenceViewModel(get()) }
}