import SwiftUI
import MapKit

struct AdminLiveMapView: View {
    @EnvironmentObject private var appState: KudosAppState
    @State private var selectedArea: ServiceArea? = nil
    @State private var selectedInquiry: Inquiry? = nil
    @State private var selectedEmployee: Employee? = nil
    let onOpenInquiry: (Inquiry) -> Void

    private var cameraRegion: MKCoordinateRegion {
        let center = selectedArea?.centerCoordinate ?? CLLocationCoordinate2D(latitude: 52.0, longitude: -1.05)
        let span = selectedArea == nil
            ? MKCoordinateSpan(latitudeDelta: 2.1, longitudeDelta: 2.6)
            : MKCoordinateSpan(latitudeDelta: 0.16, longitudeDelta: 0.18)
        return MKCoordinateRegion(center: center, span: span)
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 10) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        FilterPillChip(title: "All Areas", selected: selectedArea == nil) { selectedArea = nil }
                        FilterPillChip(title: "Birmingham", selected: selectedArea == .birmingham) { selectedArea = .birmingham }
                        FilterPillChip(title: "SW London", selected: selectedArea == .southWestLondon) { selectedArea = .southWestLondon }
                    }
                    .padding(.horizontal, 16)
                }

                Map(initialPosition: .region(cameraRegion)) {
                    ForEach(appState.employees.filter { selectedArea == nil || $0.parsedArea == selectedArea }) { emp in
                        if let loc = appState.locations.first(where: { $0.employeeId == emp.id }) {
                            Annotation(emp.fullName, coordinate: loc.coordinate) {
                                Button {
                                    selectedEmployee = emp
                                    selectedInquiry = nil
                                } label: {
                                    Image(systemName: "car.fill")
                                        .font(.system(size: 13, weight: .bold))
                                        .foregroundStyle(.white)
                                        .padding(8)
                                        .background(emp.parsedDutyStatus == .online ? KudosColors.green : KudosColors.slate, in: Circle())
                                        .overlay(Circle().stroke(.white, lineWidth: 2))
                                }
                            }
                        }
                    }

                    ForEach(appState.inquiries.filter { selectedArea == nil || $0.parsedArea == selectedArea }) { inq in
                        Annotation(inq.postcode, coordinate: inq.coordinate) {
                            Button {
                                selectedInquiry = inq
                                selectedEmployee = nil
                            } label: {
                                Image(systemName: "mappin.circle.fill")
                                    .font(.title2)
                                    .foregroundStyle(inq.urgent ? KudosColors.red : KudosColors.blue)
                                    .background(Circle().fill(.white))
                            }
                        }
                    }
                }
                .clipShape(RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: KudosRadius.hero, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                .padding(.horizontal, 14)

                if let emp = selectedEmployee {
                    let loc = appState.locations.first(where: { $0.employeeId == emp.id })
                    let fresh = AllocationMath.isFresh(loc, maxMinutes: appState.settings.locationFreshnessMinutes)
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(emp.fullName).font(.headline)
                            Text("\(emp.parsedArea.displayName) · \(emp.parsedTransmission.displayName)")
                                .font(.caption).foregroundStyle(KudosColors.secondaryText)
                            Text("GPS: \(AllocationMath.relativeTime(loc?.updatedAt))")
                                .font(.kudosMono(11)).foregroundStyle(fresh ? KudosColors.green : KudosColors.amber)
                        }
                        Spacer()
                        DutyStatusBadge(status: emp.parsedDutyStatus, stale: emp.parsedDutyStatus == .online && !fresh)
                    }
                    .padding(16)
                    .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                    .padding(.horizontal, 14)
                } else if let inq = selectedInquiry {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(inq.studentName).font(.headline)
                            Text("\(inq.postcode) · \(inq.address)")
                                .font(.caption).foregroundStyle(KudosColors.secondaryText)
                        }
                        Spacer()
                        Button("Manage") { onOpenInquiry(inq) }
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(KudosColors.yellow)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(KudosColors.black, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                    .padding(16)
                    .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous).stroke(KudosColors.border, lineWidth: 1))
                    .padding(.horizontal, 14)
                }
            }
            .padding(.top, 8)
            .padding(.bottom, 74)
            .background(KudosColors.background.ignoresSafeArea())
            .navigationTitle("Live Map")
        }
    }
}

struct AdminInquiriesView: View {
    @EnvironmentObject private var appState: KudosAppState
    @Binding var selectedFilter: InquiryFilterBucket
    @State private var pendingDelete: Inquiry?
    let onCreateInquiry: () -> Void
    let onOpenInquiry: (Inquiry) -> Void

    private var filtered: [Inquiry] {
        appState.inquiries.filter { selectedFilter.matches($0.parsedStatus) }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 8) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(InquiryFilterBucket.allCases) { bucket in
                            let count = appState.inquiries.filter { bucket.matches($0.parsedStatus) }.count
                            FilterPillChip(title: "\(bucket.rawValue) (\(count))", selected: selectedFilter == bucket) {
                                selectedFilter = bucket
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 4)
                }

                if filtered.isEmpty {
                    KudosEmptyState(
                        systemImage: "tray",
                        title: "No \(selectedFilter.rawValue.lowercased()) inquiries",
                        message: "Create a new student inquiry with UK postcode lookup.",
                        buttonTitle: "New Inquiry",
                        action: onCreateInquiry
                    )
                    Spacer()
                } else {
                    List {
                        ForEach(filtered) { inq in
                            Button {
                                onOpenInquiry(inq)
                            } label: {
                                VStack(alignment: .leading, spacing: 6) {
                                    HStack {
                                        Text(inq.studentName)
                                            .font(.headline)
                                            .foregroundStyle(KudosColors.primaryText)
                                            .lineLimit(1)
                                        Spacer()
                                        InquiryStatusBadge(status: inq.parsedStatus, urgent: inq.urgent)
                                    }
                                    Text("\(inq.postcode) · \(inq.parsedArea.displayName) · \(inq.address)")
                                        .font(.caption)
                                        .foregroundStyle(KudosColors.secondaryText)
                                        .lineLimit(2)
                                    HStack {
                                        Text(inq.assignedEmployeeName.isEmpty ? "Tap to allocate or inspect" : "Assigned: \(inq.assignedEmployeeName)")
                                            .font(.caption.weight(.medium))
                                            .foregroundStyle(inq.assignedEmployeeName.isEmpty ? KudosColors.secondaryText : KudosColors.green)
                                        Spacer()
                                        if inq.distanceKm > 0 {
                                            Text(AllocationMath.formatDistance(inq.distanceKm))
                                                .font(.kudosMono(11))
                                                .foregroundStyle(KudosColors.secondaryText)
                                        }
                                    }
                                }
                                .padding(.vertical, 4)
                            }
                            .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                                Button(role: .destructive) {
                                    pendingDelete = inq
                                } label: {
                                    Label("Delete", systemImage: "trash")
                                }
                            }
                        }
                    }
                    .listStyle(.insetGrouped)
                    .scrollContentBackground(.hidden)
                }
            }
            .background(KudosColors.background.ignoresSafeArea())
            .navigationTitle("Inquiries")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(action: onCreateInquiry) {
                        Image(systemName: "plus.circle.fill")
                    }
                }
            }
            .alert("Delete Inquiry?", isPresented: Binding(
                get: { pendingDelete != nil },
                set: { if !$0 { pendingDelete = nil } }
            )) {
                Button("Cancel", role: .cancel) { pendingDelete = nil }
                Button("Delete", role: .destructive) {
                    if let target = pendingDelete {
                        Task { await appState.deleteInquiry(target) }
                    }
                    pendingDelete = nil
                }
            } message: {
                Text("Permanently remove \(pendingDelete?.studentName ?? "")?")
            }
        }
    }
}

struct AdminTeamView: View {
    @EnvironmentObject private var appState: KudosAppState
    @Binding var selectedFilter: TeamFilter
    @State private var pendingDelete: Employee?
    let onAddEmployee: () -> Void
    let onEditEmployee: (Employee) -> Void

    private var filtered: [Employee] {
        switch selectedFilter {
        case .all: return appState.employees
        case .online: return appState.employees.filter { $0.active && $0.parsedDutyStatus == .online }
        case .offline: return appState.employees.filter { !$0.active || $0.parsedDutyStatus != .online }
        }
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 8) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        FilterPillChip(title: "All (\(appState.employees.count))", selected: selectedFilter == .all) { selectedFilter = .all }
                        FilterPillChip(title: "Online (\(appState.onlineEmployeesCount))", selected: selectedFilter == .online) { selectedFilter = .online }
                        FilterPillChip(title: "Offline (\(appState.offlineEmployeesCount))", selected: selectedFilter == .offline) { selectedFilter = .offline }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 4)
                }

                if filtered.isEmpty {
                    KudosEmptyState(
                        systemImage: "person.3",
                        title: "No \(selectedFilter.rawValue.lowercased()) instructors",
                        message: "Add instructors with their Google email address to activate access.",
                        buttonTitle: "Add Instructor",
                        action: onAddEmployee
                    )
                    Spacer()
                } else {
                    List {
                        ForEach(filtered) { emp in
                            let loc = appState.locations.first(where: { $0.employeeId == emp.id })
                            let fresh = AllocationMath.isFresh(loc, maxMinutes: appState.settings.locationFreshnessMinutes)
                            Button {
                                onEditEmployee(emp)
                            } label: {
                                HStack(spacing: 12) {
                                    ZStack {
                                        Circle()
                                            .fill(KudosColors.black)
                                            .frame(width: 44, height: 44)
                                            .overlay(Circle().stroke(KudosColors.yellow.opacity(0.7), lineWidth: 1.2))
                                        Text(emp.initials)
                                            .font(.subheadline.bold())
                                            .foregroundStyle(KudosColors.yellow)
                                    }
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(emp.fullName)
                                            .font(.headline)
                                            .foregroundStyle(KudosColors.primaryText)
                                            .lineLimit(1)
                                        Text("\(emp.parsedArea.displayName) · \(emp.parsedTransmission.displayName)")
                                            .font(.caption)
                                            .foregroundStyle(KudosColors.secondaryText)
                                        Text("GPS: \(AllocationMath.relativeTime(loc?.updatedAt))")
                                            .font(.kudosMono(10))
                                            .foregroundStyle(fresh ? KudosColors.green : KudosColors.secondaryText)
                                    }
                                    Spacer()
                                    DutyStatusBadge(status: emp.parsedDutyStatus, stale: emp.parsedDutyStatus == .online && !fresh)
                                }
                                .padding(.vertical, 4)
                            }
                            .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                                Button(role: .destructive) {
                                    pendingDelete = emp
                                } label: {
                                    Label("Delete", systemImage: "trash")
                                }
                            }
                        }
                    }
                    .listStyle(.insetGrouped)
                    .scrollContentBackground(.hidden)
                }
            }
            .background(KudosColors.background.ignoresSafeArea())
            .navigationTitle("Team")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(action: onAddEmployee) {
                        Image(systemName: "plus.circle.fill")
                    }
                }
            }
            .alert("Delete Instructor?", isPresented: Binding(
                get: { pendingDelete != nil },
                set: { if !$0 { pendingDelete = nil } }
            )) {
                Button("Cancel", role: .cancel) { pendingDelete = nil }
                Button("Delete", role: .destructive) {
                    if let target = pendingDelete {
                        Task { await appState.deleteEmployee(target) }
                    }
                    pendingDelete = nil
                }
            } message: {
                Text("Permanently remove \(pendingDelete?.fullName ?? "") and their GPS record?")
            }
        }
    }
}

struct AdminRulesView: View {
    @EnvironmentObject private var appState: KudosAppState
    @State private var timeout = 5
    @State private var freshness = 10
    @State private var radiusKm = 35
    @State private var autoReassign = true

    var body: some View {
        NavigationStack {
            Form {
                Section("Allocation Thresholds") {
                    Stepper("Offer timeout: \(timeout) min", value: $timeout, in: 1...60)
                    Stepper("Max GPS age: \(freshness) min", value: $freshness, in: 1...60)
                    Stepper("Max radius: \(radiusKm) km", value: $radiusKm, in: 1...200)
                    Toggle("Automatic reassignment", isOn: $autoReassign)
                    Button {
                        Task {
                            await appState.updateSettings(
                                timeout: timeout,
                                freshness: freshness,
                                autoReassign: autoReassign,
                                radiusKm: Double(radiusKm)
                            )
                        }
                    } label: {
                        Text("Save Leads Settings")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(KudosColors.yellow)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(KudosColors.black, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                    .listRowBackground(Color.clear)
                }

                Section("Live Messaging & Gmail API") {
                    Button {
                        MessagingHelper.openEnableGmailApiConsole()
                    } label: {
                        Label("Enable Gmail API in Google Cloud", systemImage: "envelope.badge.shield.half.filled")
                    }
                    Text("WhatsApp & Email one-tap compose work directly from every inquiry detail screen on iPhone.")
                        .font(.caption)
                        .foregroundStyle(KudosColors.secondaryText)
                }
            }
            .scrollContentBackground(.hidden)
            .background(KudosColors.background.ignoresSafeArea())
            .navigationTitle("Rules")
            .onAppear {
                timeout = appState.settings.offerTimeoutMinutes
                freshness = appState.settings.locationFreshnessMinutes
                radiusKm = Int(appState.settings.maxAllocationRadiusKm)
                autoReassign = appState.settings.autoReassignEnabled
            }
        }
    }
}
