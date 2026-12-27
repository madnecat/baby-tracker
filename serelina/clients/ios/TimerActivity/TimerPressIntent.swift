import AppIntents

/// Un appui sur un bouton de la carte. iOS l'exécute dans l'app sans l'ouvrir, et la relance au besoin. iPhone verrouillé, il demande
/// d'abord Face ID ou le code, quelle que soit `authenticationPolicy`.
@available(iOS 17.0, *)
struct TimerPressIntent: LiveActivityIntent {
    static let title: LocalizedStringResource = "Timer"
    /// Pas dans l'app Raccourcis : seule une carte sait remplir `press`.
    static let isDiscoverable = false
    static let authenticationPolicy: IntentAuthenticationPolicy = .alwaysAllowed

    @Parameter(title: "Press")
    var press: String

    init() {}

    init(press: String) {
        self.press = press
    }

    @MainActor
    func perform() async throws -> some IntentResult {
        await TimerPresses.handler?(press)
        return .result()
    }
}

/// L'app y met ce que font les boutons (LockScreenActivities.swift). Reste vide dans la carte, qui ne les exécute jamais.
@MainActor
enum TimerPresses {
    static var handler: ((String) async -> Void)?
}
