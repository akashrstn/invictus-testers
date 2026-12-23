import Foundation
import Observation
import SwiftUI
import UIKit

/// The lines at the foot of the screen after a block moved or went, each with Undo while it can be
/// undone. The newest leads; up to two older ones wait behind it, so a quick second change does not
/// take the first one's Undo away. Each goes by itself after a few seconds.
@MainActor
@Observable
final class UndoCenter {
    struct Toast: Equatable, Identifiable {
        let id: Int
        let line: String
        let canUndo: Bool
    }

    static let most = 3

    @ObservationIgnored private let lasts: Duration

    /// Newest first.
    private(set) var toasts: [Toast] = []
    /// Fanned out: they stay while he reads them.
    private(set) var isOpen = false
    @ObservationIgnored private var undoActions: [Int: () -> Void] = [:]
    @ObservationIgnored private var count = 0

    /// The newest.
    var toast: Toast? { toasts.first }

    init(lasts: Duration = .seconds(6)) {
        self.lasts = lasts
    }

    func show(_ line: String, undo: (() -> Void)? = nil) {
        count += 1
        let id = count
        undoActions[id] = undo
        toasts.insert(Toast(id: id, line: line, canUndo: undo != nil), at: 0)
        for old in toasts.dropFirst(UndoCenter.most) { undoActions[old.id] = nil }
        toasts = Array(toasts.prefix(UndoCenter.most))
        AccessibilityNotification.Announcement(line).post()
        expire(id)
    }

    /// Undoes the newest.
    func undo() {
        if let id = toast?.id { undo(id) }
    }

    func undo(_ id: Int) {
        let action = undoActions[id]
        remove(id)
        action?()
    }

    func open() {
        if toasts.count > 1 { isOpen = true }
    }

    /// Back to a pile, and each gets its few seconds again.
    func close() {
        guard isOpen else { return }
        isOpen = false
        for toast in toasts { expire(toast.id) }
    }

    func clear() {
        toasts = []
        undoActions = [:]
        isOpen = false
    }

    private func remove(_ id: Int) {
        toasts.removeAll { $0.id == id }
        undoActions[id] = nil
        if toasts.count < 2 { close() }
    }

    private func expire(_ id: Int) {
        // Long enough to find the button by ear.
        let lasts = UIAccessibility.isVoiceOverRunning ? max(lasts, .seconds(20)) : lasts
        Task { @MainActor [weak self] in
            try? await Task.sleep(for: lasts)
            guard let self, !self.isOpen else { return }
            self.remove(id)
        }
    }
}

/// The pile: the newest in front, the older ones as edges above it. A tap on the edges fans them out,
/// each with its own Undo.
struct UndoStack: View {
    let center: UndoCenter
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let open = center.isOpen
        VStack(spacing: 0) {
            ForEach(Array(center.toasts.enumerated().reversed()), id: \.element.id) { item in
                let depth = CGFloat(item.offset)
                ToastLine(text: item.element.line, id: item.offset == 0 ? "undo.toast" : "undo.toast.\(item.offset)",
                          actionTitle: item.element.canUndo ? "Undo" : nil) {
                    Haptics.play(.undo)
                    center.undo(item.element.id)
                }
                .scaleEffect(open ? 1 : 1 - 0.05 * depth, anchor: .top)
                .opacity(open ? 1 : 1 - 0.3 * Double(depth))
                .allowsHitTesting(open || item.offset == 0)
                .accessibilityHidden(!open && item.offset > 0)
                // Piled up, each older one takes only the few points of it that show.
                .frame(height: open || item.offset == 0 ? nil : 9, alignment: .top)
                .padding(.bottom, open && item.offset > 0 ? Tokens.Space.s2 : 0)
                .zIndex(-Double(depth))
                .transition(reduceMotion ? .opacity : .offset(y: 24).combined(with: .opacity))
            }
        }
        .contentShape(Rectangle())
        .onTapGesture { open ? center.close() : center.open() }
        .accessibilityElement(children: .contain)
        .accessibilityAction(named: open ? "Close messages" : "Show all messages") { open ? center.close() : center.open() }
    }
}
