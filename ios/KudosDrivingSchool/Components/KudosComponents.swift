import SwiftUI

struct WindowPopupMessage: Identifiable, Equatable {
    let id = UUID()
    let title: String
    let subtitle: String
    let systemImage: String
}

// MARK: - Animated Splash Logo Overlay
struct KudosSplashOverlay: View {
    let onFinished: () -> Void

    @State private var logoScale: CGFloat = 0.35
    @State private var logoRotation: Double = -12
    @State private var haloPulse = false
    @State private var textOpacity: Double = 0
    @State private var textOffset: CGFloat = 24
    @State private var progress: CGFloat = 0

    var body: some View {
        ZStack {
            LinearGradient(
                colors: [Color(hex: 0x0A0A0A), KudosColors.black, Color(hex: 0x1E1C14)],
                startPoint: .top,
                endPoint: .bottom
            )
            .ignoresSafeArea()

            VStack(spacing: 16) {
                ZStack {
                    Circle()
                        .fill(KudosColors.yellow.opacity(haloPulse ? 0.12 : 0.40))
                        .frame(width: 142, height: 142)
                        .scaleEffect(haloPulse ? 1.28 : 0.88)

                    Image("KudosLogo")
                        .resizable()
                        .scaledToFill()
                        .frame(width: 108, height: 108)
                        .clipShape(RoundedRectangle(cornerRadius: 26, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 26, style: .continuous)
                                .stroke(KudosColors.yellow, lineWidth: 2.5)
                        )
                        .scaleEffect(logoScale)
                        .rotationEffect(.degrees(logoRotation))
                }

                VStack(spacing: 6) {
                    Text("Kudos Driving School")
                        .font(.title2.bold())
                        .foregroundStyle(.white)
                    Text("Live Leads & Instructor Hub")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(KudosColors.yellow)

                    ZStack(alignment: .leading) {
                        Capsule()
                            .fill(Color.white.opacity(0.18))
                            .frame(width: 144, height: 4)
                        Capsule()
                            .fill(KudosColors.yellow)
                            .frame(width: 144 * progress, height: 4)
                    }
                    .padding(.top, 14)
                }
                .opacity(textOpacity)
                .offset(y: textOffset)
            }
            .padding(24)
        }
        .onAppear {
            withAnimation(.spring(response: 0.55, dampingFraction: 0.6)) {
                logoScale = 1.0
                logoRotation = 0
            }
            withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) {
                haloPulse = true
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.18) {
                withAnimation(.spring(response: 0.45, dampingFraction: 0.78)) {
                    textOpacity = 1
                    textOffset = 0
                }
                withAnimation(.linear(duration: 0.9)) {
                    progress = 1
                }
            }
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.35) {
                withAnimation(.easeInOut(duration: 0.28)) {
                    onFinished()
                }
            }
        }
    }
}

// MARK: - Top Window Popup Banner
struct KudosWindowPopupBanner: View {
    @Binding var popup: WindowPopupMessage?

    var body: some View {
        VStack {
            if let message = popup {
                HStack(spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(KudosColors.yellow)
                            .frame(width: 36, height: 36)
                        Image(systemName: message.systemImage)
                            .font(.system(size: 16, weight: .bold))
                            .foregroundStyle(KudosColors.black)
                    }
                    VStack(alignment: .leading, spacing: 1) {
                        Text(message.title)
                            .font(.subheadline.bold())
                            .foregroundStyle(.white)
                            .lineLimit(1)
                        Text(message.subtitle)
                            .font(.caption)
                            .foregroundStyle(.white.opacity(0.8))
                            .lineLimit(1)
                    }
                    Spacer()
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .background(KudosColors.black)
                .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 18, style: .continuous)
                        .stroke(KudosColors.yellow.opacity(0.8), lineWidth: 1.3)
                )
                .shadow(color: .black.opacity(0.24), radius: 12, y: 6)
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .transition(.move(edge: .top).combined(with: .opacity).combined(with: .scale(scale: 0.92)))
                .onTapGesture {
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.8)) {
                        popup = nil
                    }
                }
                .task(id: message.id) {
                    try? await Task.sleep(for: .seconds(1.8))
                    if popup?.id == message.id {
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.8)) {
                            popup = nil
                        }
                    }
                }
            }
            Spacer()
        }
        .animation(.spring(response: 0.38, dampingFraction: 0.72), value: popup)
    }
}

// MARK: - Status Pills
struct StatusPill: View {
    let label: String
    let background: Color
    let foreground: Color
    var dotColor: Color? = nil

    var body: some View {
        HStack(spacing: 5) {
            if let dotColor {
                Circle()
                    .fill(dotColor)
                    .frame(width: 6.5, height: 6.5)
            }
            Text(label)
                .font(.kudosMono(11, weight: .semibold))
                .foregroundStyle(foreground)
                .lineLimit(1)
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 5)
        .background(background, in: Capsule())
    }
}

struct InquiryStatusBadge: View {
    let status: InquiryStatus
    var urgent: Bool = false

    var body: some View {
        if urgent && (status == .unallocated || status == .available) {
            StatusPill(label: "Urgent", background: KudosColors.redContainer, foreground: KudosColors.red, dotColor: KudosColors.red)
        } else {
            switch status {
            case .available:
                StatusPill(label: "Available", background: KudosColors.blueContainer, foreground: KudosColors.blue, dotColor: KudosColors.blue)
            case .pendingAcceptance:
                StatusPill(label: "Pending", background: KudosColors.amberContainer, foreground: KudosColors.amber, dotColor: KudosColors.amber)
            case .assigned:
                StatusPill(label: "Assigned", background: KudosColors.greenContainer, foreground: KudosColors.green, dotColor: KudosColors.green)
            case .completed:
                StatusPill(label: "Completed", background: KudosColors.yellowContainer, foreground: KudosColors.onYellowContainer)
            case .rejected:
                StatusPill(label: "Rejected", background: KudosColors.slateContainer, foreground: KudosColors.slate, dotColor: KudosColors.slate)
            case .unallocated:
                StatusPill(label: "Unallocated", background: KudosColors.redContainer, foreground: KudosColors.red, dotColor: KudosColors.red)
            }
        }
    }
}

struct DutyStatusBadge: View {
    let status: DutyStatus
    var stale: Bool = false

    var body: some View {
        if status == .online && stale {
            StatusPill(label: "Stale GPS", background: KudosColors.amberContainer, foreground: KudosColors.amber, dotColor: KudosColors.amber)
        } else if status == .online {
            StatusPill(label: "Online", background: KudosColors.greenContainer, foreground: KudosColors.green, dotColor: KudosColors.green)
        } else {
            StatusPill(label: "Offline", background: KudosColors.slateContainer, foreground: KudosColors.slate, dotColor: KudosColors.slate)
        }
    }
}

// MARK: - Section Header
struct KudosSectionHeader: View {
    let title: String
    var subtitle: String? = nil

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.headline)
                .foregroundStyle(KudosColors.primaryText)
            if let subtitle {
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(KudosColors.secondaryText)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

// MARK: - Interactive KPI Metric Card
struct KpiMetricCard: View {
    let label: String
    let value: String
    var subtitle: String? = nil
    let systemImage: String
    let accent: Color
    let tintBackground: Color
    var action: (() -> Void)? = nil

    var body: some View {
        Button {
            action?()
        } label: {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    ZStack {
                        RoundedRectangle(cornerRadius: 11, style: .continuous)
                            .fill(tintBackground)
                            .frame(width: 34, height: 34)
                        Image(systemName: systemImage)
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(accent)
                    }
                    Spacer()
                    Text(value)
                        .font(.kudosMono(22, weight: .bold))
                        .foregroundStyle(KudosColors.primaryText)
                        .contentTransition(.numericText())
                }

                HStack(alignment: .center, spacing: 4) {
                    VStack(alignment: .leading, spacing: 1) {
                        Text(label)
                            .font(.caption.weight(.medium))
                            .foregroundStyle(KudosColors.secondaryText)
                            .lineLimit(1)
                        if let subtitle {
                            Text(subtitle)
                                .font(.kudosMono(10, weight: .semibold))
                                .foregroundStyle(accent)
                                .lineLimit(1)
                        }
                    }
                    Spacer(minLength: 0)
                    if action != nil {
                        Image(systemName: "chevron.right")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(KudosColors.secondaryText.opacity(0.7))
                    }
                }
            }
            .padding(14)
            .background(KudosColors.cardBackground)
            .clipShape(RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous)
                    .stroke(KudosColors.border, lineWidth: 1)
            )
        }
        .buttonStyle(KudosScaleButtonStyle())
    }
}

struct KudosScaleButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.96 : 1.0)
            .animation(.spring(response: 0.24, dampingFraction: 0.72), value: configuration.isPressed)
    }
}

// MARK: - Empty State
struct KudosEmptyState: View {
    let systemImage: String
    let title: String
    let message: String
    var buttonTitle: String? = nil
    var action: (() -> Void)? = nil

    var body: some View {
        VStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .fill(KudosColors.yellowContainer)
                    .frame(width: 64, height: 64)
                Image(systemName: systemImage)
                    .font(.system(size: 26, weight: .semibold))
                    .foregroundStyle(KudosColors.onYellowContainer)
            }
            Text(title)
                .font(.headline)
                .foregroundStyle(KudosColors.primaryText)
                .multilineTextAlignment(.center)
            Text(message)
                .font(.subheadline)
                .foregroundStyle(KudosColors.secondaryText)
                .multilineTextAlignment(.center)
            if let buttonTitle, let action {
                Button(action: action) {
                    Text(buttonTitle)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(KudosColors.yellow)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 12)
                        .background(KudosColors.black, in: RoundedRectangle(cornerRadius: KudosRadius.button, style: .continuous))
                }
                .padding(.top, 4)
            }
        }
        .padding(28)
        .frame(maxWidth: .infinity)
    }
}

// MARK: - Filter Pill Strip
struct FilterPillChip: View {
    let title: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(selected ? KudosColors.yellow : KudosColors.primaryText)
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(selected ? KudosColors.black : KudosColors.cardBackground, in: Capsule())
                .overlay(
                    Capsule().stroke(selected ? KudosColors.black : KudosColors.border, lineWidth: 1)
                )
        }
        .buttonStyle(.plain)
    }
}
