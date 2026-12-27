import SwiftUI
import WidgetKit

/// La carte de l'écran verrouillé : planche H2.5 pour un minuteur, H8.7 pour les contractions.
struct LockScreenCardView: View {
    let timer: TimerActivityAttributes.ContentState
    let isStale: Bool

    @Environment(\.colorScheme) private var scheme

    private var isContraction: Bool { timer.mark == "contraction" }

    /// Un minuteur est toujours sombre, il sert surtout la nuit ; les contractions suivent le thème de l'iPhone.
    private var colors: CardColors {
        if scheme == .dark { return .dark }
        return isContraction ? .light : .indigo
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            header
            if isContraction { contraction } else { running }
        }
        .padding(.horizontal, 16)
        // iOS coupe une carte de plus de 160 points de haut.
        .padding(.vertical, 14)
        .dynamicTypeSize(...DynamicTypeSize.large)
        .activityBackgroundTint(colors.ground)
        .activitySystemActionForegroundColor(colors.text)
    }

    private var header: some View {
        HStack(spacing: 8) {
            TypeMark(mark: timer.mark, colors: colors)
            Text(verbatim: "SERELINA").font(.system(size: 13, weight: .semibold)).tracking(2.6)
            Spacer()
            Text(timer.person).font(.system(size: 13)).lineLimit(1)
        }
        .foregroundStyle(colors.text2)
    }

    @ViewBuilder private var running: some View {
        HStack(alignment: .firstTextBaseline) {
            // Un appui qui n'a pas abouti le dit à la place du titre : une ligne de plus ne tiendrait pas.
            Text(timer.note ?? timer.title)
                .font(.system(size: timer.note == nil ? 17 : 15, weight: .semibold))
                .lineLimit(2)
                .minimumScaleFactor(0.8)
                .foregroundStyle(colors.text)
            Spacer(minLength: 12)
            Chrono(timer: timer, size: 40, colors: colors, alignment: .trailing)
        }
        ActionRow(actions: timer.actions, colors: colors)
    }

    private var contraction: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(timer.title).font(.system(size: 13)).foregroundStyle(colors.text2)
                Chrono(timer: timer, size: 28, colors: colors, alignment: .leading)
                // Une heure après la dernière, la moyenne ne dit plus rien.
                if let note = timer.note, !isStale {
                    Text(note).font(.system(size: 13)).foregroundStyle(colors.text2).lineLimit(2)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            ForEach(timer.actions, id: \.press) { ActionButton(action: $0, colors: colors, height: 56).frame(width: 112) }
        }
    }
}

/// Le temps écoulé, que le système fait avancer sans l'app ; arrêté et plus pâle en pause.
struct Chrono: View {
    let timer: TimerActivityAttributes.ContentState
    let size: CGFloat
    let colors: CardColors
    let alignment: TextAlignment

    var body: some View {
        Group {
            if let paused = timer.pausedTime {
                Text(paused).foregroundStyle(colors.text2)
            } else {
                Text(timer.zeroAt, style: .timer).foregroundStyle(colors.text)
            }
        }
        .font(.system(size: size, weight: .bold))
        .monospacedDigit()
        .lineLimit(1)
        .minimumScaleFactor(0.6)
        // Un chrono du système prend toute la largeur qu'on lui laisse.
        .multilineTextAlignment(alignment)
    }
}
