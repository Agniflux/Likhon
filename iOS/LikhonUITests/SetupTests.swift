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
        shot("app-agreement-light")
        app.buttons["agreement-decline"].tap()
        XCTAssertFalse(app.buttons["open-settings"].exists, "declining opened the app")
        app.terminate()

        app.launchArguments = []
        app.launch()
        if app.buttons["agreement-accept"].waitForExistence(timeout: 10) { app.buttons["agreement-accept"].tap() }
        XCTAssert(app.buttons["open-settings"].waitForExistence(timeout: 10), "accepting did not open the app")
        shot("app-home-light")
        app.terminate()
        app.launch()
        XCTAssert(app.buttons["open-settings"].waitForExistence(timeout: 20), "the answer was not kept")

        XCUIDevice.shared.appearance = .dark
        sleep(1)
        shot("app-home-dark")
        XCUIDevice.shared.appearance = .light
        let credits = app.buttons["open-credits"]
        for _ in 0..<5 where !credits.isHittable { app.swipeUp() }
        credits.tap()
        for name in ["NOTICE", "NOTICES.md", "HindSiliguri-OFL.txt", "rust-crates.txt", "DICTIONARY-LICENSE.txt"] {
            XCTAssert(app.buttons[name].waitForExistence(timeout: 5) || app.staticTexts[name].exists, "no \(name)")
        }
        shot("app-credits-light")
    }
}
