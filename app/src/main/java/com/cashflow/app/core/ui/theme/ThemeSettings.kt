package com.cashflow.app.core.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/**
 * A colour theme: the gradient behind the balance card, plus the accent used for buttons and
 * highlights. Dark mode gets its own stops and accent so the card still lifts off a near-black page.
 */
enum class AppGradient(
    val label: String,
    val light: List<Color>,
    val dark: List<Color>,
    val accentLight: Color,
    val accentDark: Color,
) {
    MIDNIGHT("Midnight", listOf(Color(0xFF0F1115), Color(0xFF1F2937), Color(0xFF4B5563)), listOf(Color(0xFF262B33), Color(0xFF374151), Color(0xFF5B6574)), Color(0xFF1F2937), Color(0xFFD9DEE5)),
    KHATA("Khata", listOf(Color(0xFF6E1421), Color(0xFF8F1D2C), Color(0xFFC2410C)), listOf(Color(0xFF6E1421), Color(0xFF8F1D2C), Color(0xFFC2410C)), Color(0xFF8F1D2C), Color(0xFFE6838F)),
    SUNSET("Sunset ember", listOf(Color(0xFFC2280E), Color(0xFFE8461E), Color(0xFFF59E0B)), listOf(Color(0xFFA8240E), Color(0xFFD9431D), Color(0xFFE8920A)), Color(0xFFD13A17), Color(0xFFF59A6B)),
    INDIGO("Indigo dusk", listOf(Color(0xFF3730A3), Color(0xFF4F46E5), Color(0xFF8B7CF6)), listOf(Color(0xFF312C8F), Color(0xFF4840C9), Color(0xFF7A6BE6)), Color(0xFF4F46E5), Color(0xFFA5A0F7)),
    OCEAN("Ocean", listOf(Color(0xFF0B4F6C), Color(0xFF0E7490), Color(0xFF22B8CF)), listOf(Color(0xFF0A4560), Color(0xFF0D6680), Color(0xFF1C9FB3)), Color(0xFF0E7490), Color(0xFF67D3E3)),
    EMERALD("Emerald", listOf(Color(0xFF064E3B), Color(0xFF047857), Color(0xFF34D399)), listOf(Color(0xFF064434), Color(0xFF046A4D), Color(0xFF26B57F)), Color(0xFF047857), Color(0xFF6EE0B0)),
    AURORA("Aurora", listOf(Color(0xFF312E81), Color(0xFF7C3AED), Color(0xFFEC4899)), listOf(Color(0xFF2B2873), Color(0xFF6D33D1), Color(0xFFD13F88)), Color(0xFF7C3AED), Color(0xFFC4A1FA)),
    HALDI("Haldi gold", listOf(Color(0xFF92400E), Color(0xFFB45309), Color(0xFFF2B53A)), listOf(Color(0xFF7E380D), Color(0xFF9E4908), Color(0xFFD99E2E)), Color(0xFFB45309), Color(0xFFF2C46A)),
}

data class ThemeSettings(val mode: ThemeMode = ThemeMode.SYSTEM, val gradient: AppGradient = AppGradient.MIDNIGHT)

/** Look-and-feel choices, kept on this phone. Read synchronously so the first frame is already right. */
@Singleton
class ThemeRepository @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("theme", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(
        ThemeSettings(
            mode = prefs.getString(KEY_MODE, null)?.let { v -> ThemeMode.entries.firstOrNull { it.name == v } } ?: ThemeMode.SYSTEM,
            gradient = prefs.getString(KEY_GRADIENT, null)?.let { v -> AppGradient.entries.firstOrNull { it.name == v } } ?: AppGradient.MIDNIGHT,
        ),
    )
    val settings: StateFlow<ThemeSettings> = _settings.asStateFlow()

    fun setMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
        _settings.value = _settings.value.copy(mode = mode)
    }

    fun setGradient(gradient: AppGradient) {
        prefs.edit().putString(KEY_GRADIENT, gradient.name).apply()
        _settings.value = _settings.value.copy(gradient = gradient)
    }

    private companion object {
        const val KEY_MODE = "mode"
        const val KEY_GRADIENT = "gradient"
    }
}
