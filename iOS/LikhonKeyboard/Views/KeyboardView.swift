// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// The keys: drawing them, and turning touches into key presses. Every touch goes to the nearest key, so the gaps
// between keys are never dead. It knows nothing about text or the engine.

import UIKit

struct KeyboardMetrics: Equatable {
    var rowHeight: CGFloat
    var stripHeight: CGFloat
    var gapX: CGFloat
    var gapY: CGFloat
    var font: CGFloat
    var corner: CGFloat
    /// A number row and all the keys, at iPad width.
    var wide: Bool

    /// By the room the keyboard is given, never by the device: a floating iPad keyboard is as narrow as a phone's.
    static func fitting(width: CGFloat, verticalCompact: Bool) -> KeyboardMetrics {
        if verticalCompact { return .init(rowHeight: 39, stripHeight: 34, gapX: 5, gapY: 5, font: 21, corner: 6, wide: false) }
        if width >= 1000 { return .init(rowHeight: 68, stripHeight: 50, gapX: 8, gapY: 8, font: 26, corner: 8, wide: true) }
        if width >= 600 { return .init(rowHeight: 58, stripHeight: 48, gapX: 7, gapY: 7, font: 24, corner: 8, wide: true) }
        return .init(rowHeight: width < 350 ? 47 : 54, stripHeight: 44, gapX: 5, gapY: 7, font: 24, corner: 7, wide: false)
    }

    func height(rows: Int) -> CGFloat { stripHeight + CGFloat(rows) * rowHeight + 6 }
}

protocol KeyboardViewDelegate: AnyObject {
    func keyPressed(_ action: Key.Action)
    /// Which of a key's choices is in use now, to start on it: letting go without moving then changes nothing.
    func currentChoice(of key: Key) -> Int?
    /// Backspace held down: `words` once it has been held for long enough to mean more than letters.
    func backspaceHeld(words: Bool)
    func shiftDoubleTapped()
    func cursorSlideBegan()
    func cursorSlid(by characters: Int)
}

final class KeyView: UIView {
    let key: Key
    private let label = SignLabel()
    private let hint = SignLabel()
    private let icon = UIImageView()
    private let base: UIColor
    private let main: Bool
    var onActivate: ((Key.Action) -> Void)?

    var pressed = false { didSet { backgroundColor = pressed && !main ? Design.sel : base; if main { alpha = pressed ? 0.7 : 1 } } }

    init(key: Key, metrics: KeyboardMetrics, look: Look) {
        self.key = key
        main = look.main
        base = look.main ? Design.accent : look.special ? Design.functionKey : Design.key
        super.init(frame: .zero)
        isUserInteractionEnabled = false
        backgroundColor = base
        layer.cornerRadius = metrics.corner
        // Flat keys: only a hint of an edge, so white keys stand out from the light ground.
        layer.shadowColor = UIColor.black.cgColor
        layer.shadowOffset = CGSize(width: 0, height: 1)
        layer.shadowOpacity = 0.12
        layer.shadowRadius = 0
        isAccessibilityElement = true
        accessibilityTraits = .keyboardKey
        accessibilityIdentifier = "key-" + key.id
        accessibilityLabel = look.spoken ?? key.label
        accessibilityValue = look.value
        // What a hold offers, for VoiceOver.
        accessibilityCustomActions = key.alternates.map { a in
            UIAccessibilityCustomAction(name: a.label) { [weak self] _ in self?.onActivate?(a.action); return true }
        }

        label.text = look.icon == nil && look.symbol == nil ? (look.title ?? key.label) : nil
        label.font = .likhon(look.quiet ? (metrics.wide ? 18 : 15) : look.special ? metrics.font * 0.72 : (key.label.count > 2 ? 13 : metrics.font))
        label.textColor = look.quiet ? Design.muted : Design.ink
        label.textAlignment = .center
        label.adjustsFontSizeToFitWidth = true
        label.minimumScaleFactor = 0.5
        addSubview(label)
        if let name = look.icon { icon.image = UIImage(named: name) } else if let symbol = look.symbol {
            icon.image = UIImage(systemName: symbol, withConfiguration: UIImage.SymbolConfiguration(pointSize: metrics.font * 0.8))
            icon.tintColor = Design.ink
        }
        icon.contentMode = look.icon == nil ? .center : .scaleAspectFit
        addSubview(icon)
        hint.text = key.hint
        hint.font = .likhon(metrics.wide ? 13 : 10)
        hint.textColor = Design.muted
        hint.textAlignment = .right
        addSubview(hint)
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    /// What a key looks like beyond its label.
    struct Look {
        var special = false
        /// Return: in the accent colour.
        var main = false
        var title: String?
        /// An icon from Reference/design-v2/icons.js.
        var icon: String?
        /// Apple's own symbol, where the icon set has none (the globe and the backspace).
        var symbol: String?
        var spoken: String?
        /// For the space bar: the layout in use.
        var value: String?
        var quiet = false
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        label.frame = bounds.insetBy(dx: 1, dy: 0)
        let side = min(24, bounds.height - 10)
        icon.frame = CGRect(x: (bounds.width - side) / 2, y: (bounds.height - side) / 2, width: side, height: side)
        hint.frame = CGRect(x: 2, y: 1, width: bounds.width - 5, height: 14)
        layer.shadowPath = UIBezierPath(roundedRect: bounds, cornerRadius: layer.cornerRadius).cgPath
    }

    // VoiceOver's double tap: there is no touch to follow.
    override func accessibilityActivate() -> Bool {
        onActivate?(key.action)
        return true
    }
}

final class KeyboardView: UIView {
    weak var delegate: KeyboardViewDelegate?
    /// Where the bubble and the long-press choices are drawn: the whole keyboard, so they may cover the strip.
    weak var overlay: UIView?

    private(set) var keyViews: [KeyView] = []
    private var layoutInUse = KeyboardLayout(rows: [], units: 10)
    private var metrics = KeyboardMetrics.fitting(width: 320, verticalCompact: false)
    private var nextButton: UIButton?

    override init(frame: CGRect) {
        super.init(frame: frame)
        isMultipleTouchEnabled = true
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    /// Replaces the keys. `nextKeyboard` must be a real control: iOS follows its touches to show the keyboard list.
    func show(_ layout: KeyboardLayout, metrics: KeyboardMetrics, nextKeyboard: UIButton?, look: (Key) -> KeyView.Look) {
        cancelTouches()
        layoutInUse = layout
        self.metrics = metrics
        keyViews.forEach { $0.removeFromSuperview() }
        keyViews = layout.rows.joined().map { key in
            let v = KeyView(key: key, metrics: metrics, look: look(key))
            v.onActivate = { [weak self] in self?.delegate?.keyPressed($0) }
            addSubview(v)
            return v
        }
        nextButton = nextKeyboard
        if let b = nextKeyboard, let v = keyViews.first(where: { $0.key.action == .nextKeyboard }) {
            v.isAccessibilityElement = false
            addSubview(b)
        } else { nextKeyboard?.removeFromSuperview() }
        setNeedsLayout()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let side: CGFloat = metrics.wide ? 6 : 3
        let unit = (bounds.width - side * 2) / CGFloat(layoutInUse.units)
        var i = 0
        for (r, row) in layoutInUse.rows.enumerated() {
            let total = row.reduce(0) { $0 + $1.width + $1.gap }
            var x = side + CGFloat(layoutInUse.units - total) / 2 * unit
            for key in row {
                x += CGFloat(key.gap) * unit
                let w = CGFloat(key.width) * unit
                keyViews[i].frame = CGRect(x: x + metrics.gapX / 2, y: CGFloat(r) * metrics.rowHeight + metrics.gapY / 2,
                                           width: w - metrics.gapX, height: metrics.rowHeight - metrics.gapY)
                x += w
                i += 1
            }
        }
        if let b = nextButton, let v = keyViews.first(where: { $0.key.action == .nextKeyboard }) {
            b.frame = v.frame.insetBy(dx: -metrics.gapX / 2, dy: -metrics.gapY / 2)
        }
    }

    // MARK: Touches

    private final class Press {
        var view: KeyView
        var start: CGPoint
        var steps = 0
        var moved = false
        var mode = Mode.key
        var timer: Timer?
        var choices: ChoicesView?
        enum Mode { case key, choices, slide, done }
        init(_ view: KeyView, _ start: CGPoint) { self.view = view; self.start = start }
    }
    private var presses: [UITouch: Press] = [:]
    private var bubble: BubbleView?
    private var lastShift = Date.distantPast

    static let longPress = 0.4
    /// Points the finger travels on the space bar for one character.
    static let slideStep: CGFloat = 9

    private func nearest(_ p: CGPoint) -> KeyView? {
        func distance(_ f: CGRect) -> CGFloat {
            let dx = max(f.minX - p.x, 0, p.x - f.maxX), dy = max(f.minY - p.y, 0, p.y - f.maxY)
            return dx * dx + dy * dy
        }
        return keyViews.min { distance($0.frame) < distance($1.frame) }
    }

    override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
        for t in touches {
            // Fast typing: the next finger lands before the last one lifts, so that key is typed now.
            for (_, p) in presses where p.mode == .key { finish(p) }
            guard let v = nearest(t.location(in: self)) else { continue }
            let p = Press(v, t.location(in: self))
            presses[t] = p
            v.pressed = true
            begin(p)
        }
    }

    private func begin(_ p: Press) {
        switch p.view.key.action {
        case .shift:
            let double = Date().timeIntervalSince(lastShift) < 0.35
            lastShift = double ? .distantPast : Date()
            p.mode = .done
            if double { delegate?.shiftDoubleTapped() } else { delegate?.keyPressed(.shift) }
        case .backspace:
            p.mode = .done
            delegate?.keyPressed(.backspace)
            repeatBackspace(p, count: 0)
        default:
            showBubble(p.view)
            waitForLongPress(p)
        }
    }

    private func repeatBackspace(_ p: Press, count: Int) {
        p.timer = Timer.scheduledTimer(withTimeInterval: count == 0 ? 0.45 : (count < 20 ? 0.1 : 0.25), repeats: false) { [weak self, weak p] _ in
            guard let self = self, let p = p else { return }
            self.delegate?.backspaceHeld(words: count >= 20)
            self.repeatBackspace(p, count: count + 1)
        }
    }

    private func waitForLongPress(_ p: Press) {
        p.timer?.invalidate()
        guard !p.view.key.alternates.isEmpty else { return }
        p.timer = Timer.scheduledTimer(withTimeInterval: Self.longPress, repeats: false) { [weak self, weak p] _ in
            guard let self = self, let p = p, p.mode == .key, let overlay = self.overlay else { return }
            self.hideBubble()
            p.mode = .choices
            let c = ChoicesView(p.view.key.alternates, over: self.convert(p.view.frame, to: overlay), in: overlay.bounds, metrics: self.metrics)
            if let now = self.delegate?.currentChoice(of: p.view.key) { c.start(on: p.view.key.alternates[now]) }
            overlay.addSubview(c)
            p.choices = c
            p.moved = false
        }
    }

    override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
        for t in touches {
            guard let p = presses[t] else { continue }
            let at = t.location(in: self)
            switch p.mode {
            case .done: break
            case .choices:
                // A finger is never quite still: only a real move chooses something else, to the side or up off the key
                // onto the choice above it.
                if abs(at.x - p.start.x) > 12 || at.y < p.view.frame.minY { p.moved = true }
                if p.moved { p.choices?.select(x: t.location(in: overlay).x) }
            case .slide: slide(p, to: at.x)
            case .key:
                if p.view.key.action == .space {
                    if abs(at.x - p.start.x) > 14 {
                        p.mode = .slide
                        p.start = at
                        p.timer?.invalidate()
                        delegate?.cursorSlideBegan()
                    }
                } else if let v = nearest(at), v !== p.view, v.frame.contains(at), v.key.action != .space {
                    // The finger slid onto another key before lifting: that key is meant.
                    p.view.pressed = false
                    p.view = v
                    v.pressed = true
                    showBubble(v)
                    waitForLongPress(p)
                }
            }
        }
    }

    private func slide(_ p: Press, to x: CGFloat) {
        let steps = Int((x - p.start.x) / Self.slideStep)
        if steps != p.steps {
            delegate?.cursorSlid(by: steps - p.steps)
            p.steps = steps
        }
    }

    override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
        for t in touches { if let p = presses.removeValue(forKey: t) { finish(p) } }
    }

    override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
        for t in touches { if let p = presses.removeValue(forKey: t) { p.mode = .done; finish(p) } }
    }

    private func finish(_ p: Press) {
        let mode = p.mode, choice = p.choices?.selected
        p.mode = .done
        p.timer?.invalidate()
        p.choices?.removeFromSuperview()
        p.view.pressed = false
        hideBubble()
        if mode == .key { delegate?.keyPressed(p.view.key.action) } else if mode == .choices, let c = choice { delegate?.keyPressed(c.action) }
    }

    /// The keys are about to be replaced or hidden: nothing half-pressed may type later.
    func cancelTouches() {
        for p in presses.values { p.mode = .done; finish(p) }
        // A held Shift or backspace keeps its touch entry until the finger lifts; its key view is gone, which is fine.
    }

    // MARK: Bubble

    private func showBubble(_ v: KeyView) {
        hideBubble()
        guard !metrics.wide, let overlay = overlay else { return }
        switch v.key.action { case .engine, .text: break; default: return }
        let b = BubbleView(v.key.label, over: convert(v.frame, to: overlay), in: overlay.bounds, metrics: metrics)
        overlay.addSubview(b)
        bubble = b
    }

    private func hideBubble() {
        bubble?.removeFromSuperview()
        bubble = nil
    }
}

/// The pressed key, enlarged above the finger.
final class BubbleView: UIView {
    init(_ text: String, over key: CGRect, in room: CGRect, metrics: KeyboardMetrics) {
        let head = CGSize(width: max(key.width * 1.55, 46), height: min(metrics.rowHeight, max(key.minY - 1, 28)))
        let x = min(max(key.midX - head.width / 2, 2), room.width - head.width - 2)
        super.init(frame: CGRect(x: x, y: max(key.minY - head.height - 4, 0), width: head.width, height: head.height))
        isUserInteractionEnabled = false
        backgroundColor = Design.bubble
        layer.cornerRadius = 10
        layer.shadowOpacity = 0.25
        layer.shadowRadius = 3
        layer.shadowOffset = CGSize(width: 0, height: 1)
        let l = SignLabel(frame: bounds)
        l.text = text
        l.font = .likhon(metrics.font * 1.5)
        l.textColor = Design.ink
        l.textAlignment = .center
        l.adjustsFontSizeToFitWidth = true
        addSubview(l)
    }

    required init?(coder: NSCoder) { fatalError("not used") }
}

/// What a long press offers, in a row above the key. The first choice is the one over the finger.
final class ChoicesView: UIView {
    private let choices: [Key.Alternate]
    private var labels: [SignLabel] = []
    private var index = 0
    var selected: Key.Alternate? { choices[index] }

    init(_ alternates: [Key.Alternate], over key: CGRect, in room: CGRect, metrics: KeyboardMetrics) {
        let words = alternates.contains { $0.label.count > 4 }
        let cell = min(words ? Self.wordCell : max(key.width, metrics.wide ? 48 : 36), (room.width - 12) / CGFloat(alternates.count))
        let w = cell * CGFloat(alternates.count) + 4, h = metrics.rowHeight
        let fromRight = key.midX > room.midX
        choices = fromRight ? alternates.reversed() : alternates
        let x = fromRight ? key.midX + cell / 2 - w + 2 : key.midX - cell / 2 - 2
        super.init(frame: CGRect(x: min(max(x, 4), room.width - w - 4), y: max(key.minY - h - 2, 0), width: w, height: h))
        isUserInteractionEnabled = false
        accessibilityIdentifier = "choices"
        backgroundColor = Design.bubble
        layer.cornerRadius = 10
        layer.shadowOpacity = 0.25
        layer.shadowRadius = 3
        layer.shadowOffset = CGSize(width: 0, height: 1)
        for (i, c) in choices.enumerated() {
            let l = SignLabel(frame: CGRect(x: 2 + CGFloat(i) * cell, y: 2, width: cell, height: h - 4))
            l.text = c.label
            l.font = .likhon(words ? 15 : c.label.count > 2 ? 12 : metrics.font)
            l.adjustsFontSizeToFitWidth = true
            l.textAlignment = .center
            l.textColor = Design.ink
            l.layer.cornerRadius = 6
            l.clipsToBounds = true
            addSubview(l)
            labels.append(l)
        }
        index = fromRight ? choices.count - 1 : 0
        mark()
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    static let wordCell: CGFloat = 84

    func start(on choice: Key.Alternate) {
        if let i = choices.firstIndex(of: choice) { index = i; mark() }
    }

    func select(x: CGFloat) {
        let cell = labels[0].frame.width
        index = min(max(Int((x - frame.minX - 2) / cell), 0), choices.count - 1)
        mark()
    }

    private func mark() {
        for (i, l) in labels.enumerated() {
            l.backgroundColor = i == index ? Design.accent : .clear
            l.textColor = i == index ? Design.on : Design.ink
        }
    }
}
