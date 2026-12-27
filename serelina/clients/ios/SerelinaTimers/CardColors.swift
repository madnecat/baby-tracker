import SwiftUI

/// Les couleurs de la charte, comme BrandColors.kt et SerelinaColors.kt : cette carte ne contient pas le code commun.
struct CardColors {
    let ground: Color
    let text: Color
    let text2: Color
    let secondaryFill: Color
    let onPrimary: Color
    /// Le repère du sommeil et des sorties.
    let sleep: Color

    static let light = CardColors(ground: .cream, text: .indigoInk, text2: .slate, secondaryFill: .slate.opacity(0.14), onPrimary: .cream, sleep: .indigoInk)
    static let indigo = onDark(.indigoInk)
    static let dark = onDark(.night)

    private static func onDark(_ ground: Color) -> CardColors {
        CardColors(ground: ground, text: .cream, text2: .cream.opacity(0.65), secondaryFill: .cream.opacity(0.14), onPrimary: .night, sleep: .slate)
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

/// Le repère de type, comme DataMark.kt : un point, une bande hachurée pour une sortie, un bloc pour une contraction.
struct TypeMark: View {
    let mark: String
    let colors: CardColors

    var body: some View {
        switch mark {
        case "feeding": Circle().fill(Color.sand).frame(width: 8, height: 8)
        case "sleep": Circle().fill(colors.sleep).frame(width: 8, height: 8)
        case "outing": Hatch().stroke(Color.slate, lineWidth: 2).frame(width: 14, height: 8).clipShape(RoundedRectangle(cornerRadius: 2))
        case "contraction": RoundedRectangle(cornerRadius: 2).fill(colors.text).frame(width: 12, height: 8)
        default: Circle().fill(colors.text).frame(width: 8, height: 8)
        }
    }
}

/// Des traits à 45°, tous les 6 mesurés en travers.
private struct Hatch: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        for x in stride(from: rect.minX - rect.height, to: rect.maxX, by: 6 * 2.0.squareRoot()) {
            path.move(to: CGPoint(x: x, y: rect.maxY))
            path.addLine(to: CGPoint(x: x + rect.height, y: rect.minY))
        }
        return path
    }
}
