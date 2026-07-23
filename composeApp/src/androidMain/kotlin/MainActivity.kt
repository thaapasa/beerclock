package fi.tuska.beerclock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import fi.tuska.beerclock.ui.composables.ScreenViewModelStores

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MainView()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            // Real exit (not a configuration change): stop retained ViewModels
            // so e.g. the BAC refresh loop doesn't keep the process busy
            ScreenViewModelStores.clearAll()
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
