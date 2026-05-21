package com.example.georeminder

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textview.MaterialTextView
import android.widget.RadioButton
import android.widget.RadioGroup

class SettingsActivity : AppCompatActivity() {

    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var themeSwitch: SwitchMaterial
    private lateinit var tvThemeStatus: MaterialTextView
    private lateinit var radioGroupUnits: RadioGroup
    private lateinit var radioMeters: RadioButton
    private lateinit var radioKilometers: RadioButton

    companion object {
        const val PREF_NAME = "app_settings"
        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_UNIT_METRIC = "unit_metric" // true = метры, false = километры
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applySavedTheme()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Настройки"

        sharedPreferences = getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

        initViews()
        setupThemeSwitch()
        setupUnitsSwitch()
    }

    private fun initViews() {
        themeSwitch = findViewById(R.id.themeSwitch)
        tvThemeStatus = findViewById(R.id.tvThemeStatus)
        radioGroupUnits = findViewById(R.id.radioGroupUnits)
        radioMeters = findViewById(R.id.radioMeters)
        radioKilometers = findViewById(R.id.radioKilometers)
    }

    private fun applySavedTheme() {
        val sharedPref = getSharedPreferences(PREF_NAME, MODE_PRIVATE)
        val isDarkMode = sharedPref.getBoolean(KEY_DARK_THEME, false)

        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
    }

    private fun setupThemeSwitch() {
        val isDarkMode = sharedPreferences.getBoolean(KEY_DARK_THEME, false)
        themeSwitch.isChecked = isDarkMode
        updateThemeStatus(isDarkMode)

        themeSwitch.setOnCheckedChangeListener { _, isChecked ->
            saveThemePreference(isChecked)
            applyTheme(isChecked)
        }
    }

    private fun setupUnitsSwitch() {
        val useMeters = sharedPreferences.getBoolean(KEY_UNIT_METRIC, true)

        if (useMeters) {
            radioMeters.isChecked = true
        } else {
            radioKilometers.isChecked = true
        }

        radioGroupUnits.setOnCheckedChangeListener { _, checkedId ->
            val useMetersNew = when (checkedId) {
                R.id.radioMeters -> true
                R.id.radioKilometers -> false
                else -> true
            }
            saveUnitsPreference(useMetersNew)
        }
    }

    private fun saveThemePreference(isDarkMode: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_DARK_THEME, isDarkMode).apply()
    }

    private fun saveUnitsPreference(useMeters: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_UNIT_METRIC, useMeters).apply()
    }

    private fun applyTheme(isDarkMode: Boolean) {
        if (isDarkMode) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
        recreate()
    }

    private fun updateThemeStatus(isDarkMode: Boolean) {
        if (isDarkMode) {
            tvThemeStatus.text = "🌙 Темная тема активна"
        } else {
            tvThemeStatus.text = "☀️ Светлая тема активна"
        }
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> {
                finish()
                return true
            }
        }
        return super.onOptionsItemSelected(item)
    }
}