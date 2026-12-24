import UIKit

// PROBE: replaced by the real keyboard in the next step. Types only fixed words into Likhon's own test page.
class KeyboardViewController: UIInputViewController {
    let log = UILabel()
    var lines: [String] = []
    var session: OpaquePointer?
    func note(_ s: String) { lines.append(s); log.text = lines.joined(separator: "\n"); log.accessibilityLabel = log.text }
    func ctx() -> String { "b=[\(textDocumentProxy.documentContextBeforeInput ?? "nil")] a=[\(textDocumentProxy.documentContextAfterInput ?? "nil")]" }
    static func footprint() -> Double {
        var info = task_vm_info_data_t()
        var n = mach_msg_type_number_t(MemoryLayout<task_vm_info_data_t>.size / MemoryLayout<natural_t>.size)
        let r = withUnsafeMutablePointer(to: &info) { $0.withMemoryRebound(to: integer_t.self, capacity: Int(n)) { task_info(mach_task_self_, task_flavor_t(TASK_VM_INFO), $0, &n) } }
        return r == KERN_SUCCESS ? Double(info.phys_footprint) / 1_048_576 : -1
    }
    override func viewDidLoad() {
        super.viewDidLoad()
        log.numberOfLines = 0; log.font = .systemFont(ofSize: 7); log.accessibilityIdentifier = "probe-log"; log.isAccessibilityElement = true
        let row = UIStackView(); row.distribution = .fillEqually
        for (i, n) in ["mark", "insert", "unmark", "mem", "left", "clear", "next", "markempty"].enumerated() {
            let b = UIButton(type: .system); b.setTitle(n, for: .normal); b.accessibilityIdentifier = "p-" + n; b.tag = i
            if n == "next" { b.addTarget(self, action: #selector(handleInputModeList(from:with:)), for: .allTouchEvents) } else { b.addTarget(self, action: #selector(tap(_:)), for: .touchUpInside) }
            row.addArrangedSubview(b)
        }
        let s = UIStackView(arrangedSubviews: [row, log]); s.axis = .vertical; s.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(s)
        let h = view.heightAnchor.constraint(equalToConstant: 260); h.priority = .init(999)
        NSLayoutConstraint.activate([h, row.heightAnchor.constraint(equalToConstant: 60), s.topAnchor.constraint(equalTo: view.topAnchor), s.leadingAnchor.constraint(equalTo: view.leadingAnchor), s.trailingAnchor.constraint(equalTo: view.trailingAnchor), s.bottomAnchor.constraint(equalTo: view.bottomAnchor)])
    }
    @objc func tap(_ b: UIButton) {
        let p = textDocumentProxy
        switch b.accessibilityIdentifier {
        case "p-mark": note("> mark"); p.setMarkedText("আমি", selectedRange: NSRange(location: 3, length: 0)); note("sync " + ctx())
        case "p-insert": note("> insert"); p.insertText("আমি "); note("sync " + ctx())
        case "p-unmark": note("> unmark"); p.unmarkText(); note("sync " + ctx())
        case "p-markempty": note("> markempty"); p.setMarkedText("", selectedRange: NSRange(location: 0, length: 0)); note("sync " + ctx())
        case "p-left": note("> left"); p.adjustTextPosition(byCharacterOffset: -1); note("sync " + ctx())
        case "p-clear": lines = []; note("w=\(view.bounds.width) h=\(view.bounds.height) safe=\(view.safeAreaInsets) needs=\(needsInputModeSwitchKey) full=\(hasFullAccess) v=\(traitCollection.verticalSizeClass.rawValue)")
        case "p-mem":
            note("before \(Self.footprint())")
            session = likhon_session_new()
            let ok = likhon_session_load_dictionary(session, Bundle.main.path(forResource: "words.full", ofType: "sqlite")!)
            var c: UnsafePointer<CChar>?; var q: UnsafePointer<CChar>?
            for w in ["ami ", "bangladesh ", "k", "o", "r", "b"] { for u in w.unicodeScalars { _ = likhon_session_key(session, u.value, &c, &q) } }
            note("after \(Self.footprint()) dict=\(ok) rows=\(likhon_session_row_count(session)) pre=\(String(cString: q!))")
            let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            note("user=\(likhon_session_open_user_data(session, dir.appendingPathComponent("user.sqlite").path))")
        default: break
        }
    }
    override func textWillChange(_ i: UITextInput?) { note("tWill " + ctx()) }
    override func textDidChange(_ i: UITextInput?) { note("tDid " + ctx()) }
    override func selectionWillChange(_ i: UITextInput?) { note("sWill " + ctx()) }
    override func selectionDidChange(_ i: UITextInput?) { note("sDid " + ctx()) }
}
