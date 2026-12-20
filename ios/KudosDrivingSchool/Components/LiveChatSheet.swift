import SwiftUI

struct LiveChatFloatingButton: View {
    let messageCount: Int
    let action: () -> Void

    @State private var pulse = false

    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) {
                ZStack(alignment: .topTrailing) {
                    Image(systemName: "bubble.left.and.bubble.right.fill")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(KudosColors.yellow)
                    Circle()
                        .fill(KudosColors.green)
                        .frame(width: 7, height: 7)
                        .scaleEffect(pulse ? 1.25 : 0.85)
                        .offset(x: 3, y: -2)
                }
                Text("Live Chat")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.white)
                if messageCount > 0 {
                    Text(messageCount > 99 ? "99+" : "\(messageCount)")
                        .font(.kudosMono(11, weight: .bold))
                        .foregroundStyle(KudosColors.black)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(KudosColors.yellow, in: Capsule())
                }
            }
            .padding(.horizontal, 16)
            .frame(height: 48)
            .background(KudosColors.black, in: Capsule())
            .overlay(
                Capsule().stroke(KudosColors.yellow.opacity(0.72), lineWidth: 1.2)
            )
            .shadow(color: .black.opacity(0.24), radius: 10, y: 5)
        }
        .buttonStyle(KudosScaleButtonStyle())
        .onAppear {
            withAnimation(.easeInOut(duration: 0.95).repeatForever(autoreverses: true)) {
                pulse = true
            }
        }
    }
}

struct LiveChatSheet: View {
    @EnvironmentObject private var appState: KudosAppState
    @Environment(\.dismiss) private var dismiss
    @State private var draft = ""

    private var quickReplies: [String] {
        appState.session?.role == .admin
            ? ["New lead waiting", "Any instructor nearby?", "Great job!", "Please update status"]
            : ["On my way", "Available now", "Lesson done", "Please call me"]
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                ScrollViewReader { proxy in
                    ScrollView {
                        if appState.chatMessages.isEmpty {
                            KudosEmptyState(
                                systemImage: "bubble.left.and.text.bubble.right.fill",
                                title: "Start the team chat",
                                message: "Messages sync live between Kudos Admin and all instructors."
                            )
                            .padding(.top, 48)
                        } else {
                            LazyVStack(spacing: 10) {
                                ForEach(appState.chatMessages) { msg in
                                    let isOwn = msg.senderUid == appState.session?.uid
                                    ChatBubbleView(
                                        message: msg,
                                        isOwn: isOwn,
                                        canDelete: isOwn || appState.session?.role == .admin
                                    ) {
                                        Task { await appState.deleteChatMessage(msg) }
                                    }
                                    .id(msg.id)
                                }
                            }
                            .padding(14)
                        }
                    }
                    .background(KudosColors.cardBackground)
                    .clipShape(RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: KudosRadius.card, style: .continuous)
                            .stroke(KudosColors.border, lineWidth: 1)
                    )
                    .onChange(of: appState.chatMessages.count) { _, _ in
                        if let last = appState.chatMessages.last {
                            withAnimation { proxy.scrollTo(last.id, anchor: .bottom) }
                        }
                    }
                }

                // Quick replies
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(quickReplies, id: \.self) { reply in
                            Button {
                                Task { await appState.sendChatMessage(reply) }
                            } label: {
                                Text(reply)
                                    .font(.caption.weight(.medium))
                                    .foregroundStyle(KudosColors.primaryText)
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 8)
                                    .background(KudosColors.cardBackground, in: Capsule())
                                    .overlay(Capsule().stroke(KudosColors.border, lineWidth: 1))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                // Input bar
                HStack(spacing: 8) {
                    TextField("Message Kudos team…", text: $draft)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 12)
                        .background(KudosColors.cardBackground, in: RoundedRectangle(cornerRadius: 18, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 18, style: .continuous)
                                .stroke(KudosColors.border, lineWidth: 1)
                        )
                        .onSubmit { sendDraft() }

                    Button(action: sendDraft) {
                        ZStack {
                            Circle()
                                .fill(draft.trimmingCharacters(in: .whitespaces).isEmpty ? KudosColors.surfaceVariant : KudosColors.black)
                                .frame(width: 46, height: 46)
                                .overlay(
                                    Circle().stroke(
                                        draft.trimmingCharacters(in: .whitespaces).isEmpty ? .clear : KudosColors.yellow,
                                        lineWidth: 1.2
                                    )
                                )
                            Image(systemName: "paperplane.fill")
                                .font(.system(size: 17, weight: .semibold))
                                .foregroundStyle(draft.trimmingCharacters(in: .whitespaces).isEmpty ? KudosColors.secondaryText : KudosColors.yellow)
                        }
                    }
                    .disabled(draft.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .padding(16)
            .background(KudosColors.background.ignoresSafeArea())
            .navigationTitle("Kudos Live Chat")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") { dismiss() }
                        .fontWeight(.semibold)
                }
            }
        }
    }

    private func sendDraft() {
        let text = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return }
        draft = ""
        Task { await appState.sendChatMessage(text) }
    }
}

private struct ChatBubbleView: View {
    let message: ChatMessage
    let isOwn: Bool
    let canDelete: Bool
    let onDelete: () -> Void

    private var formattedTime: String {
        guard let date = message.createdAt else { return "Now" }
        let fmt = DateFormatter()
        fmt.dateFormat = "HH:mm"
        return fmt.string(from: date)
    }

    var body: some View {
        HStack(alignment: .bottom) {
            if isOwn { Spacer(minLength: 40) }
            VStack(alignment: isOwn ? .trailing : .leading, spacing: 4) {
                HStack(spacing: 6) {
                    Text(isOwn ? "You" : message.senderName)
                        .font(.caption2.weight(.medium))
                        .foregroundStyle(KudosColors.secondaryText)
                    if message.parsedRole == .admin {
                        Text("ADMIN")
                            .font(.kudosMono(9, weight: .bold))
                            .foregroundStyle(KudosColors.black)
                            .padding(.horizontal, 5)
                            .padding(.vertical, 1)
                            .background(KudosColors.yellow, in: RoundedRectangle(cornerRadius: 4))
                    }
                    Text(formattedTime)
                        .font(.kudosMono(10))
                        .foregroundStyle(KudosColors.secondaryText)
                }
                Text(message.text)
                    .font(.subheadline)
                    .foregroundStyle(isOwn ? .white : KudosColors.primaryText)
                    .padding(.horizontal, 14)
                    .padding(.vertical, 10)
                    .background(
                        isOwn ? KudosColors.black : KudosColors.surfaceVariant,
                        in: RoundedRectangle(cornerRadius: 18, style: .continuous)
                    )
                    .contextMenu {
                        if canDelete {
                            Button(role: .destructive, action: onDelete) {
                                Label("Delete Message", systemImage: "trash")
                            }
                        }
                    }
            }
            if !isOwn { Spacer(minLength: 40) }
        }
    }
}
