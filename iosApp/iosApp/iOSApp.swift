import SwiftUI
import ComposeApp

@main
struct iOSApp: App {
    init() {
        // Kotlin's initKoin() (di/Koin.kt); the ObjC export renames it to
        // doInitKoin to disambiguate from the overload taking a configurator
        KoinKt.doInitKoin()
    }

	var body: some Scene {
		WindowGroup {
			ContentView()
		}
	}
}
