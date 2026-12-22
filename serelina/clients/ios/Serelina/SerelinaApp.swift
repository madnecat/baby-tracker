import SerelinaUi
import SwiftUI

/// L'app iOS : une coquille autour du code commun (clients/ui).
@main
struct SerelinaApp: App {
    var body: some Scene {
        WindowGroup {
            CommonScreen()
                // Compose gère lui-même l'encoche, la barre d'accueil et le clavier.
                .ignoresSafeArea()
                // Heure et batterie claires sur l'Indigo. À revoir avec les thèmes : C-202 (Design system en Compose).
                .preferredColorScheme(.dark)
        }
    }
}

/// Affiche dans SwiftUI l'écran écrit en Compose (MainViewController.kt).
private struct CommonScreen: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
