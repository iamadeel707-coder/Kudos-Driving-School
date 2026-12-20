import UIKit

enum MessagingHelper {
    static func formatWhatsAppMessage(employeeName: String, inquiry: Inquiry, timeoutMinutes: Int) -> String {
        """
        Hi \(employeeName),

        New Kudos Driving School student lead:
        Student: \(inquiry.studentName)
        Phone: \(inquiry.phone)
        Address: \(inquiry.address), \(inquiry.postcode)
        Area: \(inquiry.parsedArea.displayName)
        Distance: \(AllocationMath.formatDistance(inquiry.distanceKm))
        \(inquiry.notes.isEmpty ? "" : "Notes: \(inquiry.notes)\n")Please respond in the app within \(timeoutMinutes) minutes.
        """
    }

    static func openWhatsApp(phone: String, message: String) {
        let digits = phone.filter(\.isNumber)
        let normalized = digits.hasPrefix("0") ? "44" + digits.dropFirst() : digits
        let encoded = message.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        if let url = URL(string: "https://wa.me/\(normalized)?text=\(encoded)") {
            UIApplication.shared.open(url)
        }
    }

    static func openEmail(to email: String, subject: String, body: String) {
        let encSub = subject.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        let encBody = body.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? ""
        if let url = URL(string: "mailto:\(email)?subject=\(encSub)&body=\(encBody)") {
            UIApplication.shared.open(url)
        }
    }

    static func call(phone: String) {
        let clean = phone.filter { $0.isNumber || $0 == "+" }
        if let url = URL(string: "tel://\(clean)") {
            UIApplication.shared.open(url)
        }
    }

    static func openEnableGmailApiConsole() {
        UIApplication.shared.open(KudosConstants.enableGmailApiURL)
    }
}
