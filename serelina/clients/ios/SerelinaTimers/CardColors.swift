import SwiftUI

/// Les couleurs de la charte, comme BrandColors.kt et SerelinaColors.kt : cette carte ne contient pas le code commun.
struct CardColors {
    let ground: Color
    let text: Color
    let text2: Color
    let text3: Color
    let secondaryFill: Color
    let onPrimary: Color
    /// Le repère du sommeil et des sorties.
    let sleep: Color

    static let light = CardColors(
        ground: .cream,
        text: .indigoInk,
        text2: .slate,
        text3: .indigoInk.opacity(0.4),
        secondaryFill: .slate.opacity(0.14),
        onPrimary: .cream,
        sleep: .indigoInk
    )
    static let indigo = onDark(.indigoInk)
    static let dark = onDark(.night)

    private static func onDark(_ ground: Color) -> CardColors {
        CardColors(
            ground: ground,
            text: .cream,
            text2: .cream.opacity(0.65),
            text3: .cream.opacity(0.4),
            secondaryFill: .cream.opacity(0.14),
            onPrimary: .night,
            sleep: .slate
        )
    }
}

extension Color {
    static let indigoInk = Color(hex: 0x1A1D3A)
    static let night = Color(hex: 0x12142A)
    static let slate = Color(hex: 0x3B5A7A)
    static let sand = Color(hex: 0xC9A46C)
    static let cream = Color(hex: 0xF7F3EC)

    private init(hex: UInt32) {
        self.init(red: Double(hex >> 16 & 0xFF) / 255, green: Double(hex >> 8 & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}
