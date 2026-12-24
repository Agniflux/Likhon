// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// Fields for the UI tests (launch argument -likhonTestFields). Debug builds only: it is not in the .ipa.
#if DEBUG
import SwiftUI
import WebKit

struct TestFields: UIViewRepresentable {
    func makeUIView(context: Context) -> UIView {
        let view = UITextView()
        view.accessibilityIdentifier = "view"
        let field = UITextField()
        field.accessibilityIdentifier = "field"
        let quiet = UITextField()
        quiet.accessibilityIdentifier = "quiet"
        quiet.autocorrectionType = .no
        let code = UITextField()
        code.accessibilityIdentifier = "code"
        code.textContentType = .oneTimeCode
        let email = UITextField()
        email.accessibilityIdentifier = "email"
        email.keyboardType = .emailAddress
        let number = UITextField()
        number.accessibilityIdentifier = "number"
        number.keyboardType = .decimalPad
        let web = WKWebView()
        web.loadHTMLString("<meta name=viewport content='width=device-width'><textarea aria-label=web style='width:90%;height:50px;font-size:20px'></textarea>", baseURL: nil)
        let stack = UIStackView(arrangedSubviews: [view, field, quiet, code, email, number, web])
        stack.axis = .vertical
        stack.spacing = 4
        for v in [view, field, quiet, code, email, number] as [UIView] { v.backgroundColor = .secondarySystemBackground }
        view.font = .systemFont(ofSize: 22)
        for (v, h) in [(view, 70), (field, 32), (quiet, 32), (code, 32), (email, 32), (number, 32), (web, 70)] as [(UIView, CGFloat)] {
            v.heightAnchor.constraint(equalToConstant: h).isActive = true
        }
        stack.translatesAutoresizingMaskIntoConstraints = false
        let root = UIView()
        root.addSubview(stack)
        NSLayoutConstraint.activate([
            stack.topAnchor.constraint(equalTo: root.safeAreaLayoutGuide.topAnchor),
            stack.leadingAnchor.constraint(equalTo: root.leadingAnchor, constant: 8),
            stack.trailingAnchor.constraint(equalTo: root.trailingAnchor, constant: -8),
        ])
        return root
    }
    func updateUIView(_ v: UIView, context: Context) {}
}
#endif
