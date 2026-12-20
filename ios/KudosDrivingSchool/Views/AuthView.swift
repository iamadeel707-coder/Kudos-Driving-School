import SwiftUI

struct AuthView: View {
    @EnvironmentObject private var appState: KudosAppState
    @State private var isLoading = false

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                // Hero banner
                ZStack(alignment: .bottomLeading) {
                    Image("AuthHeroBanner")
                        .resizable()
                        .scaledToFill()
                        .frame(height: 280)
                        .clipped()

                    LinearGradient(
                        colors: [
                            KudosColors.black.opacity(0.55),
                            KudosColors.black.opacity(0.82),
                            KudosColors.black.opacity(0.96)
                        ],
                        startPoint: .top,
                        endPoint: .bottom
                    )

                    VStack(alignment: .leading, spacing: 12) {
                        Image("KudosLogo")
                            .resizable()
                            .scaledToFill()
                            .frame(width: 68, height: 68)
                            .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 20, style: .continuous)
                                    .stroke(KudosColors.yellow, lineWidth: 1.5)
                            )

                        Text("Kudos Driving School")
                            .font(.largeTitle.bold())
                            .foregroundStyle(.white)

                        HStack(spacing: 8) {
                            RoundedRectangle(cornerRadius: 2)
                                .fill(KudosColors.yellow)
                                .frame(width: 18, height: 3)
                            Text("Instructor & Leads Hub")
                                .font(.subheadline)
                                .foregroundStyle(.white.opacity(0.85))
                        }
                    }
                    .padding(.horizontal, 24)
                    .padding(.bottom, 24)

                    Rectangle()
                        .fill(KudosColors.yellow)
                        .frame(height: 3)
                        .frame(maxWidth: .infinity)
                }
                .frame(height: 280)

                // Sign-In card body
                VStack(alignment: .leading, spacing: 16) {
                    Text("Welcome back")
                        .font(.title2.bold())
                        .foregroundStyle(KudosColors.primaryText)

                    Text("Sign in with your authorized Google account. Admins and instructors are routed automatically.")
                        .font(.subheadline)
                        .foregroundStyle(KudosColors.secondaryText)

                    VStack(spacing: 14) {
                        featureRow(icon: "shield.lefthalf.filled", title: "Admin Control Room", subtitle: "Live fleet map, postcode lookup & instant leads")
                        featureRow(icon: "location.fill", title: "Smart Auto-Allocation", subtitle: "Nearest-instructor matching with live chat sync")
                        featureRow(icon: "checkmark.seal.fill", title: "Duty-Hours GPS Only", subtitle: "Shares location only while switched Online")
                    }
                    .padding(18)
                    .background(KudosColors.cardBackground)
                    .clipShape(RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous)
                            .stroke(KudosColors.border, lineWidth: 1)
                    )

                    if let error = appState.authError {
                        Text(error)
                            .font(.caption)
                            .foregroundStyle(KudosColors.red)
                            .padding(12)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .background(KudosColors.redContainer, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }

                    Button {
                        isLoading = true
                        Task {
                            await appState.signInWithGoogle()
                            isLoading = false
                        }
                    } label: {
                        HStack(spacing: 10) {
                            if isLoading {
                                ProgressView()
                                    .tint(KudosColors.yellow)
                                Text("Signing in…")
                            } else {
                                ZStack {
                                    Circle()
                                        .fill(KudosColors.yellow)
                                        .frame(width: 24, height: 24)
                                    Text("G")
                                        .font(.caption.bold())
                                        .foregroundStyle(KudosColors.black)
                                }
                                Text("Sign in with Google")
                            }
                        }
                        .font(.headline)
                        .foregroundStyle(.white)
                        .frame(maxWidth: .infinity)
                        .frame(height: 54)
                        .background(KudosColors.black, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    }
                    .buttonStyle(KudosScaleButtonStyle())
                    .disabled(isLoading)
                    .padding(.top, 4)

                    HStack(spacing: 6) {
                        Circle()
                            .fill(KudosColors.green)
                            .frame(width: 7, height: 7)
                        Text("Kudos Driving School · Secure Cloud")
                            .font(.caption)
                            .foregroundStyle(KudosColors.secondaryText)
                    }
                    .frame(maxWidth: .infinity)
                }
                .padding(22)
            }
        }
        .background(KudosColors.background.ignoresSafeArea())
        .ignoresSafeArea(edges: .top)
    }

    private func featureRow(icon: String, title: String, subtitle: String) -> some View {
        HStack(alignment: .top, spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(KudosColors.yellowContainer)
                    .frame(width: 38, height: 38)
                Image(systemName: icon)
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(KudosColors.onYellowContainer)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(KudosColors.primaryText)
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(KudosColors.secondaryText)
            }
            Spacer()
        }
    }
}
