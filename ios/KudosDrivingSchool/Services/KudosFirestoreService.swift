import Foundation
import FirebaseAuth
import FirebaseCore
import FirebaseFirestore
import GoogleSignIn
import UIKit

@MainActor
final class KudosAppState: ObservableObject {
    @Published var session: ResolvedSession?
    @Published var isCheckingAuth: Bool = true
    @Published var authError: String?

    @Published var employees: [Employee] = []
    @Published var locations: [LiveLocation] = []
    @Published var inquiries: [Inquiry] = []
    @Published var history: [AllocationHistory] = []
    @Published var notifications: [DispatchNotification] = []
    @Published var settings: DispatchSettings = DispatchSettings()
    @Published var chatMessages: [ChatMessage] = []

    @Published var activePopup: WindowPopupMessage?
    @Published var bannerMessage: String?
    @Published var isBusy: Bool = false

    private var db: Firestore {
        Firestore.firestore(database: KudosConstants.firestoreDatabaseId)
    }

    private var listeners: [ListenerRegistration] = []

    // Derived KPI counts matching Android 1:1
    var onlineEmployeesCount: Int {
        employees.filter { $0.active && $0.parsedDutyStatus == .online }.count
    }

    var freshOnlineEmployeesCount: Int {
        let locMap = Dictionary(uniqueKeysWithValues: locations.map { ($0.employeeId, $0) })
        return employees.filter { emp in
            emp.active && emp.parsedDutyStatus == .online &&
            AllocationMath.isFresh(locMap[emp.id], maxMinutes: settings.locationFreshnessMinutes)
        }.count
    }

    var offlineEmployeesCount: Int {
        max(0, employees.count - onlineEmployeesCount)
    }

    var pendingInquiriesCount: Int {
        inquiries.filter { InquiryFilterBucket.pending.matches($0.parsedStatus) }.count
    }

    var assignedInquiriesCount: Int {
        inquiries.filter { $0.parsedStatus == .assigned }.count
    }

    var completedInquiriesCount: Int {
        inquiries.filter { $0.parsedStatus == .completed }.count
    }

    var rejectedInquiriesCount: Int {
        inquiries.filter { $0.parsedStatus == .rejected }.count
    }

    var unallocatedInquiriesCount: Int {
        inquiries.filter { $0.parsedStatus == .unallocated }.count
    }

    var unreadNotificationsCount: Int {
        notifications.filter { !$0.read }.count
    }

    func showPopup(title: String, subtitle: String, systemImage: String) {
        activePopup = WindowPopupMessage(title: title, subtitle: subtitle, systemImage: systemImage)
    }

    func restoreExistingSession() async {
        guard let user = Auth.auth().currentUser else {
            isCheckingAuth = false
            return
        }
        await resolveRoleAndAttach(user: user)
        isCheckingAuth = false
    }

    func signInWithGoogle() async {
        authError = nil
        guard let clientID = FirebaseApp.app()?.options.clientID,
              let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
              let rootVC = windowScene.windows.first?.rootViewController else {
            authError = "Missing GoogleService-Info.plist configuration. Add it in Xcode first."
            return
        }

        do {
            GIDSignIn.sharedInstance.configuration = GIDConfiguration(clientID: clientID)
            let result = try await GIDSignIn.sharedInstance.signIn(withPresenting: rootVC)
            guard let idToken = result.user.idToken?.tokenString else {
                authError = "No Google ID token returned."
                return
            }
            let credential = GoogleAuthProvider.credential(
                withIDToken: idToken,
                accessToken: result.user.accessToken.tokenString
            )
            let authResult = try await Auth.auth().signIn(with: credential)
            await resolveRoleAndAttach(user: authResult.user)
        } catch {
            authError = error.localizedDescription
        }
    }

    func signOut() {
        detachListeners()
        try? Auth.auth().signOut()
        GIDSignIn.sharedInstance.signOut()
        session = nil
        employees = []
        locations = []
        inquiries = []
        history = []
        notifications = []
        chatMessages = []
    }

    func resolveRoleAndAttach(user: User) async {
        detachListeners()
        let email = user.email?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? ""
        let displayName = user.displayName ?? email.components(separatedBy: "@").first ?? "User"
        let isBootstrappedAdmin = user.isEmailVerified && email == KudosConstants.bootstrappedAdminEmail

        var isAdmin = isBootstrappedAdmin
        if !isAdmin {
            let adminDoc = try? await db.collection("admins").document(user.uid).getDocument()
            isAdmin = adminDoc?.exists ?? false
        }

        if isAdmin {
            let resolved = ResolvedSession(uid: user.uid, email: email, displayName: displayName, role: .admin, employeeId: nil)
            self.session = resolved
            attachAdminListeners(uid: user.uid)
            showPopup(title: "Welcome back, \(displayName)", subtitle: "Kudos Leads Centre ready", systemImage: "square.grid.2x2.fill")
        } else {
            // Find matching instructor profile by userId or verified email
            var empDoc = try? await db.collection("employees")
                .whereField("userId", isEqualTo: user.uid)
                .getDocuments().documents.first

            if empDoc == nil && user.isEmailVerified && !email.isEmpty {
                empDoc = try? await db.collection("employees")
                    .whereField("email", isEqualTo: email)
                    .getDocuments().documents.first
                if let match = empDoc, (match.data()["userId"] as? String ?? "").isEmpty {
                    try? await db.collection("employees").document(match.documentID).updateData([
                        "userId": user.uid,
                        "updatedAt": FieldValue.serverTimestamp()
                    ])
                }
            }

            let resolvedName = (empDoc?.data()["fullName"] as? String) ?? displayName
            let resolved = ResolvedSession(
                uid: user.uid,
                email: email,
                displayName: resolvedName,
                role: .employee,
                employeeId: empDoc?.documentID
            )
            self.session = resolved
            attachEmployeeListeners(uid: user.uid)
            showPopup(title: "Welcome, \(resolvedName)", subtitle: "Instructor workspace ready", systemImage: "location.fill")
        }
    }

    private func detachListeners() {
        listeners.forEach { $0.remove() }
        listeners.removeAll()
    }

    private func attachAdminListeners(uid: String) {
        listeners.append(
            db.collection("employees").addSnapshotListener { [weak self] snap, _ in
                Task { @MainActor in
                    self?.employees = (snap?.documents ?? [])
                        .map { Employee(id: $0.documentID, data: $0.data()) }
                        .sorted { $0.fullName < $1.fullName }
                }
            }
        )
        listeners.append(
            db.collection("liveLocations").addSnapshotListener { [weak self] snap, _ in
                Task { @MainActor in
                    self?.locations = (snap?.documents ?? []).map { LiveLocation(id: $0.documentID, data: $0.data()) }
                }
            }
        )
        listeners.append(
            db.collection("inquiries").addSnapshotListener { [weak self] snap, _ in
                Task { @MainActor in
                    self?.inquiries = (snap?.documents ?? [])
                        .map { Inquiry(id: $0.documentID, data: $0.data()) }
                        .sorted { ($0.createdAt ?? .distantPast) > ($1.createdAt ?? .distantPast) }
                }
            }
        )
        listeners.append(
            db.collection("allocationHistory").addSnapshotListener { [weak self] snap, _ in
                Task { @MainActor in
                    self?.history = (snap?.documents ?? [])
                        .map { AllocationHistory(id: $0.documentID, data: $0.data()) }
                        .sorted { ($0.createdAt ?? .distantPast) > ($1.createdAt ?? .distantPast) }
                }
            }
        )
        attachSharedListeners(uid: uid)
    }

    private func attachEmployeeListeners(uid: String) {
        listeners.append(
            db.collection("employees").whereField("userId", isEqualTo: uid).addSnapshotListener { [weak self] snap, _ in
                Task { @MainActor in
                    self?.employees = (snap?.documents ?? []).map { Employee(id: $0.documentID, data: $0.data()) }
                }
            }
        )
        listeners.append(
            db.collection("liveLocations").whereField("ownerUid", isEqualTo: uid).addSnapshotListener { [weak self] snap, _ in
                Task { @MainActor in
                    self?.locations = (snap?.documents ?? []).map { LiveLocation(id: $0.documentID, data: $0.data()) }
                }
            }
        )
        // Observe both offered and assigned inquiries separately to align with firestore.rules
        var offered: [Inquiry] = []
        var assigned: [Inquiry] = []
        let merge: () -> Void = { [weak self] in
            var map: [String: Inquiry] = [:]
            (offered + assigned).forEach { map[$0.id] = $0 }
            self?.inquiries = map.values.sorted { ($0.createdAt ?? .distantPast) > ($1.createdAt ?? .distantPast) }
        }
        listeners.append(
            db.collection("inquiries").whereField("offeredEmployeeUid", isEqualTo: uid).addSnapshotListener { snap, _ in
                Task { @MainActor in
                    offered = (snap?.documents ?? []).map { Inquiry(id: $0.documentID, data: $0.data()) }
                    merge()
                }
            }
        )
        listeners.append(
            db.collection("inquiries").whereField("assignedEmployeeUid", isEqualTo: uid).addSnapshotListener { snap, _ in
                Task { @MainActor in
                    assigned = (snap?.documents ?? []).map { Inquiry(id: $0.documentID, data: $0.data()) }
                    merge()
                }
            }
        )
        attachSharedListeners(uid: uid)
    }

    private func attachSharedListeners(uid: String) {
        listeners.append(
            db.collection("notifications").whereField("recipientUid", isEqualTo: uid).addSnapshotListener { [weak self] snap, _ in
                Task { @MainActor in
                    self?.notifications = (snap?.documents ?? [])
                        .map { DispatchNotification(id: $0.documentID, data: $0.data()) }
                        .sorted { ($0.createdAt ?? .distantPast) > ($1.createdAt ?? .distantPast) }
                }
            }
        )
        listeners.append(
            db.collection("settings").document("dispatch").addSnapshotListener { [weak self] snap, _ in
                Task { @MainActor in
                    if let data = snap?.data() {
                        self?.settings = DispatchSettings(data: data)
                    }
                }
            }
        )
        listeners.append(
            db.collection("chatMessages").whereField("roomId", isEqualTo: "team").addSnapshotListener { [weak self] snap, _ in
                Task { @MainActor in
                    self?.chatMessages = (snap?.documents ?? [])
                        .map { ChatMessage(id: $0.documentID, data: $0.data()) }
                        .sorted { ($0.createdAt ?? .distantFuture) < ($1.createdAt ?? .distantFuture) }
                }
            }
        )
    }

    // MARK: - Admin CRUD & Allocation

    func saveEmployee(existingId: String?, fullName: String, email: String, phone: String, area: ServiceArea, transmission: TransmissionType, vehicleReg: String, active: Bool, shiftStart: Int, shiftEnd: Int) async {
        isBusy = true
        defer { isBusy = false }
        var payload: [String: Any] = [
            "userId": "",
            "fullName": fullName.trimmingCharacters(in: .whitespaces),
            "email": email.trimmingCharacters(in: .whitespaces).lowercased(),
            "phone": phone.trimmingCharacters(in: .whitespaces),
            "area": area.rawValue,
            "transmissionType": transmission.rawValue,
            "active": active,
            "dutyStatus": DutyStatus.offline.rawValue,
            "acceptingInquiries": true,
            "consentGranted": false,
            "shiftStartHour": shiftStart,
            "shiftEndHour": shiftEnd,
            "updatedAt": FieldValue.serverTimestamp()
        ]
        if !vehicleReg.trimmingCharacters(in: .whitespaces).isEmpty {
            payload["vehicleReg"] = vehicleReg.trimmingCharacters(in: .whitespaces).uppercased()
        }
        do {
            if let existingId {
                try await db.collection("employees").document(existingId).updateData(payload)
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                try await db.collection("employees").document().setData(payload)
            }
            showPopup(title: "Instructor Saved", subtitle: fullName, systemImage: "person.badge.plus")
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    func deleteEmployee(_ employee: Employee) async {
        do {
            try await db.collection("employees").document(employee.id).delete()
            try? await db.collection("liveLocations").document(employee.id).delete()
            showPopup(title: "Instructor Removed", subtitle: "Deleted \(employee.fullName)", systemImage: "trash.fill")
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    func deleteInquiry(_ inquiry: Inquiry) async {
        do {
            try await db.collection("inquiries").document(inquiry.id).delete()
            showPopup(title: "Entry Removed", subtitle: "Deleted \(inquiry.studentName)", systemImage: "trash.fill")
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    func createInquiry(studentName: String, phone: String, address: String, validated: ValidatedPostcode, area: ServiceArea, notes: String, urgent: Bool) async {
        guard let uid = session?.uid else { return }
        isBusy = true
        defer { isBusy = false }

        // Find nearest eligible fresh online instructor in same area
        let locMap = Dictionary(uniqueKeysWithValues: locations.map { ($0.employeeId, $0) })
        let nearest = employees.compactMap { emp -> (Employee, Double)? in
            guard emp.active, emp.parsedDutyStatus == .online, emp.parsedArea == area,
                  let loc = locMap[emp.id], AllocationMath.isFresh(loc, maxMinutes: settings.locationFreshnessMinutes) else {
                return nil
            }
            let km = AllocationMath.haversineKm(lat1: validated.latitude, lon1: validated.longitude, lat2: loc.latitude, lon2: loc.longitude)
            return km <= settings.maxAllocationRadiusKm ? (emp, km) : nil
        }.min(by: { $0.1 < $1.1 })

        let expires = Int64(Date().timeIntervalSince1970 * 1000) + Int64(settings.offerTimeoutMinutes * 60_000)
        var payload: [String: Any] = [
            "studentName": studentName.trimmingCharacters(in: .whitespaces),
            "phone": phone.trimmingCharacters(in: .whitespaces),
            "address": address.trimmingCharacters(in: .whitespaces),
            "postcode": validated.formattedPostcode,
            "area": area.rawValue,
            "adminDistrict": validated.adminDistrict,
            "latitude": validated.latitude,
            "longitude": validated.longitude,
            "status": nearest != nil ? InquiryStatus.pendingAcceptance.rawValue : InquiryStatus.unallocated.rawValue,
            "urgent": urgent,
            "offeredEmployeeId": nearest?.0.id ?? "",
            "offeredEmployeeUid": nearest?.0.userId ?? "",
            "assignedEmployeeId": "",
            "assignedEmployeeUid": "",
            "assignedEmployeeName": "",
            "distanceKm": nearest?.1 ?? 0.0,
            "rejectedEmployeeIds": [],
            "offerExpiresAtMillis": nearest != nil ? expires : 0,
            "allocationTimeoutMinutes": settings.offerTimeoutMinutes,
            "createdByUid": uid,
            "createdAt": FieldValue.serverTimestamp(),
            "updatedAt": FieldValue.serverTimestamp()
        ]
        if !notes.trimmingCharacters(in: .whitespaces).isEmpty {
            payload["notes"] = notes.trimmingCharacters(in: .whitespaces)
        }

        do {
            try await db.collection("inquiries").document().setData(payload)
            let subtitle = nearest != nil ? "Offered to \(nearest!.0.fullName)" : "No live GPS instructor available"
            showPopup(title: "Inquiry Created", subtitle: subtitle, systemImage: "paperplane.fill")
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    func updateSettings(timeout: Int, freshness: Int, autoReassign: Bool, radiusKm: Double) async {
        do {
            try await db.collection("settings").document("dispatch").setData([
                "offerTimeoutMinutes": max(1, min(60, timeout)),
                "locationFreshnessMinutes": max(1, min(60, freshness)),
                "autoReassignEnabled": autoReassign,
                "maxAllocationRadiusKm": max(1.0, min(200.0, radiusKm)),
                "updatedAt": FieldValue.serverTimestamp()
            ])
            showPopup(title: "Settings Saved", subtitle: "Updated live allocation rules", systemImage: "checkmark.circle.fill")
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    // MARK: - Instructor Actions

    func updateDutyStatus(employee: Employee, goOnline: Bool) async {
        do {
            try await db.collection("employees").document(employee.id).updateData([
                "dutyStatus": goOnline ? DutyStatus.online.rawValue : DutyStatus.offline.rawValue,
                "consentGranted": true,
                "updatedAt": FieldValue.serverTimestamp()
            ])
            showPopup(
                title: goOnline ? "You're Online" : "You're Offline",
                subtitle: goOnline ? "Live GPS sharing active" : "Location tracking stopped",
                systemImage: goOnline ? "location.fill" : "location.slash.fill"
            )
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    func uploadLiveLocation(employee: Employee, lat: Double, lng: Double, accuracy: Double) async {
        guard let uid = session?.uid else { return }
        try? await db.collection("liveLocations").document(employee.id).setData([
            "employeeId": employee.id,
            "ownerUid": uid,
            "fullName": employee.fullName,
            "area": employee.area,
            "dutyStatus": employee.dutyStatus,
            "latitude": lat,
            "longitude": lng,
            "accuracyMeters": accuracy,
            "source": "GPS",
            "updatedAt": FieldValue.serverTimestamp()
        ])
    }

    func acceptInquiry(_ inquiry: Inquiry, employee: Employee) async {
        guard let uid = session?.uid else { return }
        do {
            try await db.collection("inquiries").document(inquiry.id).updateData([
                "status": InquiryStatus.assigned.rawValue,
                "assignedEmployeeId": employee.id,
                "assignedEmployeeUid": uid,
                "assignedEmployeeName": employee.fullName,
                "offeredEmployeeId": "",
                "offeredEmployeeUid": "",
                "offerExpiresAtMillis": 0,
                "updatedAt": FieldValue.serverTimestamp()
            ])
            showPopup(title: "Lead Accepted", subtitle: inquiry.studentName, systemImage: "checkmark.seal.fill")
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    func rejectInquiry(_ inquiry: Inquiry, employee: Employee) async {
        var rejected = inquiry.rejectedEmployeeIds
        if !rejected.contains(employee.id) { rejected.append(employee.id) }
        do {
            try await db.collection("inquiries").document(inquiry.id).updateData([
                "status": InquiryStatus.rejected.rawValue,
                "offeredEmployeeId": "",
                "offeredEmployeeUid": "",
                "offerExpiresAtMillis": 0,
                "rejectedEmployeeIds": rejected,
                "updatedAt": FieldValue.serverTimestamp()
            ])
            showPopup(title: "Lead Rejected", subtitle: inquiry.postcode, systemImage: "xmark.circle.fill")
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    func completeInquiry(_ inquiry: Inquiry) async {
        do {
            try await db.collection("inquiries").document(inquiry.id).updateData([
                "status": InquiryStatus.completed.rawValue,
                "updatedAt": FieldValue.serverTimestamp()
            ])
            showPopup(title: "Completed!", subtitle: inquiry.studentName, systemImage: "checkmark.circle.fill")
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    func markNotificationRead(_ id: String) async {
        try? await db.collection("notifications").document(id).updateData(["read": true])
    }

    // MARK: - Real-time Live Team Chat

    func sendChatMessage(_ text: String) async {
        guard let session else { return }
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        do {
            try await db.collection("chatMessages").document().setData([
                "roomId": "team",
                "senderUid": session.uid,
                "senderName": session.displayName,
                "senderRole": session.role.rawValue,
                "text": String(trimmed.prefix(600)),
                "createdAt": FieldValue.serverTimestamp()
            ])
        } catch {
            bannerMessage = error.localizedDescription
        }
    }

    func deleteChatMessage(_ message: ChatMessage) async {
        try? await db.collection("chatMessages").document(message.id).delete()
    }
}
