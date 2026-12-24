// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// The settings, on the keyboard itself: without "Allow Full Access" the setup app cannot change them.

import UIKit

final class SettingsPanel: UIView {
    var onChange: ((KeyboardSettings) -> Void)?
    var onForget: (() -> Void)?
    var onDone: (() -> Void)?

    private var settings: KeyboardSettings
    private let scroll = UIScrollView()
    private let stack = UIStackView()
    private let header = UIView()
    private let title = UILabel()
    private let done = UIButton(type: .system)
    private let forget = UIButton(type: .system)
    private var sure = false

    init(_ settings: KeyboardSettings) {
        self.settings = settings
        super.init(frame: .zero)
        accessibilityIdentifier = "settings-panel"
        backgroundColor = Design.surface
        title.text = Text["kb.settings"]
        title.font = .likhon(17, semibold: true)
        title.textColor = Design.ink
        button(done, Text["done"], "settings-done")
        done.addTarget(self, action: #selector(finish), for: .touchUpInside)
        [title, done].forEach(header.addSubview)
        stack.axis = .vertical
        stack.spacing = 1
        scroll.alwaysBounceVertical = true
        scroll.addSubview(stack)
        [header, scroll].forEach(addSubview)

        choice("kb.layout", "layout", BanglaLayout.allCases.map { Text["layout." + $0.rawValue] },
               BanglaLayout.allCases.firstIndex(of: settings.layout) ?? 0, icon: "languages") { $0.layout = BanglaLayout.allCases[$1] }
        choice("kb.digits", "digits", ["123", "১২৩"], settings.banglaDigits ? 1 : 0) { $0.banglaDigits = $1 == 1 }
        choice("kb.dari", "dari", ["।", "."], settings.dari ? 0 : 1) { $0.dari = $1 == 0 }
        toggle("kb.suggestions", "suggestions", \.suggestions)
        toggle("kb.autocorrect", "autocorrect", \.autocorrect)
        toggle("kb.learn", "learn", \.learn, note: "kb.learnP")
        button(forget, Text["kb.forgetAll"], "settings-forget")
        forget.setTitleColor(Design.red, for: .normal)
        forget.addTarget(self, action: #selector(forgetWords), for: .touchUpInside)
        row(Text["kb.forget"], nil, forget)
        // Only on iPhone and iPad, so after what every phone has.
        toggle("kb.underline", "underline", \.underline, note: "kb.underlineP")
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    private func button(_ b: UIButton, _ text: String, _ id: String) {
        b.setTitle(text, for: .normal)
        b.titleLabel?.font = .likhon(16, semibold: true)
        b.setTitleColor(Design.accent, for: .normal)
        b.accessibilityIdentifier = id
    }

    private func row(_ name: String, _ note: String?, _ control: UIView, icon: String? = nil) {
        let l = UILabel()
        l.numberOfLines = 0
        let text = NSMutableAttributedString(string: name, attributes: [.font: UIFont.likhon(15), .foregroundColor: Design.ink])
        if let n = note { text.append(NSAttributedString(string: "\n" + n, attributes: [.font: UIFont.likhon(12), .foregroundColor: Design.muted])) }
        l.attributedText = text
        l.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        control.setContentHuggingPriority(.required, for: .horizontal)
        control.setContentCompressionResistancePriority(.required, for: .horizontal)
        let r = UIStackView(arrangedSubviews: [l, control])
        if let icon = icon {
            let i = UIImageView(image: UIImage(named: icon))
            i.setContentHuggingPriority(.required, for: .horizontal)
            i.setContentCompressionResistancePriority(.required, for: .horizontal)
            r.insertArrangedSubview(i, at: 0)
        }
        r.alignment = .center
        r.spacing = 10
        r.isLayoutMarginsRelativeArrangement = true
        r.layoutMargins = UIEdgeInsets(top: 6, left: 14, bottom: 6, right: 14)
        r.heightAnchor.constraint(greaterThanOrEqualToConstant: 46).isActive = true
        stack.addArrangedSubview(r)
    }

    private func choice(_ name: String, _ id: String, _ items: [String], _ index: Int, icon: String? = nil, _ set: @escaping (inout KeyboardSettings, Int) -> Void) {
        let c = UISegmentedControl(items: items)
        c.selectedSegmentIndex = index
        c.selectedSegmentTintColor = Design.sel
        c.setTitleTextAttributes([.font: UIFont.likhon(14), .foregroundColor: Design.ink], for: .normal)
        c.setTitleTextAttributes([.font: UIFont.likhon(14, semibold: true), .foregroundColor: Design.accent], for: .selected)
        c.accessibilityIdentifier = "settings-" + id
        c.addAction(UIAction { [weak self] a in
            guard let self = self, let c = a.sender as? UISegmentedControl else { return }
            set(&self.settings, c.selectedSegmentIndex)
            self.onChange?(self.settings)
        }, for: .valueChanged)
        row(Text[name], nil, c, icon: icon)
    }

    private func toggle(_ name: String, _ id: String, _ path: WritableKeyPath<KeyboardSettings, Bool>, note: String? = nil) {
        let s = UISwitch()
        s.isOn = settings[keyPath: path]
        s.onTintColor = Design.accent
        s.accessibilityIdentifier = "settings-" + id
        s.accessibilityLabel = Text[name]
        s.addAction(UIAction { [weak self] a in
            guard let self = self, let s = a.sender as? UISwitch else { return }
            self.settings[keyPath: path] = s.isOn
            self.onChange?(self.settings)
        }, for: .valueChanged)
        row(Text[name], note.map { Text[$0] }, s)
    }

    @objc private func finish() { onDone?() }

    @objc private func forgetWords() {
        // Two taps: a keyboard cannot show an alert.
        forget.setTitle(Text[sure ? "kb.forgotten" : "kb.forgetSure"], for: .normal)
        if sure { onForget?(); forget.isEnabled = false }
        sure.toggle()
    }

    override func layoutSubviews() {
        super.layoutSubviews()
        let width = min(bounds.width, 640), x = (bounds.width - width) / 2
        header.frame = CGRect(x: x, y: 0, width: width, height: 42)
        done.sizeToFit()
        done.frame = CGRect(x: width - done.bounds.width - 28, y: 0, width: done.bounds.width + 28, height: 42)
        title.frame = CGRect(x: 14, y: 0, width: width - done.bounds.width - 20, height: 42)
        scroll.frame = CGRect(x: 0, y: 42, width: bounds.width, height: bounds.height - 42)
        let h = stack.systemLayoutSizeFitting(CGSize(width: width, height: 0), withHorizontalFittingPriority: .required, verticalFittingPriority: .fittingSizeLevel).height
        stack.frame = CGRect(x: x, y: 0, width: width, height: h)
        scroll.contentSize = CGSize(width: bounds.width, height: h + 8)
    }
}
