import SwiftUI
import MapKit

struct InstructorDashboardView: View {
    @EnvironmentObject private var appState: KudosAppState
    @StateObject private var locationManager = LocationManager()
    @State private var showConsentAlert = false
    @State private var showLiveChat = false
    @State private var now = Date()

    private let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    private var employee: Employee? { appState.employees.first }
    private var ownLocation: LiveLocation? {
        guard let emp = employee else { return nil }
        return appState.locations.first(where: { $0.employeeId == emp.id })
    }
    private var pendingOffers: [Inquiry] {
        appState.inquiries.filter { $0.parsedStatus == .pendingAcceptance }
    }
    private var assignedLeads: [Inquiry] {
        appState.inquiries.filter { $0.parsedStatus == .assigned }
    }
    private var completedLeads: [Inquiry] {
        appState.inquiries.filter { $0.parsedStatus == .completed }
    }

    var body: some View {
        Group {
            if let emp = employee, emp.active {
                activeDashboard(emp)
            } else {
                pendingActivationView
            }
        }
        .onReceive(timer) { now = $0 }
        .onAppear {
            locationManager.onLocationUpdate = { loc in
                guard let emp = employee, emp.parsedDutyStatus == .online else { return }
                Task {
                    await appState.uploadLiveLocation(
                        employee: emp,
                        lat: loc.coordinate.latitude,
                        lng: loc.coordinate.longitude,
                        accuracy: loc.horizontalAccuracy
                    )
                }
            }
        }
    }

    private func activeDashboard(_ emp: Employee) -> some View {
        let isOnline = emp.parsedDutyStatus == .online
        let fresh = AllocationMath.isFresh(ownLocation, maxMinutes: appState.settings.locationFreshnessMinutes)

        return ZStack(alignment: .bottomTrailing) {
            NavigationStack {
                ScrollView {
                    VStack(spacing: 16) {
                        // Online / Offline Duty Card
                        VStack(alignment: .leading, spacing: 12) {
                            HStack(spacing: 12) {
                                ZStack {
                                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                                        .fill(isOnline ? KudosColors.green : KudosColors.surfaceVariant)
                                        .frame(width: 46, height: 46)
                                    Image(systemName: isOnline ? "location.fill" : "location.slash.fill")
                                        .font(.system(size: 20, weight: .semibold))
                                        .foregroundStyle(isOnline ? .white : KudosColors.secondaryText)
                                }
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(isOnline ? "You are Online" : "You are Offline")
                                        .font(.headline)
                                        .foregroundStyle(isOnline ? KudosColors.green : KudosColors.primaryText)
                                    Text(isOnline ? "GPS: \(AllocationMath.relativeTime(ownLocation?.updatedAt))" : "Switch on to receive nearby leads")
                                        .font(.caption)
                                        .foregroundStyle(KudosColors.secondaryText)
                                }
                                Spacer()
                                Toggle("", isOn: Binding(
                                    get: { isOnline },
                                    set: { newValue in
                                        if newValue {
                                            showConsentAlert = true
                                        } else {
                                            locationManager.stopUpdating()
                                            Task { await appState.updateDutyStatus(employee: emp, goOnline: false) }
                                        }
                                    }
                                ))
                                .labelsHidden()
                                .tint(KudosColors.green)
                            }
                            if isOnline {
                                DutyStatusBadge(status: .online, stale: !fresh)
                            }
                        }
                        .padding(18)
                        .background(isOnline ? KudosColors.greenContainer.opacity(0.6) : KudosColors.cardBackground)
                        .clipShape(RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous)
                                .stroke(isOnline ? KudosColors.green.opacity(0.65) : KudosColors.border, lineWidth: 1.2)
                        )

                        // Map preview
                        Map(initialPosition: .region(MKCoordinateRegion(
                            center: assignedLeads.first?.coordinate ?? pendingOffers.first?.coordinate ?? ownLocation?.coordinate ?? emp.parsedArea.centerCoordinate,
                            span: MKCoordinateSpan(latitudeDelta: 0.08, longitudeDelta: 0.08)
                        ))) {
                            if let loc = ownLocation {
                                Annotation("You", coordinate: loc.coordinate) {
                                    Image(systemName: "car.fill")
                                        .foregroundStyle(.white)
                                        .padding(7)
                                        .background(KudosColors.green, in: Circle())
                                }
                            }
                            ForEach(pendingOffers + assignedLeads) { inq in
                                Annotation(inq.postcode, coordinate: inq.coordinate) {
                                    Image(systemName: "mappin.circle.fill")
                                        .font(.title2)
                                        .foregroundStyle(KudosColors.blue)
                                }
                            }
                        }
                        .frame(height: 190)
                        .clipShape(RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous).stroke(KudosColors.border, lineWidth: 1))

                        // Incoming Offers
                        if !pendingOffers.isEmpty {
                            KudosSectionHeader(title: "Incoming Offers (\(pendingOffers.count))", subtitle: "Respond before the timer expires")
                            ForEach(pendingOffers) { inq in
                                let remaining = max(0, Int((Double(inq.offerExpiresAtMillis) / 1000.0) - now.timeIntervalSince1970))
                                VStack(alignment: .leading, spacing: 12) {
                                    HStack {
                                        Text("New Student Lead").font(.headline)
                                        Spacer()
                                        Text(String(format: "%d:%02d", remaining / 60, remaining % 60))
                                            .font(.kudosMono(12, weight: .bold))
                                            .foregroundStyle(KudosColors.yellow)
                                            .padding(.horizontal, 10)
                                            .padding(.vertical, 4)
                                            .background(KudosColors.black, in: Capsule())
                                    }
                                    Text("\(inq.postcode) · \(inq.parsedArea.displayName)")
                                        .font(.kudosMono(18, weight: .bold))
                                    Text("Distance: \(AllocationMath.formatDistance(inq.distanceKm))")
                                        .font(.kudosMono(13))
                                        .foregroundStyle(KudosColors.secondaryText)
                                    HStack(spacing: 10) {
                                        Button {
                                            Task { await appState.acceptInquiry(inq, employee: emp) }
                                        } label: {
                                            Label("Accept", systemImage: "checkmark")
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundStyle(.white)
                                                .frame(maxWidth: .infinity)
                                                .frame(height: 46)
                                                .background(KudosColors.green, in: RoundedRectangle(cornerRadius: KudosRadius.button, style: .continuous))
                                        }
                                        Button {
                                            Task { await appState.rejectInquiry(inq, employee: emp) }
                                        } label: {
                                            Label("Reject", systemImage: "xmark")
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundStyle(KudosColors.red)
                                                .frame(maxWidth: .infinity)
                                                .frame(height: 46)
                                                .overlay(RoundedRectangle(cornerRadius: KudosRadius.button, style: .continuous).stroke(KudosColors.red, lineWidth: 1))
                                        }
                                    }
                                }
                                .padding(18)
                                .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous))
                                .overlay(RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous).stroke(KudosColors.yellow, lineWidth: 1.8))
                            }
                        }

                        // Assigned Leads
                        KudosSectionHeader(title: "Assigned Leads (\(assignedLeads.count))", subtitle: "Your active student bookings")
                        if assignedLeads.isEmpty {
                            KudosEmptyState(
                                systemImage: "tray",
                                title: "No active bookings",
                                message: isOnline ? "Stay Online with live GPS to receive nearby student offers." : "Switch Online to start receiving inquiries."
                            )
                            .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous))
                            .overlay(RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                        } else {
                            ForEach(assignedLeads) { inq in
                                VStack(alignment: .leading, spacing: 10) {
                                    HStack {
                                        Text(inq.studentName).font(.headline)
                                        Spacer()
                                        InquiryStatusBadge(status: inq.parsedStatus, urgent: inq.urgent)
                                    }
                                    Text("\(inq.address), \(inq.postcode)")
                                        .font(.subheadline)
                                        .foregroundStyle(KudosColors.secondaryText)
                                    HStack(spacing: 10) {
                                        Button {
                                            MessagingHelper.call(phone: inq.phone)
                                        } label: {
                                            Label("Call", systemImage: "phone.fill")
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundStyle(KudosColors.primaryText)
                                                .frame(maxWidth: .infinity)
                                                .frame(height: 46)
                                                .overlay(RoundedRectangle(cornerRadius: KudosRadius.button, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                                        }
                                        Button {
                                            Task { await appState.completeInquiry(inq) }
                                        } label: {
                                            Label("Complete", systemImage: "checkmark.circle.fill")
                                                .font(.subheadline.weight(.semibold))
                                                .foregroundStyle(KudosColors.yellow)
                                                .frame(maxWidth: .infinity)
                                                .frame(height: 46)
                                                .background(KudosColors.black, in: RoundedRectangle(cornerRadius: KudosRadius.button, style: .continuous))
                                        }
                                    }
                                }
                                .padding(18)
                                .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous))
                                .overlay(RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                            }
                        }

                        if !completedLeads.isEmpty {
                            KudosSectionHeader(title: "Completed (\(completedLeads.count))")
                            ForEach(completedLeads) { inq in
                                HStack {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(inq.studentName).font(.subheadline.weight(.semibold))
                                        Text("\(inq.postcode) · \(inq.parsedArea.displayName)")
                                            .font(.kudosMono(11)).foregroundStyle(KudosColors.secondaryText)
                                    }
                                    Spacer()
                                    Image(systemName: "checkmark.circle.fill").foregroundStyle(KudosColors.green)
                                }
                                .padding(14)
                                .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 12)
                    .padding(.bottom, 96)
                }
                .background(KudosColors.background.ignoresSafeArea())
                .navigationTitle(emp.fullName)
                .toolbar {
                    ToolbarItem(placement: .topBarTrailing) {
                        Button { appState.signOut() } label: {
                            Image(systemName: "rectangle.portrait.and.arrow.right")
                        }
                    }
                }
            }

            LiveChatFloatingButton(messageCount: appState.chatMessages.count) {
                showLiveChat = true
                appState.showPopup(title: "Kudos Live Chat", subtitle: "Message admin & fellow instructors", systemImage: "bubble.left.and.bubble.right.fill")
            }
            .padding(.trailing, 16)
            .padding(.bottom, 24)

            KudosWindowPopupBanner(popup: $appState.activePopup)
        }
        .sheet(isPresented: $showLiveChat) {
            LiveChatSheet()
        }
        .alert("Authorised Working-Hours GPS", isPresented: $showConsentAlert) {
            Button("Cancel", role: .cancel) {}
            Button("Agree & Go Online") {
                locationManager.requestPermissionAndStart()
                Task { await appState.updateDutyStatus(employee: emp, goOnline: true) }
            }
        } message: {
            Text("While you switch Online, Kudos Driving School shares your live GPS so nearby student leads can be offered to you. Tracking stops when you switch Offline.")
        }
    }

    private var pendingActivationView: some View {
        ZStack {
            KudosColors.background.ignoresSafeArea()
            VStack(spacing: 16) {
                ZStack {
                    RoundedRectangle(cornerRadius: 22, style: .continuous)
                        .fill(KudosColors.amberContainer)
                        .frame(width: 72, height: 72)
                    Image(systemName: "hourglass")
                        .font(.system(size: 30, weight: .semibold))
                        .foregroundStyle(KudosColors.amber)
                }
                Text("Pending Activation")
                    .font(.title2.bold())
                Text("Ask your Kudos Driving School admin to add your Google email below in the Team tab.")
                    .font(.subheadline)
                    .foregroundStyle(KudosColors.secondaryText)
                    .multilineTextAlignment(.center)
                Text(appState.session?.email ?? "")
                    .font(.kudosMono(13))
                    .padding(14)
                    .frame(maxWidth: .infinity)
                    .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                Button("Sign Out") { appState.signOut() }
                    .font(.headline)
                    .foregroundStyle(KudosColors.yellow)
                    .frame(maxWidth: .infinity)
                    .frame(height: 50)
                    .background(KudosColors.black, in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            }
            .padding(24)
        }
    }
}
