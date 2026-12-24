import SwiftUI
import UIKit
import WebKit

@main struct LikhonApp: App {
    var body: some Scene { WindowGroup { Fields().ignoresSafeArea(.keyboard) } }
}
struct Fields: UIViewRepresentable {
    func makeUIView(context: Context) -> UIView {
        let s = UIStackView(); s.axis = .vertical; s.spacing = 8; s.distribution = .fillEqually
        let t = UITextView(); t.accessibilityIdentifier = "view"; t.backgroundColor = .systemGray6; t.font = .systemFont(ofSize: 22)
        let f = UITextField(); f.accessibilityIdentifier = "field"; f.backgroundColor = .systemGray5
        let w = WKWebView(); w.loadHTMLString("<meta name=viewport content='width=device-width'><textarea aria-label=web style='width:90%;height:60px;font-size:20px'></textarea>", baseURL: nil)
        for v in [t, f, w] as [UIView] { v.heightAnchor.constraint(equalToConstant: 80).isActive = true; s.addArrangedSubview(v) }
        let o = UIView(); s.translatesAutoresizingMaskIntoConstraints = false; o.addSubview(s)
        NSLayoutConstraint.activate([s.topAnchor.constraint(equalTo: o.safeAreaLayoutGuide.topAnchor), s.leadingAnchor.constraint(equalTo: o.leadingAnchor), s.trailingAnchor.constraint(equalTo: o.trailingAnchor)])
        return o
    }
    func updateUIView(_ v: UIView, context: Context) {}
}
