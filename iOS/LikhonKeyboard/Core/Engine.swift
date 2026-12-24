// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// The Rust typing engine (likhon-ffi) in Swift clothes. The same session types on macOS and Linux. No UIKit here:
// iOS/run-core-tests.sh runs this folder against the real engine on Linux too.

import Foundation

/// What the keyboard must do after a call: text to insert now, and the word still being typed.
struct Step: Equatable {
    var used = false
    var commit = ""
    var preedit = ""
}

final class Engine {
    private let session = likhon_session_new()
    private(set) var hasDictionary = false
    private(set) var hasUserData = false

    deinit { likhon_session_free(session) }

    static var version: String { likhon_version().map { String(cString: $0) } ?? "" }

    @discardableResult func loadDictionary(_ path: String) -> Bool {
        hasDictionary = likhon_session_load_dictionary(session, path) != 0
        return hasDictionary
    }

    /// Opens the person's own words, creating the file. Without it nothing is learned.
    @discardableResult func openUserData(_ path: String) -> Bool {
        hasUserData = likhon_session_open_user_data(session, path) != 0
        return hasUserData
    }

    /// Lets go of the file, so that it can be deleted. The C interface has no call for this; opening another store
    /// closes the first, and this one is never written to disk.
    func closeUserData() {
        openUserData(":memory:")
        hasUserData = false
    }

    /// Ends the word without a trace: commit it first when it should stay.
    func apply(_ settings: KeyboardSettings) { _ = likhon_session_apply_settings(session, settings.engineJSON) }

    func setPrivate(_ on: Bool) { likhon_session_set_private(session, on ? 1 : 0) }

    func key(_ c: Unicode.Scalar) -> Step { call { likhon_session_key(session, c.value, $0, $1) } }
    func backspace() -> Step { call { likhon_session_backspace(session, $0, $1) } }
    func pick(_ row: Int) -> Step { call { likhon_session_pick(session, Int32(row), $0, $1) } }
    func reset() -> Step { call { likhon_session_reset(session, $0, $1) } }
    func cancel() -> Step { call { likhon_session_cancel(session, $0, $1) } }

    /// The suggestions after the last call.
    var rows: [String] {
        (0..<likhon_session_row_count(session)).compactMap { likhon_session_row(session, $0).map { String(cString: $0) } }
    }
    /// The one Space types.
    var selected: Int { Int(likhon_session_selected(session)) }

    private typealias Out = UnsafeMutablePointer<UnsafePointer<CChar>?>
    private func call(_ f: (Out, Out) -> Int32) -> Step {
        var commit: UnsafePointer<CChar>?
        var preedit: UnsafePointer<CChar>?
        let used = f(&commit, &preedit) != 0
        // The strings belong to the session and change with its next call: copy them now.
        return Step(used: used, commit: commit.map { String(cString: $0) } ?? "", preedit: preedit.map { String(cString: $0) } ?? "")
    }
}
