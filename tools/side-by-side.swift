// Lays two screenshots side by side at the same width, for comparing Orchard with the iOS reference.
// Usage: swift tools/side-by-side.swift left.png right.png out.png [width]
import AppKit

let args = CommandLine.arguments
guard args.count >= 4 else { print("usage: side-by-side left right out [width]"); exit(2) }
let width = args.count > 4 ? CGFloat(Double(args[4]) ?? 540) : 540
let images = [args[1], args[2]].map { NSImage(contentsOfFile: $0)! }
let reps = images.map { $0.representations.first! }
let heights = reps.map { CGFloat($0.pixelsHigh) * width / CGFloat($0.pixelsWide) }
let size = NSSize(width: width * 2 + 12, height: heights.max()!)
let rep = NSBitmapImageRep(bitmapDataPlanes: nil, pixelsWide: Int(size.width), pixelsHigh: Int(size.height), bitsPerSample: 8,
                           samplesPerPixel: 4, hasAlpha: true, isPlanar: false, colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
NSGraphicsContext.saveGraphicsState()
NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
NSColor.black.setFill(); NSRect(origin: .zero, size: size).fill()
for (i, image) in images.enumerated() {
    image.draw(in: NSRect(x: CGFloat(i) * (width + 12), y: size.height - heights[i], width: width, height: heights[i]))
}
NSGraphicsContext.restoreGraphicsState()
try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: args[3]))
