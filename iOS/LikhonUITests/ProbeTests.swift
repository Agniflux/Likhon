import XCTest

final class ProbeTests: XCTestCase {
    let app = XCUIApplication()
    func shot(_ n: String) { let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot()); a.name = n; a.lifetime = .keepAlways; add(a) }
    func p(_ n: String) { app.buttons["p-" + n].firstMatch.tap(); usleep(700_000) }
    func dump(_ t: String) {
        let l = app.descendants(matching: .any)["probe-log"].firstMatch
        print("PROBE ===== \(t)"); for s in l.label.split(separator: "\n") { print("PROBE \(s)") }
        p("clear")
    }
    func testProbe() {
        app.launch()
        let v = app.textViews["view"]; XCTAssert(v.waitForExistence(timeout: 30)); v.tap(); sleep(3); shot("first")
        for i in 0..<4 where !app.buttons["p-mark"].exists {
            print("PROBE switch \(i)")
            let n = app.buttons["Next keyboard"]; if n.exists { n.tap() }; sleep(3); shot("switch\(i)")
        }
        if !app.buttons["p-mark"].exists { print("PROBE tree"); app.debugDescription.split(separator: "\n").forEach { print("PROBE \($0)") }; XCTFail("no keyboard"); return }
        p("mem"); dump("memory"); dump("geometry")
        let web = app.webViews.textViews.firstMatch
        for (n, e) in [("view", v), ("field", app.textFields["field"]), ("web", web)] {
            e.tap(); sleep(2); p("clear")
            p("mark"); dump(n + " mark"); p("insert"); dump(n + " insert over mark"); print("PROBE value [\(e.value ?? "")]")
            p("mark"); p("unmark"); dump(n + " mark, unmark"); print("PROBE value [\(e.value ?? "")]")
            p("mark"); p("markempty"); dump(n + " mark, empty"); print("PROBE value [\(e.value ?? "")]")
            p("mark"); p("left"); dump(n + " mark, left"); print("PROBE value [\(e.value ?? "")]")
            p("mark"); e.coordinate(withNormalizedOffset: CGVector(dx: 0.01, dy: 0.3)).tap(); sleep(1); dump(n + " mark, tap at start"); print("PROBE value [\(e.value ?? "")]")
            shot(n)
        }
    }
}
