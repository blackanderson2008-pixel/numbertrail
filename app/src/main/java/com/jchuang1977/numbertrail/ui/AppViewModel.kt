package com.jchuang1977.numbertrail.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jchuang1977.numbertrail.data.local.AppPreferencesStore
import com.jchuang1977.numbertrail.domain.ladder.StreakLadderCalculator
import com.jchuang1977.numbertrail.domain.model.AppLanguage
import com.jchuang1977.numbertrail.domain.model.AppSettings
import com.jchuang1977.numbertrail.domain.model.BoardThemeId
import com.jchuang1977.numbertrail.domain.model.ThemeMode
import com.jchuang1977.numbertrail.domain.model.UserProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class AppViewModel(
    private val store: AppPreferencesStore
) : ViewModel() {

    val progress: StateFlow<UserProgress> = store.progressFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserProgress()
    )

    val settings: StateFlow<AppSettings> = store.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    private val _selectedDailyDate = MutableStateFlow(LocalDate.now())
    val selectedDailyDate: StateFlow<LocalDate> = _selectedDailyDate.asStateFlow()

    private val _shieldSavedBanner = MutableStateFlow(false)
    val shieldSavedBanner: StateFlow<Boolean> = _shieldSavedBanner.asStateFlow()

    init {
        viewModelScope.launch {
            val current = store.progressFlow.first()
            val (reconciled, consumed) = StreakLadderCalculator.reconcileStreakOnLaunch(
                progress = current,
                today = LocalDate.now()
            )
            if (reconciled != current) {
                store.updateProgress { reconciled }
            }
            if (consumed) {
                _shieldSavedBanner.value = true
            }
        }
    }

    fun selectDailyDate(date: LocalDate) {
        _selectedDailyDate.value = date
    }

    fun dismissShieldBanner() {
        _shieldSavedBanner.value = false
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            store.updateSettings { it.copy(themeMode = mode) }
        }
    }

    fun setBoardTheme(themeId: BoardThemeId) {
        viewModelScope.launch {
            store.updateSettings { it.copy(boardTheme = themeId) }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            store.updateSettings { it.copy(language = language) }
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            store.updateSettings { it.copy(hapticsEnabled = enabled) }
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            store.updateSettings { it.copy(soundEnabled = enabled) }
        }
    }

    fun setDeadEndAssistEnabled(enabled: Boolean) {
        viewModelScope.launch {
            store.updateSettings { it.copy(deadEndAssistEnabled = enabled) }
        }
    }

    fun resetProgress() {
        viewModelScope.launch {
            store.resetAllProgress()
        }
    }

    class Factory(private val store: AppPreferencesStore) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(store) as T
        }
    }
}
