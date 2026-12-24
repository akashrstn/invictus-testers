import UIKit

/// Temporary: who gets a touch.
@MainActor
enum Dbg {
    static let path = ProcessInfo.processInfo.environment["DBG_LOG"]
    static let variant = ProcessInfo.processInfo.environment["DBG_VARIANT"] ?? ""

    static func off(_ part: String) -> Bool {
        if variant.hasPrefix("only") { return variant != "only" + part }
        return variant == "no" + part || variant == "bare"
    }

    static func log(_ line: String) {
        guard let path else { return }
        let text = "DBG \(variant) \(String(format: "%.2f", ProcessInfo.processInfo.systemUptime)) \(line)\n"
        if let handle = FileHandle(forWritingAtPath: path) {
            handle.seekToEndOfFile()
            handle.write(Data(text.utf8))
            try? handle.close()
        } else {
            try? text.write(toFile: path, atomically: true, encoding: .utf8)
        }
    }

    static func install() {
        guard path != nil,
              let a = class_getInstanceMethod(UIWindow.self, #selector(UIWindow.sendEvent(_:))),
              let b = class_getInstanceMethod(UIWindow.self, #selector(UIWindow.dbg_sendEvent(_:))) else { return }
        method_exchangeImplementations(a, b)
        log("installed")
    }

    static func name(_ view: UIView?) -> String { view.map { String(String(describing: type(of: $0)).prefix(60)) } ?? "nil" }
}

extension UIWindow {
    @objc func dbg_sendEvent(_ event: UIEvent) {
        dbg_sendEvent(event)
        guard event.type == .touches else { return }
        for touch in event.allTouches ?? [] where touch.phase == .began || touch.phase == .ended || touch.phase == .cancelled {
            let p = touch.location(in: self)
            Dbg.log("touch \(touch.phase.rawValue) at \(Int(p.x)),\(Int(p.y)) window \(Dbg.name(self)) view \(Dbg.name(touch.view))")
            if touch.phase == .began {
                var view = touch.view
                while let v = view, Dbg.variant == "deep" {
                    let f = v.convert(v.bounds, to: nil)
                    Dbg.log("   \(Dbg.name(v)) \(Int(f.minX)),\(Int(f.minY)) \(Int(f.width))x\(Int(f.height)) on=\(v.isUserInteractionEnabled) gr=\((v.gestureRecognizers ?? []).map { "\(String(describing: type(of: $0)).prefix(40)):\($0.state.rawValue):\($0.isEnabled ? 1 : 0)" }.joined(separator: ","))")
                    view = v.superview
                }
            } else {
                Dbg.log("   recognizers " + (touch.gestureRecognizers ?? []).map { "\(String(describing: type(of: $0)).prefix(40)):\($0.state.rawValue)@\(Dbg.name($0.view).prefix(24))" }.joined(separator: ","))
            }
        }
    }
}
