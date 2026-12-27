import SwiftUI

/// Le temps écoulé, que le système fait avancer sans l'app ; arrêté et plus pâle en pause.
struct Chrono: View {
    let timer: TimerActivityAttributes.ContentState
    let size: CGFloat
    let colors: CardColors
    let alignment: TextAlignment

    var body: some View {
        Group {
            if let paused = timer.pausedTime {
                Text(paused).foregroundStyle(colors.text3)
            } else {
                Text(timer.zeroAt, style: .timer).foregroundStyle(colors.text)
            }
        }
        .font(.system(size: size, weight: .bold))
        .monospacedDigit()
        .tracking(-0.02 * size)
        .lineLimit(1)
        .minimumScaleFactor(0.6)
        // Un chrono du système prend toute la largeur qu'on lui laisse.
        .multilineTextAlignment(alignment)
    }
}
