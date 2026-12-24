// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// The keyboard extension: joins the keys (Views), the typing logic (Core) and the text field iOS gives it.
// Nothing typed is logged, stored or sent. Only whole Bangla words are learned, in the extension's own storage, and
// only when "Learn words" is on and the field is an ordinary one.

import UIKit

/// The engine is shared by every keyboard this process shows: iOS makes a new controller for each app and may keep
/// the old ones, and a second dictionary would count against the extension's memory limit.
private enum Shared {
    static let store = UserDefaults.standard
    static var settings = KeyboardSettings(from: store)
    static let engine: Engine = {
        let e = Engine()
        e.apply(settings)
        if let dictionary = Bundle.main.path(forResource: "words.full", ofType: "sqlite") { e.loadDictionary(dictionary) }
        openWords(e)
        return e
    }()

    private static var folder: URL? {
        guard var f = try? FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask, appropriateFor: nil, create: true)
            .appendingPathComponent("Words", isDirectory: true) else { return nil }
        try? FileManager.default.createDirectory(at: f, withIntermediateDirectories: true)
        // Learned words stay on this device: not in iCloud or computer backups.
        var v = URLResourceValues()
        v.isExcludedFromBackup = true
        try? f.setResourceValues(v)
        return f
    }

    private static func openWords(_ e: Engine) {
        if let f = folder { e.openUserData(f.appendingPathComponent("user.sqlite").path) }
    }

    /// Forget learned words: the file goes, and a new empty one takes its place.
    static func forgetWords() {
        engine.closeUserData()
        if let f = folder { try? FileManager.default.removeItem(at: f) }
        openWords(engine)
    }

    static let labels: [BanglaLayout: FixedLabels] = [BanglaLayout.probhat, .jatiya].reduce(into: [:]) { all, l in
        if let u = Bundle.main.url(forResource: l.rawValue, withExtension: "json"), let d = try? Data(contentsOf: u) { all[l] = FixedLabels(json: d) }
    }
}

final class KeyboardViewController: UIInputViewController {
    private let typist = Typist(engine: Shared.engine)
    private let keys = KeyboardView()
    private let strip = StripView()
    private var panel: SettingsPanel?
    private var height: NSLayoutConstraint?
    private let nextKey = UIButton(type: .custom)

    private var page = Page.letters
    private var bangla = true
    /// A field for numbers: it opens on the digits and stays there.
    private var numbers = false
    private var shift = Shift.off
    private enum Shift { case off, once, locked }
    /// What is on screen now, to rebuild the keys only when something about them changed.
    private var shown: (LayoutRequest, KeyboardMetrics, Shift, UIReturnKeyType)?
    /// The keys' own height. Never taken from the view's: iOS sizes the view by what is in it, and would add to it at
    /// every pass.
    private var keysHeight: CGFloat = 0
    /// The kind of field the page and language were last chosen for.
    private var fieldKind: String?

    // MARK: Life

    override func viewDidLoad() {
        super.viewDidLoad()
        typist.target = self
        typist.askAgain = { [weak self] in
            DispatchQueue.main.asyncAfter(deadline: .now() + Typist.echo + 0.05) { self?.typist.fieldChanged(); self?.refresh() }
        }
        if #available(iOS 26, *), traitCollection.userInterfaceIdiom == .phone {
            // iOS 26 rounds the plate the keyboard stands on. An iPad has a bar of its own in between.
            view.layer.cornerRadius = 27
            view.layer.maskedCorners = [.layerMinXMinYCorner, .layerMaxXMinYCorner]
        }
        view.backgroundColor = Design.ground
        keys.delegate = self
        keys.overlay = view
        keys.accessibilityIdentifier = "keys"
        strip.onPick = { [weak self] in self?.typist.pick($0, $1); self?.refresh() }
        strip.onSettings = { [weak self] in self?.openSettings() }
        nextKey.accessibilityIdentifier = "key-next"
        nextKey.accessibilityLabel = Text["key.next"]
        // iOS follows these touches itself: a tap goes to the next keyboard, a hold lists them all.
        nextKey.addTarget(self, action: #selector(handleInputModeList(from:with:)), for: .allTouchEvents)
        view.addSubview(keys)
        view.addSubview(strip)
        var h = view.heightAnchor.constraint(equalToConstant: 260)
        h.priority = UILayoutPriority(999)
        #if DEBUG  // EXPERIMENT: which way of asking for a height survives a rotation
        variant = Shared.store.integer(forKey: "heightVariant") % 3
        if variant == 1 {  // the height comes from a view pinned to all four edges
            h.isActive = false
            let plate = UIView()
            plate.isUserInteractionEnabled = false
            plate.translatesAutoresizingMaskIntoConstraints = false
            view.insertSubview(plate, at: 0)
            NSLayoutConstraint.activate([plate.topAnchor.constraint(equalTo: view.topAnchor), plate.bottomAnchor.constraint(equalTo: view.bottomAnchor),
                                         plate.leadingAnchor.constraint(equalTo: view.leadingAnchor), plate.trailingAnchor.constraint(equalTo: view.trailingAnchor)])
            h = plate.heightAnchor.constraint(equalToConstant: 260)
            h.priority = UILayoutPriority(999)
        }
        if variant == 2 { (view as? UIInputView)?.allowsSelfSizing = true }
        let press = UILongPressGestureRecognizer(target: self, action: #selector(nextVariant(_:)))
        press.minimumPressDuration = 1.2
        strip.gear.addGestureRecognizer(press)
        #endif
        h.isActive = true
        height = h
    }

    #if DEBUG
    private var variant = 0
    @objc private func nextVariant(_ g: UILongPressGestureRecognizer) {
        if g.state == .began { Shared.store.set((variant + 1) % 3, forKey: "heightVariant") }
    }
    private var seen: [String] = []
    private func diagnosis() -> String {
        var s = "v\(variant) want \(height?.constant ?? -1) \(type(of: view!)) tamic \(view.translatesAutoresizingMaskIntoConstraints)"
        s += " keys \(keys.frame) passes " + seen.suffix(40).joined(separator: " ")
        return s
    }
    #endif

    override func viewWillAppear(_ animated: Bool) {
        super.viewWillAppear(animated)
        // Another app's keyboard may have used the shared engine since.
        typist.apply(Shared.settings)
        fieldKind = nil
        readField()
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        keys.cancelTouches()
        typist.finish()
        closeSettings()
    }

    override func viewWillLayoutSubviews() {
        super.viewWillLayoutSubviews()
        #if DEBUG
        let now = "\(Int(view.bounds.width))x\(Int(view.bounds.height))+\(Int(view.safeAreaInsets.bottom))"
        if seen.last != now { seen.append(now) }
        #endif
        refresh()
        // Clear of the notch and the rounded corners. Below, iOS keeps the gesture bar clear itself, outside this view;
        // its bottom inset must not count here, because it grows with the height asked for.
        let sides = view.safeAreaInsets
        let room = view.bounds.inset(by: UIEdgeInsets(top: 0, left: sides.left, bottom: 0, right: sides.right))
        guard let m = shown?.1 else { return }
        strip.frame = CGRect(x: room.minX, y: room.minY, width: room.width, height: m.stripHeight)
        keys.frame = CGRect(x: room.minX, y: strip.frame.maxY, width: room.width, height: keysHeight)
        panel?.frame = CGRect(x: room.minX, y: 0, width: room.width, height: m.stripHeight + keysHeight)
    }

    override func traitCollectionDidChange(_ previous: UITraitCollection?) {
        super.traitCollectionDidChange(previous)
        view.setNeedsLayout()
    }

    // MARK: The field

    override func textDidChange(_ textInput: UITextInput?) {
        super.textDidChange(textInput)
        readField()
        typist.fieldChanged()
        refresh()
    }

    override func selectionDidChange(_ textInput: UITextInput?) {
        super.selectionDidChange(textInput)
        typist.fieldChanged()
        refresh()
    }

    /// Which field this is: private ones get no suggestions and teach nothing, number fields open on the digits, and
    /// addresses open in English.
    private func readField() {
        let p = textDocumentProxy
        let type = p.keyboardType ?? .default, content = p.textContentType ?? nil
        // iOS has no "do not learn" sign for a field. Switched-off correction is the nearest: codes, names, addresses.
        let secret: [UITextContentType] = [.password, .newPassword, .oneTimeCode, .creditCardNumber, .username]
        let quiet = p.isSecureTextEntry == true || p.autocorrectionType == .no || content.map(secret.contains) == true
        let kind = "\(type.rawValue) \(content?.rawValue ?? "") \(quiet) \(p.documentIdentifier)"
        guard kind != fieldKind else { return }
        fieldKind = kind
        typist.setPrivate(quiet)
        switch type {
        case .numberPad, .decimalPad, .phonePad, .numbersAndPunctuation, .asciiCapableNumberPad: numbers = true
        default: numbers = false
        }
        page = numbers ? .symbols : .letters
        switch type {
        case .emailAddress, .URL, .asciiCapable: bangla = false
        default: bangla = Shared.settings.bangla
        }
        shift = .off
        capitalize()
    }

    /// English starts a sentence with a capital letter when the field asks for it. Bangla has none.
    private func capitalize() {
        guard !bangla, page == .letters, shift != .locked else { return }
        let before = textDocumentProxy.documentContextBeforeInput ?? ""
        let start: Bool
        switch textDocumentProxy.autocapitalizationType ?? .sentences {
        case .sentences:
            let t = before.trimmingCharacters(in: .whitespaces)
            start = t.isEmpty || t.hasSuffix("\n") || (before.last == " " && ".?!".contains(t.last!))
        case .words: start = before.isEmpty || before.last!.isWhitespace
        case .allCharacters: start = true
        default: start = false
        }
        shift = start ? .once : .off
    }

    // MARK: Showing

    private func refresh() {
        let s = Shared.settings
        let m = KeyboardMetrics.fitting(width: view.bounds.width, verticalCompact: traitCollection.verticalSizeClass == .compact)
        let r = LayoutRequest(page: page, bangla: bangla, layout: s.layout, shift: shift != .off, wide: m.wide,
                              banglaDigits: s.banglaDigits, dari: s.dari, needsNextKeyboard: needsInputModeSwitchKey)
        let enter = textDocumentProxy.returnKeyType ?? .default
        if view.bounds.width > 0, shown.map({ $0 == (r, m, shift, enter) }) != true {
            shown = (r, m, shift, enter)
            var layout = Layouts.make(r, fixed: Shared.labels[s.layout])
            for row in layout.rows.indices { for i in layout.rows[row].indices where layout.rows[row][i].action == .language {
                for a in layout.rows[row][i].alternates.indices { layout.rows[row][i].alternates[a].label = Text[layout.rows[row][i].alternates[a].label] }
            } }
            keys.show(layout, metrics: m, nextKeyboard: r.needsNextKeyboard ? nextKey : nil) { look($0, r) }
            let h = m.height(rows: layout.rows.count)
            keysHeight = h - m.stripHeight
            if height?.constant != h { height?.constant = h }
            view.setNeedsLayout()
        }
        #if DEBUG
        strip.gear.accessibilityValue = String(format: "%.1f", Self.megabytes()) + "|" + diagnosis()
        #endif
        strip.show(bangla ? typist.rows : [], selected: typist.selected, title: bangla ? Text["layout." + s.layout.rawValue] : Text["english"])
    }

    #if DEBUG
    /// What iOS counts against the extension's memory limit, for the tests.
    private static func megabytes() -> Double {
        var info = task_vm_info_data_t()
        var n = mach_msg_type_number_t(MemoryLayout<task_vm_info_data_t>.size / MemoryLayout<natural_t>.size)
        let r = withUnsafeMutablePointer(to: &info) { $0.withMemoryRebound(to: integer_t.self, capacity: Int(n)) {
            task_info(mach_task_self_, task_flavor_t(TASK_VM_INFO), $0, &n) } }
        return r == KERN_SUCCESS ? Double(info.phys_footprint) / 1_048_576 : -1
    }
    #endif

    private func look(_ key: Key, _ r: LayoutRequest) -> KeyView.Look {
        switch key.action {
        case .shift: return .init(special: true, icon: shift == .locked ? "chevrons-up" : "arrow-up", spoken: Text["key.shift"], active: shift != .off)
        case .backspace: return .init(special: true, symbol: "delete.left", spoken: Text["key.backspace"])
        case .enter: return .init(special: true, icon: "corner-down-left", spoken: Text["key.enter"])
        case .nextKeyboard: return .init(special: true, symbol: "globe", spoken: Text["key.next"])
        case .hide: return .init(special: true, icon: "chevron-down", spoken: Text["key.hide"])
        case .space: return .init(title: Text[bangla ? "bangla" : "english"], spoken: Text["key.space"], quiet: true)
        case .language: return .init(special: true, spoken: Text[bangla ? "key.toEnglish" : "key.toBangla"], active: true)
        case .page(let p): return .init(special: true, spoken: Text[p == .letters ? "key.letters" : "key.symbols"])
        case .engine, .text, .layout: return .init()
        }
    }

    // MARK: Settings

    private func openSettings() {
        guard panel == nil else { return }
        keys.cancelTouches()
        typist.finish()
        let p = SettingsPanel(Shared.settings)
        p.onChange = { [weak self] s in
            Shared.settings = s
            s.save(to: Shared.store)
            self?.typist.apply(s)
        }
        p.onForget = { Shared.forgetWords() }
        p.onDone = { [weak self] in self?.closeSettings() }
        view.addSubview(p)
        panel = p
        [keys, strip].forEach { $0.accessibilityElementsHidden = true }
        view.setNeedsLayout()
    }

    private func closeSettings() {
        panel?.removeFromSuperview()
        panel = nil
        [keys, strip].forEach { $0.accessibilityElementsHidden = false }
        refresh()
    }
}

extension KeyboardViewController: KeyboardViewDelegate {
    func keyPressed(_ action: Key.Action) {
        switch action {
        case .engine(let c): typist.key(c); released()
        case .text(let s): typist.text(s); released()
        case .space:
            if bangla { typist.key(" ") } else { typist.text(" ") }
            if page != .letters && !numbers { page = .letters }
            capitalize()
        case .enter: typist.text("\n"); capitalize()
        case .backspace: typist.backspace(); capitalize()
        case .shift: shift = shift == .off ? .once : .off
        case .page(let p): page = p; shift = .off; capitalize()
        case .language:
            typist.finish()
            bangla.toggle()
            Shared.settings.bangla = bangla
            Shared.settings.save(to: Shared.store)
            page = .letters
            shift = .off
            capitalize()
        case .layout(let layout):
            typist.finish()
            bangla = layout != nil
            Shared.settings.bangla = bangla
            if let l = layout { Shared.settings.layout = l }
            Shared.settings.save(to: Shared.store)
            typist.apply(Shared.settings)
            page = .letters
            shift = .off
            capitalize()
        case .hide: typist.finish(); dismissKeyboard()
        case .nextKeyboard: typist.finish(); advanceToNextInputMode()  // VoiceOver; touches go through `nextKey`
        }
        refresh()
    }

    private func released() { if shift == .once { shift = .off }; capitalizeAll() }
    private func capitalizeAll() { if !bangla, textDocumentProxy.autocapitalizationType == .allCharacters { capitalize() } }

    func currentChoice(of key: Key) -> Int? {
        guard key.action == .language else { return nil }
        return key.alternates.firstIndex { $0.action == .layout(bangla ? Shared.settings.layout : nil) }
    }

    func backspaceHeld(words: Bool) {
        if words { typist.deleteWord() } else { typist.backspace() }
        refresh()
    }

    func shiftDoubleTapped() { shift = .locked; refresh() }
    func cursorSlideBegan() { typist.finish(); refresh() }
    func cursorSlid(by characters: Int) { typist.moveCursor(by: characters) }
}

extension KeyboardViewController: TextTarget {
    var before: String? { textDocumentProxy.documentContextBeforeInput }
    var after: String? { textDocumentProxy.documentContextAfterInput }
    var hasText: Bool { textDocumentProxy.hasText }
    func insert(_ text: String) { textDocumentProxy.insertText(text) }
    func deleteBackward() { textDocumentProxy.deleteBackward() }
    func setMarked(_ text: String) { textDocumentProxy.setMarkedText(text, selectedRange: NSRange(location: text.utf16.count, length: 0)) }
    func unmark() { textDocumentProxy.unmarkText() }
    func moveCursor(by characters: Int) { textDocumentProxy.adjustTextPosition(byCharacterOffset: characters) }
}
