import ActivityKit
import SerelinaUi

/// Les minuteurs sur l'écran verrouillé, en activités en direct. Quoi montrer et quand : le code commun (`LockScreenSync`).
@available(iOS 17.0, *)
@MainActor
final class LockScreenActivities: NSObject, @preconcurrency LockScreen {
    private typealias TimerActivity = Activity<TimerActivityAttributes>

    /// Le dernier changement demandé. Chacun attend le précédent : iOS ne garantit pas leur ordre.
    private var lastChange: Task<Void, Never>?

    /// Branche les boutons des cartes sur le code commun.
    func receivePresses() {
        let presses = MainViewControllerKt.lockScreenPresses(lockScreen: self)
        TimerPresses.handler = { [weak self] press in
            await withCheckedContinuation { done in
                presses.press(press: press) { done.resume() }
            }
            // iOS peut rendormir l'app dès la fin de l'appui : la carte doit être à jour avant.
            await self?.lastChange?.value
        }
    }

    func shown() -> [String] {
        TimerActivity.activities.filter { $0.activityState != .dismissed }.map(\.attributes.id)
    }

    func show(card: LockScreenCard) -> Bool {
        let id = card.id
        let state = TimerActivityAttributes.ContentState(card)
        let staleDate = card.staleAt.map { Date(milliseconds: $0.int64Value) }
        let open = TimerActivity.activities.first { $0.attributes.id == id }
        if let open, open.activityState != .ended {
            change { await Self.update(id, state, staleDate) }
            return true
        }
        // iOS arrête une activité au bout de 8 heures, au milieu d'une longue nuit : une neuve la remplace.
        if open != nil { remove(id: id) }
        // Échoue si les activités en direct sont coupées dans les réglages de l'iPhone, ou si l'app n'est pas à l'écran.
        let content = ActivityContent(state: state, staleDate: staleDate)
        return (try? TimerActivity.request(attributes: TimerActivityAttributes(id: id), content: content)) != nil
    }

    func warn(id: String, text: String) {
        guard let content = TimerActivity.activities.first(where: { $0.attributes.id == id })?.content else { return }
        var state = content.state
        state.note = text
        let staleDate = content.staleDate
        change { [state] in await Self.update(id, state, staleDate) }
    }

    func remove(id: String) {
        // Celles d'aujourd'hui seulement : une neuve du même nom peut s'ouvrir juste après.
        let old = Set(TimerActivity.activities.filter { $0.attributes.id == id }.map(\.id))
        change { await Self.end(old) }
    }

    private func change(_ action: @escaping @Sendable () async -> Void) {
        lastChange = Task { [lastChange] in
            await lastChange?.value
            await action()
        }
    }

    private nonisolated static func update(_ id: String, _ state: TimerActivityAttributes.ContentState, _ staleDate: Date?) async {
        for activity in TimerActivity.activities where activity.attributes.id == id && activity.activityState != .ended {
            await activity.update(ActivityContent(state: state, staleDate: staleDate))
        }
    }

    private nonisolated static func end(_ ids: Set<String>) async {
        for activity in TimerActivity.activities where ids.contains(activity.id) {
            await activity.end(nil, dismissalPolicy: .immediate)
        }
    }
}

@available(iOS 17.0, *)
private extension TimerActivityAttributes.ContentState {
    init(_ card: LockScreenCard) {
        self.init(
            person: card.person,
            mark: card.mark,
            title: card.title,
            zeroAt: Date(milliseconds: card.zeroAt),
            pausedTime: card.pausedTime,
            note: card.note,
            actions: card.buttons.map { Action(label: $0.label, isMain: $0.main, press: $0.press) }
        )
    }
}

private extension Date {
    init(milliseconds: Int64) {
        self.init(timeIntervalSince1970: Double(milliseconds) / 1000)
    }
}
