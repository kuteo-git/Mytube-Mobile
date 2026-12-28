// Renders an SF Symbol the way the Android tab bar's glyphs were made: by
// AppKit at 192pt, white on nothing, cropped to its ink, as a PNG.
//
//   swift tools/tab-glyph.swift <symbol> <out.png>
//
// See TabGlyph.android.kt for why the marks are pictures, and for the licence.
import AppKit

let args = CommandLine.arguments
guard args.count == 3 else {
    FileHandle.standardError.write("usage: tab-glyph.swift <symbol> <out.png>\n".data(using: .utf8)!)
    exit(2)
}
let config = NSImage.SymbolConfiguration(pointSize: 192, weight: .regular)
guard let symbol = NSImage(systemSymbolName: args[1], accessibilityDescription: nil)?.withSymbolConfiguration(config) else {
    FileHandle.standardError.write("no symbol named \(args[1])\n".data(using: .utf8)!)
    exit(1)
}
let size = symbol.size
let rep = NSBitmapImageRep(
    bitmapDataPlanes: nil, pixelsWide: Int(size.width.rounded(.up)), pixelsHigh: Int(size.height.rounded(.up)),
    bitsPerSample: 8, samplesPerPixel: 4, hasAlpha: true, isPlanar: false,
    colorSpaceName: .deviceRGB, bytesPerRow: 0, bitsPerPixel: 0)!
rep.size = size
NSGraphicsContext.saveGraphicsState()
NSGraphicsContext.current = NSGraphicsContext(bitmapImageRep: rep)
let whole = NSRect(origin: .zero, size: size)
symbol.draw(in: whole)
// White afterwards: a palette would paint the mark cut out of a filled symbol too.
NSColor.white.set()
whole.fill(using: .sourceAtop)
NSGraphicsContext.restoreGraphicsState()
try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: args[2]))
