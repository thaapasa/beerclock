package fi.tuska.beerclock.settings

import android.content.Context
import android.util.Log

class AndroidPreferenceStore(applicationContext: Context) : PreferenceStore {

    private val prefs = applicationContext.getSharedPreferences(
        "app_prefs",
        Context.MODE_PRIVATE
    )

    private val tag = "Prefs"

    override fun getString(key: String, defaultValue: String): String {
        return prefs.getString(key, defaultValue) ?: defaultValue
    }

    override fun setString(key: String, value: String) {
        with(prefs.edit()) {
            putString(key, value)
            apply()
        }
    }
}
