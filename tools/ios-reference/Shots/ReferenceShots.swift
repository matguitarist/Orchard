import XCTest

/// Walks the iOS 27 Home Screen and saves a screenshot plus SpringBoard's element tree (frames in points)
/// for each state. Structure and measurements only: nothing from these files ships in Orchard.
final class ReferenceShots: XCTestCase {
    let sb = XCUIApplication(bundleIdentifier: "com.apple.springboard")
    var out: URL { URL(fileURLWithPath: ProcessInfo.processInfo.environment["SHOTS_DIR"] ?? "/tmp/orchard-ref") }

    func save(_ name: String) {
        sleep(1)
        let png = XCUIScreen.main.screenshot().pngRepresentation
        try? FileManager.default.createDirectory(at: out, withIntermediateDirectories: true)
        try? png.write(to: out.appendingPathComponent(name + ".png"))
        try? sb.debugDescription.write(to: out.appendingPathComponent(name + ".txt"), atomically: true, encoding: .utf8)
    }

    func home() {
        XCUIDevice.shared.press(.home); sleep(1)
        XCUIDevice.shared.press(.home); sleep(1)
    }

    override func setUp() {
        continueAfterFailure = true
        sb.activate()
        home()
    }

    func icon(_ i: Int) -> XCUIElement { sb.icons.element(boundBy: i) }

    func test01Home() { save("01-home") }

    func test03IconMenu() {
        icon(3).press(forDuration: 0.8)
        save("03-icon-menu")
        home()
    }

    func test04EditMode() {
        icon(3).press(forDuration: 3.0)
        save("04-edit-mode")
        // The Edit button at the top left opens Add Widget, Customize, Edit Pages.
        let edit = sb.buttons.matching(NSPredicate(format: "label IN %@", ["Edit", "Modifier"])).firstMatch
        if edit.waitForExistence(timeout: 2) {
            edit.tap()
            save("05-edit-menu")
            let customize = sb.buttons.matching(NSPredicate(format: "label IN %@", ["Customize", "Personnaliser"])).firstMatch
            if customize.waitForExistence(timeout: 2) {
                customize.tap()
                save("06-customize")
            }
        }
        home()
    }

    func test07WidgetGallery() {
        icon(3).press(forDuration: 3.0)
        let edit = sb.buttons.matching(NSPredicate(format: "label IN %@", ["Edit", "Modifier"])).firstMatch
        if edit.waitForExistence(timeout: 2) {
            edit.tap()
            let add = sb.buttons.matching(NSPredicate(format: "label CONTAINS[c] %@ OR label CONTAINS[c] %@", "widget", "Widget")).firstMatch
            if add.waitForExistence(timeout: 2) { add.tap(); save("07-widget-gallery") }
        }
        home()
    }

    func test08Folder() {
        // Make a folder by holding one app over another in edit mode.
        icon(3).press(forDuration: 3.0)
        let a = icon(4), b = icon(5)
        if a.exists && b.exists {
            a.press(forDuration: 0.6, thenDragTo: b, withVelocity: .slow, thenHoldForDuration: 1.5)
        }
        save("08-folder-forming")
        home()
        save("09-folder-closed")
        let folder = sb.icons.matching(NSPredicate(format: "elementType == %d", XCUIElement.ElementType.icon.rawValue)).allElementsBoundByIndex
            .first { $0.label.lowercased().contains("dossier") || $0.label.lowercased().contains("folder") }
        if let folder { folder.tap(); save("10-folder-open") } else { icon(4).tap(); save("10-folder-open") }
        home()
    }

    func test10FolderOpen() {
        // The simulator's page 2 has a Utilities folder: open it, then edit mode inside it.
        let names = ["Utilitaires", "Utilities"]
        // SpringBoard labels a folder "dossier Utilitaires" (or "folder Utilities").
        let isFolder = NSPredicate(format: "label CONTAINS[c] %@ OR label CONTAINS[c] %@", names[0], names[1])
        let folder = sb.icons.matching(isFolder).firstMatch
        for _ in 0..<3 where !(folder.exists && folder.isHittable) { sb.swipeLeft(); usleep(700_000) }
        save("09-folder-closed")
        guard folder.exists else { return }
        folder.tap()
        save("10-folder-open")
        let inside = sb.icons.matching(NSCompoundPredicate(notPredicateWithSubpredicate: isFolder)).allElementsBoundByIndex
            .first { $0.isHittable && $0.frame.minY > 250 && $0.frame.minY < 700 }
        inside?.press(forDuration: 3.0)
        save("10b-folder-edit")
        home()
    }

    func test11AppLibrary() {
        for _ in 0..<6 { sb.swipeLeft(); usleep(600_000) }
        save("11-app-library")
        let search = sb.searchFields.firstMatch
        if search.waitForExistence(timeout: 2) { search.tap(); save("12-app-library-search") }
        home()
    }

    /// S-038: the moves to time, two seconds apart, while tools/ios-motion.sh records the screen.
    func test20Motion() {
        sleep(2)
        sb.swipeLeft(); sleep(2)
        sb.swipeRight(); sleep(2)
        let isFolder = NSPredicate(format: "label CONTAINS[c] %@ OR label CONTAINS[c] %@", "Utilitaires", "Utilities")
        let folder = sb.icons.matching(isFolder).firstMatch
        for _ in 0..<3 where !(folder.exists && folder.isHittable) { sb.swipeLeft(); sleep(2) }
        if folder.exists {
            folder.tap(); sleep(2)
            XCUIDevice.shared.press(.home); sleep(2)
        }
        XCUIDevice.shared.press(.home); sleep(2)
        icon(0).tap(); sleep(3)
        XCUIDevice.shared.press(.home); sleep(3)
    }

    func test13WallpaperMenu() {
        // Long-press an empty spot of the wallpaper, low on the first page.
        let w = sb.windows.firstMatch
        w.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.62)).press(forDuration: 1.2)
        save("13-wallpaper-press")
        home()
    }
}
