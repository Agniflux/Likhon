// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// A few lines instead of XCTest, so the tests run wherever swiftc does.

import Foundation

var failures = 0
var checks = 0

func expect<T: Equatable>(_ got: T, _ want: T, _ what: String, line: UInt = #line) {
    checks += 1
    if got != want { failures += 1; print("FAILED line \(line): \(what)\n  got  \(got)\n  want \(want)") }
}

func test(_ name: String, _ body: () -> Void) {
    let before = failures
    body()
    print(failures == before ? "ok      \(name)" : "FAILED  \(name)")
}
