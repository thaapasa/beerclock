package fi.tuska.beerclock.backup

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import fi.tuska.beerclock.backup.jalcometer.ImportJAlcoMeterViewModel


actual fun isJAlcoMeterImportSupported(): Boolean {
    return true
}

@Composable
actual fun ImportJAlcoMeterDataButton(
    title: String,
    modifier: Modifier,
) {
    val context = LocalContext.current.applicationContext
    val vm = viewModel { ImportJAlcoMeterViewModel(context) }
    vm.Status()
    FilePicker(
        onFilePicked = { file -> file?.let(vm::import) },
    ) { onClick ->
        Button(onClick = onClick, enabled = !vm.importing, modifier = modifier) {
            Text(title)
        }
    }
}
