// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// The setup app: the agreement first, then how to switch the keyboard on, a place to try it, and the credits.

import SwiftUI

@main
struct LikhonApp: App {
    var body: some Scene {
        WindowGroup {
            #if DEBUG
            if ProcessInfo.processInfo.arguments.contains("-likhonTestFields") { TestFields() } else { Root() }
            #else
            Root()
            #endif
        }
    }
}

enum Agreement {
    /// The date of the current agreement, as on the other systems (Mac/Sources/Agreement.swift).
    static let date = "2026-11-21"
    static let key = "agreementAccepted"
    static var text: String { Document.unwrapped(Document.read("eula." + (Text.isBangla ? "bn" : "en"), "txt")) }
}

struct Root: View {
    @AppStorage(Agreement.key) private var accepted = ""
    var body: some View {
        Group { if accepted == Agreement.date { Home() } else { AgreementView { accepted = Agreement.date } } }
            .tint(Color(Design.accent))
            .foregroundColor(Color(Design.ink))
            .font(.likhon(16))
    }
}

extension Font {
    /// Grows with the text size chosen in iOS.
    static func likhon(_ size: CGFloat, semibold: Bool = false) -> Font {
        .custom(semibold ? "HindSiliguri-SemiBold" : "HindSiliguri-Regular", size: size)
    }
}

struct AgreementView: View {
    let accept: () -> Void
    @State private var declined = false

    var body: some View {
        VStack(spacing: 0) {
            VStack(alignment: .leading, spacing: 4) {
                SwiftUI.Text(Text["agreement.title"]).font(.likhon(21, semibold: true)).accessibilityAddTraits(.isHeader)
                SwiftUI.Text(Text[declined ? "agreement.declined" : "agreement.intro"]).foregroundColor(Color(Design.muted))
                    .accessibilityIdentifier("agreement-note")
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding()
            TextPage(text: Agreement.text)
            HStack(spacing: 12) {
                Button(Text["agreement.decline"]) { declined = true }
                    .buttonStyle(Wide(primary: false)).accessibilityIdentifier("agreement-decline")
                Button(Text["agreement.accept"], action: accept)
                    .buttonStyle(Wide(primary: true)).accessibilityIdentifier("agreement-accept")
            }
            .padding()
        }
        .frame(maxWidth: 720)
        .frame(maxWidth: .infinity)
        .background(Color(Design.surface).ignoresSafeArea())
    }
}

struct Wide: ButtonStyle {
    let primary: Bool
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.likhon(16, semibold: true))
            .foregroundColor(Color(primary ? Design.on : Design.accent))
            .frame(maxWidth: .infinity, minHeight: 48)
            .background(Color(primary ? Design.accent : Design.sel).opacity(configuration.isPressed ? 0.8 : 1))
            .clipShape(RoundedRectangle(cornerRadius: 8))
    }
}

struct Card<Content: View>: View {
    let title: String
    let icon: String
    @ViewBuilder let content: Content
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 8) {
                Image(icon).accessibilityHidden(true)
                SwiftUI.Text(title).font(.likhon(18, semibold: true)).accessibilityAddTraits(.isHeader)
            }
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(Color(Design.surface))
        .clipShape(RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Color(Design.line)))
    }
}

struct Home: View {
    @Environment(\.openURL) private var openURL
    @State private var sample = ""

    private func step(_ n: Int) -> some View {
        HStack(alignment: .firstTextBaseline, spacing: 10) {
            SwiftUI.Text(Text.isBangla ? ["১", "২", "৩"][n - 1] : "\(n)").font(.likhon(14, semibold: true)).foregroundColor(Color(Design.accent))
                .frame(width: 26, height: 26).background(Color(Design.sel)).clipShape(Circle())
            SwiftUI.Text(Text["on.\(n)"])
        }
    }

    private func fact(_ icon: String, _ id: String) -> some View {
        HStack(alignment: .top, spacing: 10) {
            Image(icon).accessibilityHidden(true)
            SwiftUI.Text(Text[id])
        }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    SwiftUI.Text(Text["tagline"]).foregroundColor(Color(Design.muted))
                    Card(title: Text["on.title"], icon: "keyboard") {
                        ForEach(1..<4) { step($0) }
                        Button(Text["on.button"]) { if let u = URL(string: UIApplication.openSettingsURLString) { openURL(u) } }
                            .buttonStyle(Wide(primary: true)).accessibilityIdentifier("open-settings")
                        SwiftUI.Text(Text["on.else"]).font(.likhon(14)).foregroundColor(Color(Design.muted))
                    }
                    Card(title: Text["try.title"], icon: "text-cursor-input") {
                        TextField(Text["try.hint"], text: $sample, axis: .vertical)
                            .font(.likhon(18)).lineLimit(3...6).padding(12)
                            .background(Color(Design.surface2)).clipShape(RoundedRectangle(cornerRadius: 8))
                            .accessibilityIdentifier("try-field")
                    }
                    Card(title: Text["know.title"], icon: "info") {
                        fact("languages", "know.english")
                        fact("languages", "know.layouts")
                        fact("list-checks", "know.settings")
                        fact("shield-check", "know.private")
                        fact("circle-check", "know.password")
                        fact("keyboard", "know.hardware")
                    }
                    Card(title: Text["about.title"], icon: "scroll-text") {
                        HStack {
                            SwiftUI.Text(Text["about.version"])
                            Spacer()
                            SwiftUI.Text(Document.version).foregroundColor(Color(Design.muted))
                        }
                        SwiftUI.Text(Text["about.test"]).font(.likhon(14)).foregroundColor(Color(Design.muted))
                        NavigationLink(Text["about.agreement"]) {
                            TextPage(text: Agreement.text).navigationTitle(Text["about.agreement"])
                        }.accessibilityIdentifier("open-agreement")
                        NavigationLink(Text["about.credits"]) { Credits() }.accessibilityIdentifier("open-credits")
                    }
                }
                .frame(maxWidth: 720)
                .padding()
                .frame(maxWidth: .infinity)
            }
            .scrollDismissesKeyboard(.interactively)
            .background(Color(Design.bg).ignoresSafeArea())
            .navigationTitle(Text["name"])
        }
    }
}

/// Every notice that ships with the app, unchanged.
struct Credits: View {
    var body: some View {
        List(Document.notices, id: \.self) { url in
            NavigationLink(url.lastPathComponent) {
                TextPage(text: Document.read(url)).navigationTitle(url.lastPathComponent).navigationBarTitleDisplayMode(.inline)
            }
        }
        .navigationTitle(Text["about.credits"])
    }
}

enum Document {
    static var version: String { Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "" }

    static var notices: [URL] {
        let own = [("NOTICE", nil), ("NOTICES", "md"), ("SOURCE-OFFER", "txt")].compactMap { Bundle.main.url(forResource: $0.0, withExtension: $0.1) }
        let folder = Bundle.main.url(forResource: "Licenses", withExtension: nil)
        let more = folder.flatMap { try? FileManager.default.contentsOfDirectory(at: $0, includingPropertiesForKeys: nil) } ?? []
        return own + more.sorted { $0.lastPathComponent < $1.lastPathComponent }
    }

    static func read(_ name: String, _ ext: String) -> String { Bundle.main.url(forResource: name, withExtension: ext).map(read) ?? "" }
    static func read(_ url: URL) -> String {
        ((try? String(contentsOf: url, encoding: .utf8)) ?? "").replacingOccurrences(of: "\u{FEFF}", with: "").replacingOccurrences(of: "\r\n", with: "\n")
    }

    /// The agreement's file breaks its lines for a wide window. Here every paragraph and list item is one line, which the
    /// screen breaks where it must. No word changes. The first paragraph (title, version, date) keeps its lines.
    static func unwrapped(_ text: String) -> String {
        text.components(separatedBy: "\n\n").enumerated().map { i, paragraph in
            i == 0 ? paragraph : paragraph.components(separatedBy: "\n").reduce(into: "") { all, line in
                if all.isEmpty { all = line } else { all += line.hasPrefix("- ") ? "\n" + line : " " + line.trimmingCharacters(in: .whitespaces) }
            }
        }.joined(separator: "\n\n")
    }
}

/// A long text. A text view, because the licence list is far too long for one SwiftUI label.
struct TextPage: UIViewRepresentable {
    let text: String
    func makeUIView(context: Context) -> UITextView {
        let v = UITextView()
        v.isEditable = false
        v.backgroundColor = Design.surface
        v.textColor = Design.ink
        v.font = UIFontMetrics.default.scaledFont(for: .likhon(15))
        v.adjustsFontForContentSizeCategory = true
        v.textContainerInset = UIEdgeInsets(top: 12, left: 12, bottom: 12, right: 12)
        v.accessibilityIdentifier = "text-page"
        v.text = text
        return v
    }
    func updateUIView(_ v: UITextView, context: Context) { if v.text != text { v.text = text } }
}
