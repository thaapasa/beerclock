import UIKit
import SwiftUI
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {
    }
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            // Compose must span the full screen and apply safe-area insets
            // itself (Scaffold/TopAppBar/NavigationBar do this); letting
            // SwiftUI inset the view as well doubles every bar's padding
            // (BUG-16). .all also covers the keyboard, which Compose handles.
            .ignoresSafeArea(.all)
    }
}
