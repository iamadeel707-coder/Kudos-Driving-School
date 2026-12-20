import SwiftUI

enum AdminTab: Int, CaseIterable, Identifiable {
    case overview, map, inquiries, team, rules
    var id: Int { rawValue }

    var title: String {
        switch self {
        case .overview: return "Overview"
        case .map: return "Map"
        case .inquiries: return "Inquiries"
        case .team: return "Team"
        case .rules: return "Rules"
        }
    }

    var systemImage: String {
        switch self {
        case .overview: return "square.grid.2x2.fill"
        case .map: return "map.fill"
        case .inquiries: return "tray.full.fill"
        case .team: return "person.3.fill"
        case .rules: return "slider.horizontal.3"
        }
    }

    var popupSubtitle: String {
        switch self {
        case .overview: return "Tap any card to open its section"
        case .map: return "Track instructors & student pins live"
        case .inquiries: return "Swipe left on any entry to delete"
        case .team: return "Swipe left on any instructor to delete"
        case .rules: return "Auto-allocation, Gmail & WhatsApp"
        }
    }
}

struct AdminHomeView: View {
    @EnvironmentObject private var appState: KudosAppState
    @State private var selectedTab: AdminTab = .overview
    @State private var teamFilter: TeamFilter = .all
    @State private var inquiryFilter: InquiryFilterBucket = .all
    @State private var showCreateInquiry = false
    @State private var showAddEmployee = false
    @State private var editingEmployee: Employee?
    @State private var selectedInquiry: Inquiry?
    @State private var showLiveChat = false
    @State private var showNotifications = false

    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            TabView(selection: $selectedTab) {
                AdminOverviewView(
                    onCreateInquiry: {
                        showCreateInquiry = true
                        appState.showPopup(title: "New Student Inquiry", subtitle: "Validate UK postcode & auto-assign", systemImage: "plus.circle.fill")
                    },
                    onJumpToMap: { selectedTab = .map },
                    onOpenInquiry: { selectedInquiry = $0 },
                    onOpenTeamFilter: { filter in
                        teamFilter = filter
                        selectedTab = .team
                        appState.showPopup(title: "\(filter.rawValue) Instructors", subtitle: "Filtered to \(filter.rawValue.lowercased()) instructors", systemImage: "person.3.fill")
                    },
                    onOpenInquiryFilter: { bucket in
                        inquiryFilter = bucket
                        selectedTab = .inquiries
                        appState.showPopup(title: "\(bucket.rawValue) Inquiries", subtitle: "Filtered to \(bucket.rawValue.lowercased()) leads", systemImage: "tray.full.fill")
                    },
                    onShowNotifications: { showNotifications = true }
                )
                .tag(AdminTab.overview)
                .tabItem { Label(AdminTab.overview.title, systemImage: AdminTab.overview.systemImage) }

                AdminLiveMapView(onOpenInquiry: { selectedInquiry = $0 })
                    .tag(AdminTab.map)
                    .tabItem { Label(AdminTab.map.title, systemImage: AdminTab.map.systemImage) }

                AdminInquiriesView(
                    selectedFilter: $inquiryFilter,
                    onCreateInquiry: { showCreateInquiry = true },
                    onOpenInquiry: { selectedInquiry = $0 }
                )
                .tag(AdminTab.inquiries)
                .tabItem { Label(AdminTab.inquiries.title, systemImage: AdminTab.inquiries.systemImage) }

                AdminTeamView(
                    selectedFilter: $teamFilter,
                    onAddEmployee: {
                        editingEmployee = nil
                        showAddEmployee = true
                    },
                    onEditEmployee: {
                        editingEmployee = $0
                        showAddEmployee = true
                    }
                )
                .tag(AdminTab.team)
                .tabItem { Label(AdminTab.team.title, systemImage: AdminTab.team.systemImage) }

                AdminRulesView()
                    .tag(AdminTab.rules)
                    .tabItem { Label(AdminTab.rules.title, systemImage: AdminTab.rules.systemImage) }
            }
            .tint(KudosColors.primaryText)
            .onChange(of: selectedTab) { _, newTab in
                appState.showPopup(title: newTab.title, subtitle: newTab.popupSubtitle, systemImage: newTab.systemImage)
            }

            // Floating Live Chat button
            LiveChatFloatingButton(messageCount: appState.chatMessages.count) {
                showLiveChat = true
                appState.showPopup(title: "Kudos Live Chat", subtitle: "Instant messaging with instructors", systemImage: "bubble.left.and.bubble.right.fill")
            }
            .padding(.trailing, 16)
            .padding(.bottom, 64)

            // Top bouncing window popup banner
            KudosWindowPopupBanner(popup: $appState.activePopup)
        }
        .sheet(isPresented: $showLiveChat) {
            LiveChatSheet()
        }
        .sheet(isPresented: $showCreateInquiry) {
            CreateInquirySheet()
        }
        .sheet(isPresented: $showAddEmployee) {
            AddEditEmployeeSheet(existing: editingEmployee)
        }
        .sheet(item: $selectedInquiry) { inq in
            let latest = appState.inquiries.first(where: { $0.id == inq.id }) ?? inq
            InquiryDetailSheet(inquiry: latest)
        }
        .sheet(isPresented: $showNotifications) {
            NotificationsSheet()
        }
    }
}

// MARK: - Overview Tab
struct AdminOverviewView: View {
    @EnvironmentObject private var appState: KudosAppState
    let onCreateInquiry: () -> Void
    let onJumpToMap: () -> Void
    let onOpenInquiry: (Inquiry) -> Void
    let onOpenTeamFilter: (TeamFilter) -> Void
    let onOpenInquiryFilter: (InquiryFilterBucket) -> Void
    let onShowNotifications: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    // Obsidian Hero Card
                    VStack(alignment: .leading, spacing: 16) {
                        HStack(alignment: .center) {
                            VStack(alignment: .leading, spacing: 4) {
                                HStack(spacing: 6) {
                                    Circle()
                                        .fill(appState.freshOnlineEmployeesCount > 0 ? KudosColors.green : KudosColors.yellow)
                                        .frame(width: 7, height: 7)
                                    Text("\(appState.freshOnlineEmployeesCount) live now")
                                        .font(.kudosMono(11, weight: .semibold))
                                        .foregroundStyle(KudosColors.yellow)
                                }
                                Text("Kudos Leads Centre")
                                    .font(.title3.bold())
                                    .foregroundStyle(.white)
                                Text("Tap any card below to jump straight into its filtered list.")
                                    .font(.caption)
                                    .foregroundStyle(.white.opacity(0.68))
                            }
                            Spacer()
                            Image("KudosLogo")
                                .resizable()
                                .scaledToFill()
                                .frame(width: 50, height: 50)
                                .clipShape(RoundedRectangle(cornerRadius: 15, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 15, style: .continuous)
                                        .stroke(KudosColors.yellow.opacity(0.72), lineWidth: 1.4)
                                )
                        }

                        HStack(spacing: 10) {
                            Button(action: onCreateInquiry) {
                                Label("New Inquiry", systemImage: "plus")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(KudosColors.black)
                                    .frame(maxWidth: .infinity)
                                    .frame(height: 46)
                                    .background(KudosColors.yellow, in: RoundedRectangle(cornerRadius: KudosRadius.button, style: .continuous))
                            }
                            .buttonStyle(KudosScaleButtonStyle())

                            Button(action: onJumpToMap) {
                                Label("Map", systemImage: "map.fill")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(.white)
                                    .padding(.horizontal, 18)
                                    .frame(height: 46)
                                    .overlay(
                                        RoundedRectangle(cornerRadius: KudosRadius.button, style: .continuous)
                                            .stroke(.white.opacity(0.24), lineWidth: 1)
                                    )
                            }
                            .buttonStyle(KudosScaleButtonStyle())
                        }
                    }
                    .padding(20)
                    .background(KudosColors.black)
                    .clipShape(RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous)
                            .stroke(KudosColors.yellow.opacity(0.28), lineWidth: 1)
                    )

                    if appState.unallocatedInquiriesCount > 0 {
                        Button {
                            onOpenInquiryFilter(.unallocated)
                        } label: {
                            HStack(spacing: 10) {
                                Image(systemName: "exclamationmark.triangle.fill")
                                    .foregroundStyle(KudosColors.red)
                                Text("\(appState.unallocatedInquiriesCount) unallocated inquiry needs attention · Tap to view")
                                    .font(.subheadline.weight(.medium))
                                    .foregroundStyle(KudosColors.red)
                                Spacer()
                            }
                            .padding(14)
                            .background(KudosColors.redContainer, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                            .overlay(
                                RoundedRectangle(cornerRadius: 18, style: .continuous)
                                    .stroke(KudosColors.red.opacity(0.28), lineWidth: 1)
                            )
                        }
                        .buttonStyle(KudosScaleButtonStyle())
                    }

                    // Interactive Fleet Status
                    KudosSectionHeader(title: "Fleet Status", subtitle: "Tap a card to inspect instructors")
                    HStack(spacing: 10) {
                        KpiMetricCard(
                            label: "Instructors",
                            value: "\(appState.employees.count)",
                            systemImage: "person.3.fill",
                            accent: KudosColors.primaryText,
                            tintBackground: KudosColors.yellowContainer
                        ) { onOpenTeamFilter(.all) }

                        KpiMetricCard(
                            label: "Online",
                            value: "\(appState.onlineEmployeesCount)",
                            subtitle: "\(appState.freshOnlineEmployeesCount) live",
                            systemImage: "dot.radiowaves.left.and.right",
                            accent: KudosColors.green,
                            tintBackground: KudosColors.greenContainer
                        ) { onOpenTeamFilter(.online) }

                        KpiMetricCard(
                            label: "Offline",
                            value: "\(appState.offlineEmployeesCount)",
                            systemImage: "moon.fill",
                            accent: KudosColors.slate,
                            tintBackground: KudosColors.slateContainer
                        ) { onOpenTeamFilter(.offline) }
                    }

                    // Interactive Inquiry Pipeline
                    KudosSectionHeader(title: "Inquiry Pipeline", subtitle: "Tap any stage to open those entries")
                    VStack(spacing: 10) {
                        HStack(spacing: 10) {
                            KpiMetricCard(
                                label: "Pending",
                                value: "\(appState.pendingInquiriesCount)",
                                systemImage: "envelope.badge.fill",
                                accent: KudosColors.blue,
                                tintBackground: KudosColors.blueContainer
                            ) { onOpenInquiryFilter(.pending) }

                            KpiMetricCard(
                                label: "Assigned",
                                value: "\(appState.assignedInquiriesCount)",
                                systemImage: "person.badge.clock.fill",
                                accent: KudosColors.green,
                                tintBackground: KudosColors.greenContainer
                            ) { onOpenInquiryFilter(.assigned) }
                        }
                        HStack(spacing: 10) {
                            KpiMetricCard(
                                label: "Completed",
                                value: "\(appState.completedInquiriesCount)",
                                systemImage: "checkmark.circle.fill",
                                accent: KudosColors.primaryText,
                                tintBackground: KudosColors.yellowContainer
                            ) { onOpenInquiryFilter(.completed) }

                            KpiMetricCard(
                                label: "Rejected",
                                value: "\(appState.rejectedInquiriesCount)",
                                systemImage: "xmark.circle.fill",
                                accent: KudosColors.red,
                                tintBackground: KudosColors.redContainer
                            ) { onOpenInquiryFilter(.rejected) }
                        }
                    }

                    // Recent Activity
                    KudosSectionHeader(title: "Recent Activity", subtitle: "Latest automated & manual allocations")
                    if appState.history.isEmpty {
                        Text("No activity yet. Create an inquiry to see live allocation events.")
                            .font(.caption)
                            .foregroundStyle(KudosColors.secondaryText)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(16)
                            .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                    } else {
                        VStack(spacing: 10) {
                            ForEach(appState.history.prefix(8)) { event in
                                Button {
                                    if let linked = appState.inquiries.first(where: { $0.id == event.inquiryId }) {
                                        onOpenInquiry(linked)
                                    }
                                } label: {
                                    HStack {
                                        VStack(alignment: .leading, spacing: 2) {
                                            Text("\(event.action.capitalized) · \(event.studentName)")
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundStyle(KudosColors.primaryText)
                                                .lineLimit(1)
                                            Text(event.details)
                                                .font(.caption)
                                                .foregroundStyle(KudosColors.secondaryText)
                                                .lineLimit(2)
                                        }
                                        Spacer()
                                        VStack(alignment: .trailing, spacing: 2) {
                                            Text(event.postcode)
                                                .font(.kudosMono(11, weight: .semibold))
                                                .foregroundStyle(KudosColors.primaryText)
                                            Text(AllocationMath.shortTime(event.createdAt))
                                                .font(.kudosMono(10))
                                                .foregroundStyle(KudosColors.secondaryText)
                                        }
                                    }
                                    .padding(14)
                                    .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                                    .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 12)
                .padding(.bottom, 96)
            }
            .background(KudosColors.background.ignoresSafeArea())
            .navigationTitle("Kudos")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    HStack(spacing: 12) {
                        Button(action: onShowNotifications) {
                            ZStack(alignment: .topTrailing) {
                                Image(systemName: "bell.fill")
                                if appState.unreadNotificationsCount > 0 {
                                    Circle()
                                        .fill(KudosColors.red)
                                        .frame(width: 8, height: 8)
                                        .offset(x: 3, y: -3)
                                }
                            }
                        }
                        Button { appState.signOut() } label: {
                            Image(systemName: "rectangle.portrait.and.arrow.right")
                        }
                    }
                }
            }
        }
    }
}
