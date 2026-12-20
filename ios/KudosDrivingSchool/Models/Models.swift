import Foundation
import CoreLocation
import FirebaseFirestore

enum KudosConstants {
    static let firebaseProjectId = "gen-lang-client-0406465937"
    static let firestoreDatabaseId = "ai-studio-android-drivedis-a66b002c-a601-4bf7-819f-a77654267fe0"
    static let bootstrappedAdminEmail = "iamadeel707@gmail.com"
    static let enableGmailApiURL = URL(string: "https://console.cloud.google.com/apis/library/gmail.googleapis.com?project=gen-lang-client-0406465937")!
}

enum UserRole: String, Codable, CaseIterable {
    case admin = "ADMIN"
    case employee = "EMPLOYEE"
}

enum ServiceArea: String, Codable, CaseIterable, Identifiable {
    case birmingham = "BIRMINGHAM"
    case southWestLondon = "SOUTH_WEST_LONDON"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .birmingham: return "Birmingham"
        case .southWestLondon: return "South West London"
        }
    }

    var shortName: String {
        switch self {
        case .birmingham: return "Birmingham"
        case .southWestLondon: return "SW London"
        }
    }

    var centerCoordinate: CLLocationCoordinate2D {
        switch self {
        case .birmingham: return CLLocationCoordinate2D(latitude: 52.4862, longitude: -1.8904)
        case .southWestLondon: return CLLocationCoordinate2D(latitude: 51.4545, longitude: -0.1947)
        }
    }
}

enum DutyStatus: String, Codable, CaseIterable {
    case online = "ONLINE"
    case offline = "OFFLINE"

    var displayName: String {
        self == .online ? "Online" : "Offline"
    }
}

enum TransmissionType: String, Codable, CaseIterable, Identifiable {
    case manual = "MANUAL"
    case automatic = "AUTOMATIC"
    case both = "BOTH"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .manual: return "Manual"
        case .automatic: return "Automatic"
        case .both: return "Manual & Auto"
        }
    }
}

enum InquiryStatus: String, Codable, CaseIterable {
    case available = "AVAILABLE"
    case pendingAcceptance = "PENDING_ACCEPTANCE"
    case assigned = "ASSIGNED"
    case rejected = "REJECTED"
    case completed = "COMPLETED"
    case unallocated = "UNALLOCATED"

    var displayName: String {
        switch self {
        case .available: return "Available"
        case .pendingAcceptance: return "Pending"
        case .assigned: return "Assigned"
        case .rejected: return "Rejected"
        case .completed: return "Completed"
        case .unallocated: return "Unallocated"
        }
    }
}

enum TeamFilter: String, CaseIterable, Identifiable {
    case all = "All"
    case online = "Online"
    case offline = "Offline"
    var id: String { rawValue }
}

enum InquiryFilterBucket: String, CaseIterable, Identifiable {
    case all = "All"
    case pending = "Pending"
    case assigned = "Assigned"
    case completed = "Completed"
    case rejected = "Rejected"
    case unallocated = "Unallocated"

    var id: String { rawValue }

    func matches(_ status: InquiryStatus) -> Bool {
        switch self {
        case .all: return true
        case .pending: return status == .available || status == .pendingAcceptance
        case .assigned: return status == .assigned
        case .completed: return status == .completed
        case .rejected: return status == .rejected
        case .unallocated: return status == .unallocated
        }
    }
}

struct Employee: Identifiable, Hashable {
    var id: String
    var userId: String = ""
    var fullName: String = ""
    var email: String = ""
    var phone: String = ""
    var area: String = ServiceArea.birmingham.rawValue
    var transmissionType: String = TransmissionType.both.rawValue
    var vehicleReg: String = ""
    var active: Bool = true
    var dutyStatus: String = DutyStatus.offline.rawValue
    var acceptingInquiries: Bool = true
    var consentGranted: Bool = false
    var shiftStartHour: Int = 8
    var shiftEndHour: Int = 20
    var createdAt: Date?
    var updatedAt: Date?

    var parsedArea: ServiceArea { ServiceArea(rawValue: area) ?? .birmingham }
    var parsedDutyStatus: DutyStatus { DutyStatus(rawValue: dutyStatus) ?? .offline }
    var parsedTransmission: TransmissionType { TransmissionType(rawValue: transmissionType) ?? .both }

    var initials: String {
        fullName.split(separator: " ").prefix(2).compactMap { $0.first.map(String.init) }.joined().uppercased()
    }

    init(id: String, data: [String: Any]) {
        self.id = id
        self.userId = data["userId"] as? String ?? ""
        self.fullName = data["fullName"] as? String ?? ""
        self.email = data["email"] as? String ?? ""
        self.phone = data["phone"] as? String ?? ""
        self.area = data["area"] as? String ?? ServiceArea.birmingham.rawValue
        self.transmissionType = data["transmissionType"] as? String ?? TransmissionType.both.rawValue
        self.vehicleReg = data["vehicleReg"] as? String ?? ""
        self.active = data["active"] as? Bool ?? true
        self.dutyStatus = data["dutyStatus"] as? String ?? DutyStatus.offline.rawValue
        self.acceptingInquiries = data["acceptingInquiries"] as? Bool ?? true
        self.consentGranted = data["consentGranted"] as? Bool ?? false
        self.shiftStartHour = (data["shiftStartHour"] as? NSNumber)?.intValue ?? 8
        self.shiftEndHour = (data["shiftEndHour"] as? NSNumber)?.intValue ?? 20
        self.createdAt = (data["createdAt"] as? Timestamp)?.dateValue()
        self.updatedAt = (data["updatedAt"] as? Timestamp)?.dateValue()
    }

    init(
        id: String = UUID().uuidString,
        userId: String = "",
        fullName: String,
        email: String,
        phone: String,
        area: ServiceArea,
        transmissionType: TransmissionType,
        vehicleReg: String = "",
        active: Bool = true,
        dutyStatus: DutyStatus = .offline,
        shiftStartHour: Int = 8,
        shiftEndHour: Int = 20
    ) {
        self.id = id
        self.userId = userId
        self.fullName = fullName
        self.email = email
        self.phone = phone
        self.area = area.rawValue
        self.transmissionType = transmissionType.rawValue
        self.vehicleReg = vehicleReg
        self.active = active
        self.dutyStatus = dutyStatus.rawValue
        self.shiftStartHour = shiftStartHour
        self.shiftEndHour = shiftEndHour
    }
}

struct LiveLocation: Identifiable, Hashable {
    var id: String { employeeId }
    var employeeId: String
    var ownerUid: String
    var fullName: String
    var area: String
    var dutyStatus: String
    var latitude: Double
    var longitude: Double
    var accuracyMeters: Double
    var source: String
    var updatedAt: Date?

    var coordinate: CLLocationCoordinate2D {
        CLLocationCoordinate2D(latitude: latitude, longitude: longitude)
    }

    var parsedArea: ServiceArea { ServiceArea(rawValue: area) ?? .birmingham }
    var parsedDutyStatus: DutyStatus { DutyStatus(rawValue: dutyStatus) ?? .offline }

    init(id: String, data: [String: Any]) {
        self.employeeId = data["employeeId"] as? String ?? id
        self.ownerUid = data["ownerUid"] as? String ?? ""
        self.fullName = data["fullName"] as? String ?? ""
        self.area = data["area"] as? String ?? ServiceArea.birmingham.rawValue
        self.dutyStatus = data["dutyStatus"] as? String ?? DutyStatus.offline.rawValue
        self.latitude = (data["latitude"] as? NSNumber)?.doubleValue ?? 0
        self.longitude = (data["longitude"] as? NSNumber)?.doubleValue ?? 0
        self.accuracyMeters = (data["accuracyMeters"] as? NSNumber)?.doubleValue ?? 0
        self.source = data["source"] as? String ?? "GPS"
        self.updatedAt = (data["updatedAt"] as? Timestamp)?.dateValue()
    }
}

struct Inquiry: Identifiable, Hashable {
    var id: String
    var studentName: String
    var phone: String
    var address: String
    var postcode: String
    var area: String
    var adminDistrict: String
    var notes: String
    var latitude: Double
    var longitude: Double
    var status: String
    var urgent: Bool
    var offeredEmployeeId: String
    var offeredEmployeeUid: String
    var assignedEmployeeId: String
    var assignedEmployeeUid: String
    var assignedEmployeeName: String
    var distanceKm: Double
    var rejectedEmployeeIds: [String]
    var offerExpiresAtMillis: Int64
    var allocationTimeoutMinutes: Int
    var createdByUid: String
    var createdAt: Date?
    var updatedAt: Date?

    var parsedArea: ServiceArea { ServiceArea(rawValue: area) ?? .birmingham }
    var parsedStatus: InquiryStatus { InquiryStatus(rawValue: status) ?? .available }
    var coordinate: CLLocationCoordinate2D {
        CLLocationCoordinate2D(latitude: latitude, longitude: longitude)
    }

    init(id: String, data: [String: Any]) {
        self.id = id
        self.studentName = data["studentName"] as? String ?? ""
        self.phone = data["phone"] as? String ?? ""
        self.address = data["address"] as? String ?? ""
        self.postcode = data["postcode"] as? String ?? ""
        self.area = data["area"] as? String ?? ServiceArea.birmingham.rawValue
        self.adminDistrict = data["adminDistrict"] as? String ?? ""
        self.notes = data["notes"] as? String ?? ""
        self.latitude = (data["latitude"] as? NSNumber)?.doubleValue ?? 0
        self.longitude = (data["longitude"] as? NSNumber)?.doubleValue ?? 0
        self.status = data["status"] as? String ?? InquiryStatus.available.rawValue
        self.urgent = data["urgent"] as? Bool ?? false
        self.offeredEmployeeId = data["offeredEmployeeId"] as? String ?? ""
        self.offeredEmployeeUid = data["offeredEmployeeUid"] as? String ?? ""
        self.assignedEmployeeId = data["assignedEmployeeId"] as? String ?? ""
        self.assignedEmployeeUid = data["assignedEmployeeUid"] as? String ?? ""
        self.assignedEmployeeName = data["assignedEmployeeName"] as? String ?? ""
        self.distanceKm = (data["distanceKm"] as? NSNumber)?.doubleValue ?? 0
        self.rejectedEmployeeIds = data["rejectedEmployeeIds"] as? [String] ?? []
        self.offerExpiresAtMillis = (data["offerExpiresAtMillis"] as? NSNumber)?.int64Value ?? 0
        self.allocationTimeoutMinutes = (data["allocationTimeoutMinutes"] as? NSNumber)?.intValue ?? 5
        self.createdByUid = data["createdByUid"] as? String ?? ""
        self.createdAt = (data["createdAt"] as? Timestamp)?.dateValue()
        self.updatedAt = (data["updatedAt"] as? Timestamp)?.dateValue()
    }
}

struct AllocationHistory: Identifiable, Hashable {
    var id: String
    var inquiryId: String
    var studentName: String
    var postcode: String
    var employeeName: String
    var action: String
    var distanceKm: Double
    var details: String
    var createdAt: Date?

    init(id: String, data: [String: Any]) {
        self.id = id
        self.inquiryId = data["inquiryId"] as? String ?? ""
        self.studentName = data["studentName"] as? String ?? ""
        self.postcode = data["postcode"] as? String ?? ""
        self.employeeName = data["employeeName"] as? String ?? ""
        self.action = data["action"] as? String ?? "CREATED"
        self.distanceKm = (data["distanceKm"] as? NSNumber)?.doubleValue ?? 0
        self.details = data["details"] as? String ?? ""
        self.createdAt = (data["createdAt"] as? Timestamp)?.dateValue()
    }
}

struct DispatchNotification: Identifiable, Hashable {
    var id: String
    var title: String
    var body: String
    var read: Bool
    var createdAt: Date?

    init(id: String, data: [String: Any]) {
        self.id = id
        self.title = data["title"] as? String ?? ""
        self.body = data["body"] as? String ?? ""
        self.read = data["read"] as? Bool ?? false
        self.createdAt = (data["createdAt"] as? Timestamp)?.dateValue()
    }
}

struct DispatchSettings: Hashable {
    var offerTimeoutMinutes: Int = 5
    var locationFreshnessMinutes: Int = 10
    var autoReassignEnabled: Bool = true
    var maxAllocationRadiusKm: Double = 35.0

    init() {}

    init(data: [String: Any]) {
        self.offerTimeoutMinutes = (data["offerTimeoutMinutes"] as? NSNumber)?.intValue ?? 5
        self.locationFreshnessMinutes = (data["locationFreshnessMinutes"] as? NSNumber)?.intValue ?? 10
        self.autoReassignEnabled = data["autoReassignEnabled"] as? Bool ?? true
        self.maxAllocationRadiusKm = (data["maxAllocationRadiusKm"] as? NSNumber)?.doubleValue ?? 35.0
    }
}

struct ChatMessage: Identifiable, Hashable {
    var id: String
    var roomId: String
    var senderUid: String
    var senderName: String
    var senderRole: String
    var text: String
    var createdAt: Date?

    var parsedRole: UserRole { UserRole(rawValue: senderRole) ?? .employee }

    init(id: String, data: [String: Any]) {
        self.id = id
        self.roomId = data["roomId"] as? String ?? "team"
        self.senderUid = data["senderUid"] as? String ?? ""
        self.senderName = data["senderName"] as? String ?? ""
        self.senderRole = data["senderRole"] as? String ?? UserRole.employee.rawValue
        self.text = data["text"] as? String ?? ""
        self.createdAt = (data["createdAt"] as? Timestamp)?.dateValue()
    }
}

struct ResolvedSession: Equatable {
    var uid: String
    var email: String
    var displayName: String
    var role: UserRole
    var employeeId: String?
}

struct ValidatedPostcode: Equatable {
    let formattedPostcode: String
    let adminDistrict: String
    let latitude: Double
    let longitude: Double
    let suggestedArea: ServiceArea
}

enum AllocationMath {
    static func haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double) -> Double {
        let r = 6371.0
        let dLat = (lat2 - lat1) * .pi / 180.0
        let dLon = (lon2 - lon1) * .pi / 180.0
        let a = sin(dLat / 2) * sin(dLat / 2)
            + cos(lat1 * .pi / 180.0) * cos(lat2 * .pi / 180.0)
            * sin(dLon / 2) * sin(dLon / 2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    static func formatDistance(_ km: Double) -> String {
        if km < 1.0 {
            return String(format: "%.0f m", km * 1000)
        }
        return String(format: "%.1f km", km)
    }

    static func isFresh(_ location: LiveLocation?, maxMinutes: Int) -> Bool {
        guard let ts = location?.updatedAt else { return false }
        return Date().timeIntervalSince(ts) <= Double(maxMinutes * 60)
    }

    static func relativeTime(_ date: Date?) -> String {
        guard let date else { return "No GPS yet" }
        let sec = max(0, Int(Date().timeIntervalSince(date)))
        if sec < 60 { return "Just now" }
        if sec < 3600 { return "\(sec / 60)m ago" }
        if sec < 86_400 { return "\(sec / 3600)h ago" }
        let fmt = DateFormatter()
        fmt.dateFormat = "dd MMM HH:mm"
        return fmt.string(from: date)
    }

    static func shortTime(_ date: Date?) -> String {
        guard let date else { return "—" }
        let fmt = DateFormatter()
        fmt.dateFormat = "HH:mm · dd MMM"
        return fmt.string(from: date)
    }
}
