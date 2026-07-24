package fi.tuska.beerclock.backup

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier


actual fun isDataImportExportSupported(): Boolean {
    return false
}

@Composable
actual fun ExportDataButton(
    title: String,
    modifier: Modifier,
    snackbar: SnackbarHostState,
) {
    // Not supported on iOS; call sites must check the is...Supported() gate.
    // Failing loudly beats silently rendering nothing (ARCH-08f)
    error("$title is not supported on iOS")
}


@Composable
actual fun ImportDataButton(
    title: String,
    modifier: Modifier,
    snackbar: SnackbarHostState,
) {
    // Not supported on iOS; call sites must check the is...Supported() gate.
    // Failing loudly beats silently rendering nothing (ARCH-08f)
    error("$title is not supported on iOS")
}

