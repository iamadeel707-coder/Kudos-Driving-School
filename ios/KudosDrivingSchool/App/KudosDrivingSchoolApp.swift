import SwiftUI
import FirebaseCore
import GoogleSignIn

@main
struct KudosDrivingSchoolApp: App {
    @StateObject private var appState = KudosAppState()
    @State private var showSplash = true

    init() {
        FirebaseApp.configure()
    }

    var body: some Scene {
        WindowGroup {
            ZStack {
                KudosRootView()
                    .environmentObject(appState)
                    .onOpenURL { url in
                        GIDSignIn.sharedInstance.handle(url)
                    }
                    .task {
                        await appState.restoreExistingSession()
                    }

                if showSplash {
                    KudosSplashOverlay {
                        showSplash = false
                    }
                    .transition(.opacity.combined(with: .scale(scale: 1.06)))
                    .zIndex(100)
                }
            }
        }
    }
}

private struct KudosRootView: View {
    @EnvironmentObject private var appState: KudosAppState

    var body: some View {
        Group {
            if appState.isCheckingAuth {
                ZStack {
                    KudosColors.background.ignoresSafeArea()
                    VStack(spacing: 14) {
                        ProgressView()
                            .tint(KudosColors.primaryText)
                        Text("Syncing Kudos Driving School…")
                            .font(.subheadline)
                            .foregroundStyle(KudosColors.secondaryText)
                    }
                }
            } else if let session = appState.session {
                if session.role == .admin {
                    AdminHomeView()
                } else {
                    InstructorDashboardView()
                }
            } else {
                AuthView()
            }
        }
        .alert("Notice", isPresented: Binding(
            get: { appState.bannerMessage != nil },
            set: { if !$0 { appState.bannerMessage = nil } }
        )) {
            Button("OK") { appState.bannerMessage = nil }
        } message: {
            Text(appState.bannerMessage ?? "")
        }
    }
}
