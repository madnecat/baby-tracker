import SwiftUI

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
