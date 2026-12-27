import SwiftUI

struct ActionRow: View {
    let actions: [TimerActivityAttributes.ContentState.Action]
    let colors: CardColors

    var body: some View {
        HStack(spacing: 8) {
            ForEach(actions, id: \.press) { ActionButton(action: $0, colors: colors, height: 44) }
        }
    }
}

/// Agit sans ouvrir l'app (`TimerPressIntent`).
struct ActionButton: View {
    let action: TimerActivityAttributes.ContentState.Action
    let colors: CardColors
    let height: CGFloat

    var body: some View {
        Button(intent: TimerPressIntent(press: action.press)) {
            Text(action.label)
                .font(.system(size: 15, weight: .semibold))
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .padding(.horizontal, 8)
                .frame(maxWidth: .infinity, minHeight: height)
                .foregroundStyle(action.isMain ? colors.onPrimary : colors.text)
                .background(action.isMain ? colors.text : colors.secondaryFill, in: Capsule())
        }
        .buttonStyle(.plain)
    }
}
