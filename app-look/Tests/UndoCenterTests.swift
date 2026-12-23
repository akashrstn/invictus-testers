import XCTest
@testable import Invictus

@MainActor
final class UndoCenterTests: XCTestCase {
    func testAnOlderChangeCanStillBeUndone() {
        let center = UndoCenter(lasts: .seconds(60))
        var undone: [String] = []
        center.show("First moved") { undone.append("first") }
        center.show("Second moved") { undone.append("second") }
        XCTAssertEqual(center.toasts.map(\.line), ["Second moved", "First moved"])

        center.undo(center.toasts[1].id)
        XCTAssertEqual(undone, ["first"])
        XCTAssertEqual(center.toast?.line, "Second moved")
        center.undo()
        XCTAssertEqual(undone, ["first", "second"])
        XCTAssertTrue(center.toasts.isEmpty)
    }

    func testItKeepsThree() {
        let center = UndoCenter(lasts: .seconds(60))
        for line in ["1", "2", "3", "4"] { center.show(line) }
        XCTAssertEqual(center.toasts.map(\.line), ["4", "3", "2"])
    }

    func testFannedOutTheyStayAndThenGo() async throws {
        let center = UndoCenter(lasts: .milliseconds(150))
        center.show("1")
        center.show("2")
        center.open()
        try await Task.sleep(for: .milliseconds(500))
        XCTAssertEqual(center.toasts.count, 2, "he is reading them")
        center.close()
        try await Task.sleep(for: .milliseconds(1000))
        XCTAssertTrue(center.toasts.isEmpty)
    }
}
