package com.customcursor.app.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.customcursor.app.model.CursorConfig
import com.customcursor.app.model.CursorShape
import com.customcursor.app.model.CursorTheme
import com.customcursor.app.service.CursorOverlayService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cursor_prefs"
)

class CursorViewModel(application: Application) : AndroidViewModel(application) {

    private val dataStore = application.dataStore

    private val _config = MutableStateFlow(CursorConfig())
    val config: StateFlow<CursorConfig> = _config.asStateFlow()

    private val KEY_SHAPE = stringPreferencesKey("shape")
    private val KEY_THEME = stringPreferencesKey("theme")
    private val KEY_SIZE = floatPreferencesKey("size")
    private val KEY_FILL_COLOR = intPreferencesKey("fill_color")
    private val KEY_BORDER_COLOR = intPreferencesKey("border_color")
    private val KEY_BORDER_THICK = floatPreferencesKey("border_thickness")
    private val KEY_OPACITY = floatPreferencesKey("opacity")
    private val KEY_ENABLED = booleanPreferencesKey("enabled")
    private val KEY_IMAGE = stringPreferencesKey("custom_image_uri")

    init {
        viewModelScope.launch { loadConfig() }
    }

    private suspend fun loadConfig() {
        val p = dataStore.data.first()

        _config.update { old ->
            CursorConfig(
                shape = CursorShape.entries.find {
                    it.name == p[KEY_SHAPE]
                } ?: CursorShape.ARROW,

                theme = CursorTheme.entries.find {
                    it.name == p[KEY_THEME]
                } ?: CursorTheme.NEON,

                sizeDp = p[KEY_SIZE] ?: 32f,
                fillColorArgb = p[KEY_FILL_COLOR] ?: old.fillColorArgb,
                borderColorArgb = p[KEY_BORDER_COLOR] ?: old.borderColorArgb,
                borderThicknessDp = p[KEY_BORDER_THICK] ?: 2f,
                opacity = p[KEY_OPACITY] ?: 1f,
                isEnabled = p[KEY_ENABLED] ?: false,
                customImageUri = p[KEY_IMAGE]
            )
        }
    }

    fun updateShape(shape: CursorShape) =
        _config.update { it.copy(shape = shape) }

    fun updateTheme(theme: CursorTheme) {
        _config.update {
            it.copy(
                theme = theme,
                shape = theme.shape,
                fillColorArgb = theme.fill,
                borderColorArgb = theme.border,
                customImageUri = null
            )
        }
    }

    fun updateCustomImage(uri: String?) {
        _config.update {
            it.copy(customImageUri = uri)
        }
    }

    fun updateSize(size: Float) =
        _config.update { it.copy(sizeDp = size) }

    fun updateFillColor(color: Int) =
        _config.update { it.copy(fillColorArgb = color) }

    fun updateBorderColor(color: Int) =
        _config.update { it.copy(borderColorArgb = color) }

    fun updateBorderThickness(value: Float) =
        _config.update { it.copy(borderThicknessDp = value) }

    fun updateOpacity(value: Float) =
        _config.update { it.copy(opacity = value) }

    fun applyAndPersist() {
        viewModelScope.launch {
            val cfg = _config.value

            dataStore.edit { p ->
                p[KEY_SHAPE] = cfg.shape.name
                p[KEY_THEME] = cfg.theme.name
                p[KEY_SIZE] = cfg.sizeDp
                p[KEY_FILL_COLOR] = cfg.fillColorArgb
                p[KEY_BORDER_COLOR] = cfg.borderColorArgb
                p[KEY_BORDER_THICK] = cfg.borderThicknessDp
                p[KEY_OPACITY] = cfg.opacity
                p[KEY_ENABLED] = true

                if (cfg.customImageUri != null) {
                    p[KEY_IMAGE] = cfg.customImageUri
                } else {
                    p.remove(KEY_IMAGE)
                }
            }

            _config.update { it.copy(isEnabled = true) }

            val ctx = getApplication<Application>()

            ctx.sendBroadcast(
                Intent(CursorOverlayService.ACTION_UPDATE_CONFIG).apply {
                    putExtra(CursorOverlayService.EXTRA_CONFIG_SHAPE, cfg.shape.name)
                    putExtra(CursorOverlayService.EXTRA_CONFIG_SIZE, cfg.sizeDp)
                    putExtra(CursorOverlayService.EXTRA_FILL_COLOR, cfg.fillColorArgb)
                    putExtra(CursorOverlayService.EXTRA_BORDER_COLOR, cfg.borderColorArgb)
                    putExtra(CursorOverlayService.EXTRA_BORDER_THICK, cfg.borderThicknessDp)
                    putExtra(CursorOverlayService.EXTRA_OPACITY, cfg.opacity)
                    putExtra("custom_image_uri", cfg.customImageUri)
                    setPackage(ctx.packageName)
                }
            )
        }
    }
}
