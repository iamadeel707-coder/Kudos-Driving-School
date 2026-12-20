import SwiftUI
import UIKit

enum KudosColors {
    // Core Kudos Driving School palette (exact match with Android redesign)
    static let yellow = Color(hex: 0xF5C400)
    static let yellowMuted = Color(hex: 0xD9AE00)
    static let black = Color(hex: 0x171717)

    // Adaptive Light / Dark tokens
    static let background = Color(
        light: UIColor(hex: 0xF7F7F5),
        dark: UIColor(hex: 0x0E0E0F)
    )
    static let cardBackground = Color(
        light: UIColor(hex: 0xFFFFFF),
        dark: UIColor(hex: 0x18181A)
    )
    static let surfaceVariant = Color(
        light: UIColor(hex: 0xF0F0EC),
        dark: UIColor(hex: 0x232326)
    )
    static let primaryText = Color(
        light: UIColor(hex: 0x171717),
        dark: UIColor(hex: 0xF5F5F7)
    )
    static let secondaryText = Color(
        light: UIColor(hex: 0x777777),
        dark: UIColor(hex: 0xA1A1A6)
    )
    static let border = Color(
        light: UIColor(hex: 0xEAEAEA),
        dark: UIColor(hex: 0x2A2A2E)
    )
    static let yellowContainer = Color(
        light: UIColor(hex: 0xFFF4C2),
        dark: UIColor(hex: 0x332B00)
    )
    static let onYellowContainer = Color(
        light: UIColor(hex: 0x1F1900),
        dark: UIColor(hex: 0xF5C400)
    )

    // Status tokens
    static let green = Color(hex: 0x16A34A)
    static let greenContainer = Color(
        light: UIColor(hex: 0xE7F8EE),
        dark: UIColor(hex: 0x11301D)
    )
    static let amber = Color(hex: 0xD97706)
    static let amberContainer = Color(
        light: UIColor(hex: 0xFEF3C7),
        dark: UIColor(hex: 0x332208)
    )
    static let blue = Color(hex: 0x2563EB)
    static let blueContainer = Color(
        light: UIColor(hex: 0xEAF2FF),
        dark: UIColor(hex: 0x102347)
    )
    static let red = Color(hex: 0xDC2626)
    static let redContainer = Color(
        light: UIColor(hex: 0xFEECEC),
        dark: UIColor(hex: 0x381313)
    )
    static let slate = Color(hex: 0x6B7280)
    static let slateContainer = Color(
        light: UIColor(hex: 0xF1F2F4),
        dark: UIColor(hex: 0x27272A)
    )
}

enum KudosRadius {
    static let card: CGFloat = 20
    static let hero: CGFloat = 22
    static let button: CGFloat = 14
    static let pill: CGFloat = 999
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255.0,
            green: Double((hex >> 8) & 0xFF) / 255.0,
            blue: Double(hex & 0xFF) / 255.0,
            opacity: alpha
        )
    }

    init(light: UIColor, dark: UIColor) {
        self.init(uiColor: UIColor { traits in
            traits.userInterfaceStyle == .dark ? dark : light
        })
    }
}

extension UIColor {
    convenience init(hex: UInt32, alpha: CGFloat = 1.0) {
        self.init(
            red: CGFloat((hex >> 16) & 0xFF) / 255.0,
            green: CGFloat((hex >> 8) & 0xFF) / 255.0,
            blue: CGFloat(hex & 0xFF) / 255.0,
            alpha: alpha
        )
    }
}

extension Font {
    static func kudosMono(_ size: CGFloat, weight: Font.Weight = .medium) -> Font {
        .system(size: size, weight: weight, design: .monospaced)
    }
}
