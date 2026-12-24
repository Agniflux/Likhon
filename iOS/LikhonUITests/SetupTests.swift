// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// The setup app: the agreement comes first, and every notice can be read.

import XCTest

final class SetupTests: XCTestCase {
    private let app = XCUIApplication()

    private func shot(_ name: String) {
        let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        a.name = name
        a.lifetime = .keepAlways
        add(a)
    }

    func testAgreementHomeAndCredits() {
        continueAfterFailure = false
        // Launch arguments override the stored answer, so this starts like a first run each time.
        app.launchArguments = ["-agreementAccepted", "no"]
        app.launch()
        XCTAssert(app.buttons["agreement-accept"].waitForExistence(timeout: 30))
        XCTAssertFalse(app.buttons["open-settings"].exists, "the app opened before the agreement")
        XCTAssert((app.textViews["text-page"].value as? String ?? "").contains("Agniflux Enterprise"), "no agreement text")
        app.buttons["agreement-decline"].tap()
        XCTAssertFalse(app.buttons["open-settings"].exists, "declining opened the app")
        app.terminate()

        app.launchArguments = []
        app.launch()
        if app.buttons["agreement-accept"].waitForExistence(timeout: 10) { app.buttons["agreement-accept"].tap() }
        XCTAssert(app.buttons["open-settings"].waitForExistence(timeout: 10), "accepting did not open the app")
        app.terminate()
        app.launch()
        XCTAssert(app.buttons["open-settings"].waitForExistence(timeout: 20), "the answer was not kept")

        let credits = app.buttons["open-credits"]
        for _ in 0..<5 where !credits.isHittable { app.swipeUp() }
        credits.tap()
        XCTAssert(app.staticTexts["NOTICE"].waitForExistence(timeout: 10) || app.buttons["NOTICE"].exists, "no credits page")
        shot("app-credits")
        for name in ["NOTICE", "NOTICES.md", "DICTIONARY-LICENSE.txt", "HindSiliguri-OFL.txt", "rust-crates.txt"] {
            for _ in 0..<3 where !(app.buttons[name].exists || app.staticTexts[name].exists) { app.swipeUp() }
            XCTAssert(app.buttons[name].exists || app.staticTexts[name].exists, "no \(name)")
        }
    }

    /// Run a second time by build-ios.sh with the simulator in dark.
    func testLooks() {
        let look = UIScreen.main.traitCollection.userInterfaceStyle == .dark ? "dark" : "light"
        app.launchArguments = ["-agreementAccepted", "no"]
        app.launch()
        XCTAssert(app.buttons["agreement-accept"].waitForExistence(timeout: 30))
        shot("app-agreement-\(look)")
        app.terminate()
        app.launchArguments = []
        app.launch()
        if app.buttons["agreement-accept"].waitForExistence(timeout: 10) { app.buttons["agreement-accept"].tap() }
        XCTAssert(app.buttons["open-settings"].waitForExistence(timeout: 30))
        shot("app-home-\(look)")
    }
}
