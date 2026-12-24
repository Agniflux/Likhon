import Foundation
let src = CommandLine.arguments[1]
layoutTests(src)
typistTests(src)
print("\(checks) checks, \(failures) failed")
exit(failures == 0 ? 0 : 1)
