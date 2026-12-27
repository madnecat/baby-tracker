import SerelinaUi
import SwiftUI

/// L'app iOS : une coquille autour du code commun (clients/ui).
@main
struct SerelinaApp: App {
    /// Heure et batterie claires, comme pendant le lancement (Info.plist). Ensuite, l'écran affiché décide.
    @State private var lightTopIcons = true

    /// Les liens d'e-mail et d'invitation qu'iOS donne à l'app. Le code commun les lit et choisit l'écran.
    private let links = ReceivedLinks()

    /// Les minuteurs sur l'écran verrouillé, à partir d'iOS 17 : avant, une activité en direct n'a pas de bouton.
    private let lockScreen: (any LockScreen)?

    /// iOS passe aussi par ici, sans ouvrir de fenêtre, quand on touche un bouton de l'écran verrouillé.
    init() {
        if #available(iOS 17.0, *) {
            let activities = LockScreenActivities()
            activities.receivePresses()
            lockScreen = activities
        } else {
            lockScreen = nil
        }
    }

    var body: some Scene {
        WindowGroup {
            CommonScreen(links: links, lockScreen: lockScreen, onLightTopIcons: { lightTopIcons = $0 })
                // Compose gère lui-même l'encoche, la barre d'accueil et le clavier.
                .ignoresSafeArea()
                // SwiftUI n'a pas de réglage pour ces seules icônes : elles suivent le thème, tout comme le clavier.
                .preferredColorScheme(lightTopIcons ? .dark : .light)
                // Lien universel, ou bouton « Ouvrir dans l'app » de l'app web (P-27).
                .onOpenURL { links.receive(address: $0.absoluteString) }
                // Selon d'où vient le lien (QR code lu par l'appareil photo), iOS le donne par ici. Deux fois le même :
                // l'écran ne s'ouvre qu'une fois.
                .onContinueUserActivity(NSUserActivityTypeBrowsingWeb) { activity in
                    if let url = activity.webpageURL { links.receive(address: url.absoluteString) }
                }
        }
    }
}

/// Affiche dans SwiftUI l'écran écrit en Compose (MainViewController.kt).
private struct CommonScreen: UIViewControllerRepresentable {
    let links: ReceivedLinks
    let lockScreen: (any LockScreen)?
    let onLightTopIcons: @MainActor (Bool) -> Void

    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController(links: links, lockScreen: lockScreen, onLightTopIcons: { light in
            // Au tour suivant : SwiftUI refuse qu'on change son état pendant qu'il construit l'écran.
            let isLight = light.boolValue
            Task { @MainActor in onLightTopIcons(isLight) }
        })
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
