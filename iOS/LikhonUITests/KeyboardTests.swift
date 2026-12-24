// This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy of the MPL was
// not distributed with this file, You can obtain one at https://mozilla.org/MPL/2.0/.
// Types through the real keyboard extension, key by key, into a text view, a text field and a web page.
// iOS/build-ios.sh switches the keyboard on before these run.

import XCTest

final class KeyboardTests: XCTestCase {
    private let app = XCUIApplication()
    private var isPad: Bool { UIDevice.current.userInterfaceIdiom == .pad }

    override func setUp() {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
    }

    // MARK: Helpers

    private func shot(_ name: String) {
        let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        a.name = name
        a.lifetime = .keepAlways
        add(a)
    }

    private func key(_ id: String) -> XCUIElement { app.descendants(matching: .any)["key-" + id].firstMatch }
    private func suggestion(_ i: Int) -> XCUIElement { app.buttons["suggestion-\(i)"].firstMatch }

    /// Starts on the page of test fields with the cursor in `field` and Likhon on screen.
    @discardableResult private func open(_ field: String) -> XCUIElement {
        app.launchArguments = ["-likhonTestFields"]
        app.launch()
        let e = focus(field)
        // An earlier test may have stopped in another layout or in English.
        if field != "number" && !shows("ফোনেটিক", 0) {
            if shows("English", 0) { key("language").tap() }
            setting("layout", 0)
            setting("digits", 0)
        }
        return e
    }

    @discardableResult private func focus(_ field: String) -> XCUIElement {
        let e = field == "web" ? app.webViews.textViews.firstMatch : app.descendants(matching: .any)[field].firstMatch
        XCTAssert(e.waitForExistence(timeout: 30), "no field \(field)")
        e.tap()
        useLikhon()
        return e
    }

    /// The space bar says which layout is in use.
    private func shows(_ layout: String, _ timeout: Double = 20) -> Bool {
        let p = NSPredicate { _, _ in self.key("space").exists && self.key("space").value as? String == layout }
        return timeout == 0 ? p.evaluate(with: nil) : XCTWaiter().wait(for: [XCTNSPredicateExpectation(predicate: p, object: nil)], timeout: timeout) == .completed
    }

    /// Goes to Likhon when Apple's keyboard is up, which its own Q key tells. Never on the globe alone: on a slow
    /// simulator Likhon may be there already and only late in what the test can see, and the globe would leave it.
    private func useLikhon() {
        let end = Date().addingTimeInterval(90)
        while Date() < end {
            if key("enter").waitForExistence(timeout: 5) { return }
            let apples = app.keyboards.keys.matching(NSPredicate(format: "label ==[c] 'q' AND NOT identifier BEGINSWITH 'key-'")).firstMatch
            let next = app.buttons["Next keyboard"].firstMatch
            if apples.exists && next.exists { next.tap() }
        }
        shot("no-likhon")
        print("PROBE \(app.debugDescription)")
        XCTFail("the Likhon keyboard is not on screen")
    }

    /// Taps the keys of `text`: "I" is Shift and i.
    private func type(_ text: String) {
        for c in text {
            switch c {
            case " ": key("space").tap()
            case ".": key("stop").tap()
            default:
                if c.isUppercase { key("shift").tap() }
                key(c.lowercased()).tap()
            }
        }
    }

    private func expect(_ field: XCUIElement, _ want: String, _ what: String, line: UInt = #line) {
        let ok = XCTWaiter().wait(for: [XCTNSPredicateExpectation(predicate: NSPredicate { _, _ in (field.value as? String ?? "") == want }, object: nil)], timeout: 5) == .completed
        if !ok { shot("failed-line-\(line)") }
        XCTAssertEqual(field.value as? String ?? "", want, what, line: line)
    }

    private func setting(_ id: String, _ segment: Int) {
        key("settings").tap()
        let c = app.segmentedControls["settings-" + id]
        XCTAssert(c.waitForExistence(timeout: 20), "settings did not open")
        c.buttons.element(boundBy: segment).tap()
        app.buttons["settings-done"].tap()
        XCTAssert(c.waitForNonExistence(timeout: 20), "settings did not close")
        XCTAssert(key("space").waitForExistence(timeout: 20), "no keys after the settings")
    }

    // MARK: Typing

    func test1TypingInATextView() {
        let v = open("view")
        type("ami "); expect(v, "আমি ", "ami")
        type("bangladesh "); expect(v, "আমি বাংলাদেশ ", "bangladesh")
        type("ban"); expect(v, "আমি বাংলাদেশ বান", "the word shows while it is typed")
        key("backspace").tap(); expect(v, "আমি বাংলাদেশ বা", "backspace inside the word")
        type("ngla"); expect(v, "আমি বাংলাদেশ বাংলা", "and on")
        XCTAssert(suggestion(1).exists, "no suggestions")
        shot("suggestions")
        let word = suggestion(1).label
        suggestion(1).tap(); expect(v, "আমি বাংলাদেশ \(word) ", "a suggestion, once")
        let memory = Double(key("settings").value as? String ?? "") ?? -1
        print("MEMORY \(memory) MB with the dictionary open and suggestions shown")
        XCTAssert(memory > 0 && memory < 40, "the keyboard uses \(memory) MB")
        key("enter").tap(); type("ami."); expect(v, "আমি বাংলাদেশ \(word) \nআমি।", "Return and dari")
    }

    func test2FieldAndWebPage() {
        let f = open("field")
        type("ami bangladesh "); expect(f, "আমি বাংলাদেশ ", "text field")
        let w = focus("web")
        type("ami bangladesh "); expect(w, "আমি বাংলাদেশ ", "web page")
        type("ban"); key("backspace").tap(); type("ngla "); expect(w, "আমি বাংলাদেশ বাংলা ", "backspace in a web page")
    }

    func test3MovingTheCursorMidWord() {
        for name in ["view", "field", "web"] {
            let v = open(name)
            type("ami tumi")
            v.coordinate(withNormalizedOffset: CGVector(dx: 0.01, dy: 0.25)).tap()
            sleep(1)
            shot("after-tap-\(name)")
            expect(v, "আমি তুমি", "\(name): a tap elsewhere neither loses nor doubles the word")
            type("ar ")
            let after = v.value as? String ?? ""
            print("PROBE \(name) after tap and typing: [\(after)]")
            // iOS chooses the edge of a word near the tap. Wherever that is, the old word stays whole and at the end.
            XCTAssert(after.hasSuffix("তুমি") && after.count > "আমি তুমি".count, "\(name): typed in the wrong place: \(after)")
        }
    }

    func test4SpaceBarSlide() {
        let v = open("view")
        type("ami tumi")
        let s = key("space")
        let from = s.coordinate(withNormalizedOffset: CGVector(dx: 0.7, dy: 0.5))
        from.press(forDuration: 0.05, thenDragTo: from.withOffset(CGVector(dx: -60, dy: 0)), withVelocity: .slow, thenHoldForDuration: 0.1)
        expect(v, "আমি তুমি", "sliding types nothing")
        type("x")
        _ = XCTWaiter().wait(for: [XCTNSPredicateExpectation(predicate: NSPredicate { _, _ in (v.value as? String ?? "") != "আমি তুমি" }, object: nil)], timeout: 10)
        let t = v.value as? String ?? ""
        shot("slide")
        XCTAssertNotEqual(t, "আমি তুমি", "the letter after the slide was lost")
        print("PROBE slide: [\(t)]")
        XCTAssertFalse(t.hasPrefix("আমি তুমি"), "the cursor did not move: \(t)")
    }

    func test5PrivateFields() {
        // Not a word in the dictionary, so it can only be suggested if it was learned.
        let odd = "jhajhijhu"
        open("quiet")
        type(odd)
        XCTAssertFalse(suggestion(0).exists, "suggestions in a field without correction")
        type(" ")
        let v = focus("code")
        type(odd); XCTAssertFalse(suggestion(0).exists, "suggestions in a one-time code field")
        type(" ")
        _ = v
        let n = focus("view")
        type("jhajhijh")
        let word = (0..<5).compactMap { suggestion($0).exists ? suggestion($0).label : nil }
        XCTAssertFalse(word.contains("ঝাঝিঝু"), "a private field taught \(word)")
        type("u "); expect(n, "ঝাঝিঝু ", "typed")
        type("jhajhijh")
        XCTAssert((0..<5).contains { suggestion($0).exists && suggestion($0).label == "ঝাঝিঝু" }, "an ordinary field did not teach it")
    }

    func test6LayoutsDigitsSymbolsAndEnglish() {
        let v = open("view")
        setting("layout", 1)
        type("ami "); expect(v, "আমি ", "Probhat a, m, i")
        shot("probhat")
        setting("layout", 2)
        type("hmd "); expect(v, "আমি আমি ", "Jatiya h, m, d")
        shot("jatiya")
        setting("layout", 0)
        setting("digits", 1)
        key("page").tap()
        key("more").tap(); XCTAssert(key("√").exists, "the second symbol page"); key("more").tap()
        key("1").tap(); key("2").tap(); expect(v, "আমি আমি ১২", "Bangla digits")
        key("page").tap()
        setting("digits", 0)
        key("page").tap(); key("3").tap(); key("page").tap(); expect(v, "আমি আমি ১২3", "Latin digits")
        key("language").tap()
        type("ok "); expect(v, "আমি আমি ১২3ok ", "English")
        // A long press types the sign shown in the key's corner.
        key("a").press(forDuration: 0.9); expect(v, "আমি আমি ১২3ok @", "long press")
        key("language").tap()
        key("settings").tap(); shot("settings"); app.buttons["settings-done"].tap()
    }

    /// The standard English layout: what is typed is what appears, with a capital letter at the start of a sentence.
    func testEnglishQwerty() {
        let v = open("view")
        key("language").tap()
        XCTAssert(shows("English"))
        for row in ["qwertyuiop", "asdfghjkl", "zxcvbnm"] { for c in row { XCTAssert(key(String(c)).exists, "no \(c)") } }
        shot("english")
        type("hello world"); expect(v, "Hello world", "letters as typed, nothing converted")
        XCTAssertFalse(suggestion(0).exists, "Bangla suggestions in English")
        type(". ok "); expect(v, "Hello world. Ok ", "a capital after a full stop")
        key("language").tap()
        type("ami "); expect(v, "Hello world. Ok আমি ", "and back to Bangla")
    }

    /// Holds the language key and slides to choice `i` (Phonetic, Probhat, Jatiya, English); nil lets go at once.
    private func holdLanguage(_ i: Int?) {
        let f = key("language").frame, cell = min(84, (app.frame.width - 12) / 4)
        let from = key("language").coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        guard let i = i else { return from.press(forDuration: 1) }
        let x = min(max(f.midX - cell / 2 - 2, 4), app.frame.width - 4 * cell - 8) + 2 + cell * (CGFloat(i) + 0.5)
        from.press(forDuration: 1, thenDragTo: from.withOffset(CGVector(dx: x - f.midX, dy: -40)), withVelocity: .slow, thenHoldForDuration: 0.3)
    }

    /// The cursor goes from field to field: the keyboard must survive every change (iOS sends some of them half-empty).
    func testChangingFields() {
        open("view")
        for round in 0..<3 {
            for name in ["quiet", "code", "field", "email", "web", "view"] {
                (name == "web" ? app.webViews.textViews.firstMatch : app.descendants(matching: .any)[name].firstMatch).tap()
                XCTAssert(key("space").waitForExistence(timeout: 15), "round \(round): no keyboard in \(name)")
            }
        }
    }

    func testHoldLanguageKeyForLayouts() {
        let v = open("view")
        holdLanguage(1); XCTAssert(shows("প্রভাত"), "Probhat")
        type("ami "); expect(v, "আমি ", "Probhat a, m, i")
        holdLanguage(nil); XCTAssert(shows("প্রভাত", 0), "letting go without moving changed the layout")
        holdLanguage(2); XCTAssert(shows("জাতীয়"), "Jatiya")
        type("hmd "); expect(v, "আমি আমি ", "Jatiya h, m, d")
        holdLanguage(3); XCTAssert(shows("English"), "English")
        type("ok "); expect(v, "আমি আমি ok ", "English")
        key("language").tap(); XCTAssert(shows("জাতীয়"), "a tap goes back to the last Bangla layout")
        holdLanguage(0); XCTAssert(shows("ফোনেটিক"), "Phonetic")
        type("ami "); expect(v, "আমি আমি ok আমি ", "Phonetic")
    }

    /// A number field gets the number pad, Latin digits and all.
    func testNumberPad() {
        let v = open("number")
        for k in ["1", "0", ".", "5"] { key(k).tap() }
        shot("numbers")
        XCTAssertFalse(key("space").exists, "the letters' last row on the number pad")
        expect(v, "10.5", "digits")
        key("backspace").tap(); expect(v, "10.", "backspace")
        // Only where iOS has no globe of its own (this iPad; not an iPhone without a home button).
        XCTAssertEqual(key("language").exists, isPad)
        XCTAssertEqual(key("settings").exists, isPad)
        if isPad {
            key("language").tap(); XCTAssert(key("space").waitForExistence(timeout: 20), "the letters")
            key("page").tap(); XCTAssert(key("space").waitForNonExistence(timeout: 20), "back to the number pad")
        }
    }

    func test7BackspaceHeld() {
        let v = open("view")
        type("ami tumi ")
        key("backspace").press(forDuration: 3)
        expect(v, "", "held backspace clears the text")
        type("ami "); expect(v, "আমি ", "and typing goes on")
        if !isPad {
            app.buttons["strip-hide"].tap()
            XCTAssert(key("space").waitForNonExistence(timeout: 10), "the keyboard did not hide")
        }
    }

    // MARK: Looks

    /// Runs twice: build-ios.sh switches the simulator to dark for the second time.
    func test8Screenshots() {
        let look = UIScreen.main.traitCollection.userInterfaceStyle == .dark ? "dark" : "light"
        open("view")
        shot("phonetic-\(look)")
        key("page").tap(); XCTAssert(key("more").waitForExistence(timeout: 20)); shot("symbols-\(look)")
        key("more").tap(); XCTAssert(key("√").waitForExistence(timeout: 20)); shot("symbols-more-\(look)")
        key("page").tap(); XCTAssert(key("q").waitForExistence(timeout: 20))
        setting("layout", 1); XCTAssert(shows("প্রভাত")); shot("probhat-\(look)")
        setting("layout", 0); XCTAssert(shows("ফোনেটিক"))
        type("ami bangla"); shot("suggestions-\(look)")
        type("y")
        shot("typing-\(look)-upright")
        XCUIDevice.shared.orientation = .landscapeLeft
        sleep(2)
        XCTAssert(key("space").waitForExistence(timeout: 10))
        shot("typing-\(look)-sideways")
        XCUIDevice.shared.orientation = .portrait
        sleep(2)
        key("settings").tap(); shot("settings-\(look)"); app.buttons["settings-done"].tap()
    }

    /// The small floating keyboard of an iPad: the phone layout, although the device is an iPad.
    func testFloatingKeyboard() throws {
        try XCTSkipUnless(isPad, "iPad only")
        let v = open("view")
        let wide = app.otherElements["keys"].firstMatch.frame.width
        app.otherElements["keys"].firstMatch.pinch(withScale: 0.3, velocity: -2)
        sleep(3)
        shot("floating")
        if !app.otherElements["keys"].firstMatch.exists {
            print("PROBE floating: no keyboard after the pinch")
            v.tap(); sleep(3); shot("floating-after-tap")
            if !app.otherElements["keys"].firstMatch.exists { print("PROBE \(app.debugDescription)"); return XCTFail("no keyboard after the pinch") }
        }
        let width = app.otherElements["keys"].firstMatch.frame.width
        print("PROBE floating: \(wide) -> \(width)")
        try XCTSkipUnless(width < 500, "the simulator did not float the keyboard (width \(width)); not tested")
        XCTAssertFalse(key("hide").exists, "the wide layout on a narrow keyboard")
        type("ami bangladesh "); expect(v, "আমি বাংলাদেশ ", "typing on the floating keyboard")
        shot("floating-typed")
        app.otherElements["keys"].firstMatch.pinch(withScale: 3, velocity: 2)
    }

    /// Every key on screen is inside the screen and big enough to hit.
    func test9KeysFit() {
        open("view")
        // Upright a second time too: a wrong height shows after turning back.
        for o in [UIDeviceOrientation.portrait, .landscapeLeft, .portrait] {
            XCUIDevice.shared.orientation = o
            sleep(2)
            let screen = app.frame
            let bottom = screen.maxY - key("space").frame.maxY
            print("PROBE \(o.rawValue) room below the keys: \(bottom)")
            XCTAssert(bottom >= 20 && bottom < 120, "\(bottom) points below the keys: in the gesture bar, or too tall")
            for id in ["q", "p", "shift", "backspace", "space", "page"] + (isPad ? ["hide"] : ["enter"]) {
                let f = key(id).frame
                print("PROBE \(o.rawValue) \(id) \(f)")
                XCTAssert(screen.contains(f), "\(id) \(f) is outside \(screen)")
                XCTAssert(f.width >= 24 && f.height >= 30, "\(id) is too small: \(f)")
            }
        }
    }
}
