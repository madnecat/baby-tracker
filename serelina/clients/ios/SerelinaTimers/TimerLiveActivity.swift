import SwiftUI
import WidgetKit

/// Le minuteur sur l'écran verrouillé et dans la Dynamic Island. Un programme à part, qu'iOS lance seul : il dessine ce que
/// l'app lui a envoyé, sans réseau ni session.
@main
struct TimerLiveActivity: Widget {
    var body: some WidgetConfiguration {
        ActivityConfiguration(for: TimerActivityAttributes.self) { context in
            LockScreenCardView(timer: context.state, isStale: context.isStale)
        } dynamicIsland: { context in
            let timer = context.state
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    HStack(spacing: 8) {
                        TypeMark(mark: timer.mark, colors: .dark)
                        Text(timer.person).font(.system(size: 13)).foregroundStyle(CardColors.dark.text2)
                    }
                    .padding(.leading, 4)
                }
                DynamicIslandExpandedRegion(.trailing) {
                    Chrono(timer: timer, size: 28, colors: .dark, alignment: .trailing)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack(alignment: .leading, spacing: 10) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(timer.title).font(.system(size: 15, weight: .semibold)).foregroundStyle(CardColors.dark.text)
                            if let line = timer.line(isStale: context.isStale) {
                                Text(line).font(.system(size: 13)).foregroundStyle(CardColors.dark.text2)
                            }
                        }
                        ActionRow(actions: timer.actions, colors: .dark)
                    }
                }
            } compactLeading: {
                TypeMark(mark: timer.mark, colors: .dark).padding(.leading, 4)
            } compactTrailing: {
                Chrono(timer: timer, size: 14, colors: .dark, alignment: .trailing).frame(maxWidth: 56)
            } minimal: {
                TypeMark(mark: timer.mark, colors: .dark)
            }
        }
    }
}
