// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// The row above the keys: the gear, then suggestions while a word is typed; between words the name and, on a phone, a
// button that hides the keyboard. The word Space types
// stands in the middle, with the next two beside it; the rest scroll in.

import UIKit

final class StripView: UIView {
    /// The row's number and the word it showed: a choice counts only while that row still says that word.
    var onPick: ((Int, String) -> Void)?
    var onSettings: (() -> Void)?
    var onHide: (() -> Void)?

    private let scroll = UIScrollView()
    private let stack = UIStackView()
    private let title = UILabel()
    let gear = UIButton(type: .custom)
    private let hide = UIButton(type: .custom)
    private var words: [String] = []
    private var selected = 0

    override init(frame: CGRect) {
        super.init(frame: frame)
        title.font = .likhon(14)
        title.textColor = Design.muted
        title.text = "Likhon"
        title.textAlignment = .center
        title.accessibilityIdentifier = "strip-title"
        hide.setImage(UIImage(named: "chevron-down"), for: .normal)
        hide.accessibilityIdentifier = "strip-hide"
        hide.accessibilityLabel = Text["key.hide"]
        hide.addTarget(self, action: #selector(hideKeyboard), for: .touchUpInside)
        gear.setImage(UIImage(named: "settings"), for: .normal)
        gear.accessibilityIdentifier = "strip-settings"
        gear.accessibilityLabel = Text["kb.settings"]
        gear.addTarget(self, action: #selector(openSettings), for: .touchUpInside)
        scroll.showsHorizontalScrollIndicator = false
        scroll.addSubview(stack)
        stack.spacing = 4
        [title, scroll, gear, hide].forEach(addSubview)
    }

    required init?(coder: NSCoder) { fatalError("not used") }

    func show(_ words: [String], selected: Int, hides: Bool) {
        title.isHidden = !words.isEmpty
        hide.isHidden = !hides || !words.isEmpty
        guard words != self.words || selected != self.selected else { return }
        self.words = words
        self.selected = selected
        stack.arrangedSubviews.forEach { $0.removeFromSuperview() }
        for (place, i) in Self.order(words.count, selected).enumerated() {
            let w = words[i]
            let b = UIButton(type: .custom)
            b.setTitle(w, for: .normal)
            b.titleLabel?.font = .likhon(18)
            b.setTitleColor(i == selected ? Design.accent : Design.ink, for: .normal)
            b.titleLabel?.lineBreakMode = .byTruncatingMiddle
            // The one Space types stands on its own ground.
            b.backgroundColor = i == selected ? Design.key : .clear
            b.layer.cornerRadius = 8
            b.contentEdgeInsets = UIEdgeInsets(top: 0, left: 12, bottom: 0, right: 12)
            b.tag = i
            b.accessibilityIdentifier = "suggestion-\(i)"
            b.addTarget(self, action: #selector(pick(_:)), for: .touchUpInside)
            stack.addArrangedSubview(b)
            if place > 0 {
                let line = UIView(frame: CGRect(x: -2.5, y: 9, width: 1, height: 16))
                line.backgroundColor = Design.muted.withAlphaComponent(0.35)
                line.isUserInteractionEnabled = false
                b.addSubview(line)
            }
        }
        scroll.contentOffset = .zero
        setNeedsLayout()
    }

    /// Which suggestion stands where: 3 words, the second chosen, gives [0, 1, 2]; the first chosen gives [1, 0, 2].
    static func order(_ count: Int, _ selected: Int) -> [Int] {
        guard count > 1, (0..<count).contains(selected) else { return Array(0..<count) }
        var others = (0..<count).filter { $0 != selected }
        others.insert(selected, at: 1)
        return others
    }

    @objc private func pick(_ b: UIButton) { onPick?(b.tag, words[b.tag]) }
    @objc private func openSettings() { onSettings?() }
    @objc private func hideKeyboard() { onHide?() }

    override func layoutSubviews() {
        super.layoutSubviews()
        gear.frame = CGRect(x: 2, y: 0, width: 44, height: bounds.height)
        title.frame = CGRect(x: 48, y: 0, width: bounds.width - 96, height: bounds.height)
        hide.frame = CGRect(x: bounds.width - 46, y: 0, width: 44, height: bounds.height)
        scroll.frame = CGRect(x: 48, y: 3, width: bounds.width - 52, height: bounds.height - 6)
        // Three words share the bar, as people know it; a longer one takes the room it needs, and the rest scroll in.
        let third = (scroll.bounds.width - 8) / CGFloat(min(max(words.count, 1), bounds.width >= 600 ? 5 : 3))
        var width: CGFloat = 0
        for case let b as UIButton in stack.arrangedSubviews {
            let w = max(third, b.intrinsicContentSize.width)
            b.constraints.filter { $0.firstAttribute == .width && $0.secondItem == nil }.forEach { b.removeConstraint($0) }
            b.widthAnchor.constraint(equalToConstant: w).isActive = true
            width += w + stack.spacing
        }
        stack.frame = CGRect(x: 0, y: 0, width: max(width - stack.spacing, 0), height: scroll.bounds.height)
        scroll.contentSize = stack.frame.size
    }
}
