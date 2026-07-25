package fi.tuska.beerclock.backup.data

import android.content.Context
import android.net.Uri
import androidx.compose.material3.SnackbarHostState
import fi.tuska.beerclock.backup.processLocally
import fi.tuska.beerclock.database.BackupVersionTooNewException
import fi.tuska.beerclock.database.BeerDatabase
import fi.tuska.beerclock.database.importDatabaseFromBackup
import fi.tuska.beerclock.di.koinGet
import fi.tuska.beerclock.localization.Strings
import fi.tuska.beerclock.wear.WearSyncService
import fi.tuska.beerclock.logging.getLogger
import kotlinx.coroutines.Dispatchers
import fi.tuska.beerclock.ui.composables.launch
import app.cash.sqldelight.db.SqlDriver
import kotlin.time.Clock

private val logger = getLogger("ImportData")

class ImportDataViewModel(
    context: Context,
    snackbar: SnackbarHostState,
    private val db: BeerDatabase = koinGet(),
    private val sqlDriver: SqlDriver = koinGet(),
    private val wearSync: WearSyncService = koinGet(),
) : ImportExportViewModel(context, snackbar) {

    fun import(sourceFile: Uri) {
        if (processing) return
        processing = true
        val strings = Strings.get()
        launch(Dispatchers.IO) {
            try {
                val startTime = Clock.System.now()
                val displayName = getDisplayName(sourceFile)
                val importInfo = verifyBackupFile(sourceFile)
                logger.info("Importing $sourceFile ($displayName)")
                // Copy to a temp file and replace the live DB content inside a
                // single transaction on the open connection (see BUG-02); a
                // failure or cancellation rolls back instead of corrupting
                sourceFile.processLocally(context, suffix = ".db") { temp ->
                    importDatabaseFromBackup(context, db, sqlDriver, temp)
                }
                val delta = Clock.System.now() - startTime
                logger.info("Imported DB content in $delta")
                // Imported data replaces everything the watch shows (WEAR-02)
                wearSync.triggerSync()
                showMessage(
                    strings.settings.importDataMsgComplete(
                        displayName,
                        libraryDrinks = importInfo.drinkLibraryEntries,
                        records = importInfo.drinkRecordEntries
                    )
                )
            } catch (e: BackupVersionTooNewException) {
                logger.error("Backup is from a newer app version: ${e.message}")
                showMessage(strings.settings.importDataMsgTooNew)
            } catch (e: Exception) {
                logger.error("Error importing data file: ${e.stackTraceToString()}")
                showMessage(strings.settings.importDataMsgError)
            } finally {
                processing = false
            }
        }
    }
}
