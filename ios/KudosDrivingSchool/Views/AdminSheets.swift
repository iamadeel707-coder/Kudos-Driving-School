import SwiftUI

struct CreateInquirySheet: View {
    @EnvironmentObject private var appState: KudosAppState
    @Environment(\.dismiss) private var dismiss

    @State private var studentName = ""
    @State private var phone = ""
    @State private var address = ""
    @State private var postcode = ""
    @State private var notes = ""
    @State private var area: ServiceArea = .birmingham
    @State private var urgent = false
    @State private var validated: ValidatedPostcode?
    @State private var postcodeError: String?
    @State private var isValidating = false

    var body: some View {
        NavigationStack {
            Form {
                Section("Student Details") {
                    TextField("Student full name", text: $studentName)
                    TextField("Phone number", text: $phone).keyboardType(.phonePad)
                    TextField("Full address", text: $address)
                }

                Section("UK Postcode Lookup") {
                    HStack {
                        TextField("e.g. B15 2TT", text: $postcode)
                            .textInputAutocapitalization(.characters)
                        Button("Validate") {
                            Task { await lookupPostcode() }
                        }
                        .disabled(postcode.count < 5 || isValidating)
                    }
                    if let validated {
                        Label("\(validated.formattedPostcode) · \(validated.adminDistrict)", systemImage: "checkmark.circle.fill")
                            .font(.caption)
                            .foregroundStyle(KudosColors.green)
                    } else if let postcodeError {
                        Text(postcodeError)
                            .font(.caption)
                            .foregroundStyle(KudosColors.red)
                    }
                }

                Section("Preferences") {
                    Picker("Area", selection: $area) {
                        ForEach(ServiceArea.allCases) { Text($0.displayName).tag($0) }
                    }
                    Toggle("Mark as Urgent", isOn: $urgent)
                    TextField("Notes (optional)", text: $notes, axis: .vertical)
                }

                Section {
                    Button {
                        guard let validated else { return }
                        Task {
                            await appState.createInquiry(
                                studentName: studentName,
                                phone: phone,
                                address: address,
                                validated: validated,
                                area: area,
                                notes: notes,
                                urgent: urgent
                            )
                            dismiss()
                        }
                    } label: {
                        Text("Create & Auto-Assign")
                            .font(.headline)
                            .foregroundStyle(KudosColors.black)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(KudosColors.yellow, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                    .disabled(studentName.isEmpty || phone.isEmpty || address.isEmpty || validated == nil || appState.isBusy)
                    .listRowBackground(Color.clear)
                }
            }
            .navigationTitle("New Inquiry")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
    }

    private func lookupPostcode() async {
        isValidating = true
        postcodeError = nil
        do {
            let res = try await PostcodeService.lookup(postcode)
            validated = res
            postcode = res.formattedPostcode
            area = res.suggestedArea
        } catch {
            validated = nil
            postcodeError = error.localizedDescription
        }
        isValidating = false
    }
}

struct AddEditEmployeeSheet: View {
    @EnvironmentObject private var appState: KudosAppState
    @Environment(\.dismiss) private var dismiss
    let existing: Employee?

    @State private var fullName = ""
    @State private var email = ""
    @State private var phone = ""
    @State private var vehicleReg = ""
    @State private var area: ServiceArea = .birmingham
    @State private var transmission: TransmissionType = .both
    @State private var active = true
    @State private var shiftStart = 8
    @State private var shiftEnd = 20

    var body: some View {
        NavigationStack {
            Form {
                Section("Instructor Info") {
                    TextField("Full name", text: $fullName)
                    TextField("Google email", text: $email)
                        .keyboardType(.emailAddress)
                        .textInputAutocapitalization(.never)
                    TextField("Phone number", text: $phone).keyboardType(.phonePad)
                    TextField("Car registration (optional)", text: $vehicleReg)
                        .textInputAutocapitalization(.characters)
                }
                Section("Fleet & Shift") {
                    Picker("Area", selection: $area) {
                        ForEach(ServiceArea.allCases) { Text($0.displayName).tag($0) }
                    }
                    Picker("Transmission", selection: $transmission) {
                        ForEach(TransmissionType.allCases) { Text($0.displayName).tag($0) }
                    }
                    Stepper("Shift start: \(shiftStart):00", value: $shiftStart, in: 0...23)
                    Stepper("Shift end: \(shiftEnd):00", value: $shiftEnd, in: 1...24)
                    Toggle("Active account", isOn: $active)
                }
                Section {
                    Button {
                        Task {
                            await appState.saveEmployee(
                                existingId: existing?.id,
                                fullName: fullName,
                                email: email,
                                phone: phone,
                                area: area,
                                transmission: transmission,
                                vehicleReg: vehicleReg,
                                active: active,
                                shiftStart: shiftStart,
                                shiftEnd: shiftEnd
                            )
                            dismiss()
                        }
                    } label: {
                        Text(existing == nil ? "Add Instructor" : "Save Changes")
                            .font(.headline)
                            .foregroundStyle(KudosColors.yellow)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 10)
                            .background(KudosColors.black, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                    .disabled(fullName.isEmpty || email.isEmpty || phone.isEmpty)
                    .listRowBackground(Color.clear)
                }
            }
            .navigationTitle(existing == nil ? "Add Instructor" : "Edit Instructor")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) { Button("Cancel") { dismiss() } }
            }
            .onAppear {
                if let existing {
                    fullName = existing.fullName
                    email = existing.email
                    phone = existing.phone
                    vehicleReg = existing.vehicleReg
                    area = existing.parsedArea
                    transmission = existing.parsedTransmission
                    active = existing.active
                    shiftStart = existing.shiftStartHour
                    shiftEnd = existing.shiftEndHour
                }
            }
        }
    }
}

struct InquiryDetailSheet: View {
    @EnvironmentObject private var appState: KudosAppState
    @Environment(\.dismiss) private var dismiss
    let inquiry: Inquiry

    private var assignedEmployee: Employee? {
        appState.employees.first(where: { $0.id == inquiry.assignedEmployeeId || $0.id == inquiry.offeredEmployeeId })
    }

    var body: some View {
        NavigationStack {
            List {
                Section("Student") {
                    LabeledContent("Name", value: inquiry.studentName)
                    LabeledContent("Phone", value: inquiry.phone)
                    LabeledContent("Postcode", value: inquiry.postcode)
                    LabeledContent("Address", value: inquiry.address)
                    LabeledContent("Status") {
                        InquiryStatusBadge(status: inquiry.parsedStatus, urgent: inquiry.urgent)
                    }
                    if !inquiry.notes.isEmpty {
                        Text(inquiry.notes).font(.caption).foregroundStyle(KudosColors.secondaryText)
                    }
                }

                if let emp = assignedEmployee {
                    Section("Instructor Actions (\(emp.fullName))") {
                        Button {
                            let msg = MessagingHelper.formatWhatsAppMessage(
                                employeeName: emp.fullName,
                                inquiry: inquiry,
                                timeoutMinutes: appState.settings.offerTimeoutMinutes
                            )
                            MessagingHelper.openWhatsApp(phone: emp.phone, message: msg)
                        } label: {
                            Label("Send via WhatsApp", systemImage: "message.fill")
                        }
                        Button {
                            let body = MessagingHelper.formatWhatsAppMessage(
                                employeeName: emp.fullName,
                                inquiry: inquiry,
                                timeoutMinutes: appState.settings.offerTimeoutMinutes
                            )
                            MessagingHelper.openEmail(
                                to: emp.email,
                                subject: "Kudos Lead: \(inquiry.studentName) (\(inquiry.postcode))",
                                body: body
                            )
                        } label: {
                            Label("Send via Email", systemImage: "envelope.fill")
                        }
                    }
                }

                Section {
                    Button(role: .destructive) {
                        Task {
                            await appState.deleteInquiry(inquiry)
                            dismiss()
                        }
                    } label: {
                        Label("Delete Inquiry", systemImage: "trash")
                    }
                }
            }
            .navigationTitle("Inquiry Details")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) { Button("Done") { dismiss() } }
            }
        }
    }
}

struct NotificationsSheet: View {
    @EnvironmentObject private var appState: KudosAppState
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                if appState.notifications.isEmpty {
                    Text("No notifications yet.")
                        .foregroundStyle(KudosColors.secondaryText)
                } else {
                    ForEach(appState.notifications.prefix(25)) { notif in
                        Button {
                            Task { await appState.markNotificationRead(notif.id) }
                        } label: {
                            VStack(alignment: .leading, spacing: 4) {
                                HStack {
                                    Text(notif.title).font(.subheadline.bold())
                                    Spacer()
                                    Text(AllocationMath.shortTime(notif.createdAt))
                                        .font(.kudosMono(10))
                                        .foregroundStyle(KudosColors.secondaryText)
                                }
                                Text(notif.body)
                                    .font(.caption)
                                    .foregroundStyle(KudosColors.secondaryText)
                            }
                        }
                    }
                }
            }
            .navigationTitle("Notifications")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) { Button("Done") { dismiss() } }
            }
        }
    }
}
