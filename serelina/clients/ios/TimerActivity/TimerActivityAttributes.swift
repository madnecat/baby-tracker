import ActivityKit
import Foundation

/// Ce que l'app (Serelina) envoie à la carte de l'écran verrouillé (SerelinaTimers). Ce dossier est compilé dans les deux.
/// Le contenu vient du code commun, déjà écrit dans la langue de l'app : `LockScreenCard`, clients/ui.
@available(iOS 17.0, *)
struct TimerActivityAttributes: ActivityAttributes {
    struct ContentState: Codable, Hashable, Sendable {
        struct Action: Codable, Hashable, Sendable {
            let label: String
            let isMain: Bool
            /// À rendre tel quel au code commun.
            let press: String
        }

        let person: String
        /// Le repère de type : feeding, sleep, outing, contraction, other.
        let mark: String
        let title: String
        /// Quand le chrono valait zéro.
        let zeroAt: Date
        /// Le chrono arrêté d'un minuteur en pause.
        let pausedTime: String?
        /// Une ligne de plus, vraie jusqu'à la date de péremption.
        let note: String?
        /// Un appui qui n'a pas abouti.
        var warning: String?
        let actions: [Action]
    }

    let id: String
}
