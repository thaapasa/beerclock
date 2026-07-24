package fi.tuska.beerclock.util

import platform.Foundation.NSBundle
import platform.UIKit.UIDevice

actual fun getAppVersion(): String {
    val infoDictionary = NSBundle.mainBundle.infoDictionary
    return infoDictionary?.get("CFBundleShortVersionString") as? String ?: "?"
}

actual fun getOSVersion(): String {
    return "${UIDevice.currentDevice.systemName} ${UIDevice.currentDevice.systemVersion}"
}

actual fun getDeviceModel(): String {
    // model, not name: name is the user-assigned device name ("Nick's iPhone"),
    // which is both wrong here and mildly personal (BUG-13)
    return UIDevice.currentDevice.model
}
