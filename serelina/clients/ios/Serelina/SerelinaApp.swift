import SerelinaUi
import SwiftUI

/// L'app iOS : une coquille autour du code commun (clients/ui).
@main
struct SerelinaApp: App {
    /// Heure et batterie claires, comme pendant le lancement (Info.plist). Ensuite, l'écran affiché décide.
    @State private var lightTopIcons = true

    var body: some Scene {
        WindowGroup {
            CommonScreen(onLightTopIcons: { lightTopIcons = $0 })
                // Compose gère lui-même l'encoche, la barre d'accueil et le clavier.
                .ignoresSafeArea()
                // SwiftUI n'a pas de réglage pour ces seules icônes : elles suivent le thème, tout comme le clavier.
                .preferredColorScheme(lightTopIcons ? .dark : .light)
        }
    }
}

/// Affiche dans SwiftUI l'écran écrit en Compose (MainViewController.kt).
private struct CommonScreen: UIViewControllerRepresentable {
    let onLightTopIcons: @MainActor (Bool) -> Void

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(onLightTopIcons: { light in
            // Au tour suivant : SwiftUI refuse qu'on change son état pendant qu'il construit l'écran.
            let isLight = light.boolValue
            Task { @MainActor in onLightTopIcons(isLight) }
        })
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
