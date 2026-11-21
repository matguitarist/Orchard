import SwiftUI

// Only here because a UI test bundle needs a host app. The tests drive SpringBoard.
@main struct HostApp: App {
    var body: some Scene { WindowGroup { Text("Orchard reference") } }
}
