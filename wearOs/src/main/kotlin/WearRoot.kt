package fi.tuska.beerclock

/**
 * Sentinel for "no timestamp received from the phone yet". Epoch zero means a
 * missing status reads as fully burned off / day long over, instead of a value
 * that changed on every process start.
 */
const val defaultTime = 0L
