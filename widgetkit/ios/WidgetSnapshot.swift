import Foundation

/// A finished widget, saved by the app and drawn by the widget extension.
/// The names match `WidgetSnapshot.kt`, `Node.kt` and `Tokens.kt`.
struct WidgetSnapshot: Decodable {
    let content: WidgetNode
    let tokens: WidgetTokens
}

enum WidgetNode: Decodable {
    case column([WidgetNode])
    case row([WidgetNode])
    case text(String, style: WidgetTextStyle)
    case image(asset: String, description: String?)
    case button(String, action: String)
    case bar(Double, description: String)
    case spacer
    /// From a newer version of the library. It is left out.
    case unknown

    private enum Key: String, CodingKey { case type, children, text, style, asset, description, action, fraction }

    init(from decoder: Decoder) throws {
        let json = try decoder.container(keyedBy: Key.self)
        switch try json.decode(String.self, forKey: .type) {
        case "column": self = .column(try json.decode([WidgetNode].self, forKey: .children))
        case "row": self = .row(try json.decode([WidgetNode].self, forKey: .children))
        case "text":
            let style = WidgetTextStyle(rawValue: try json.decode(String.self, forKey: .style)) ?? .body
            self = .text(try json.decode(String.self, forKey: .text), style: style)
        case "image":
            self = .image(asset: try json.decode(String.self, forKey: .asset),
                          description: try json.decodeIfPresent(String.self, forKey: .description))
        case "button":
            self = .button(try json.decode(String.self, forKey: .text), action: try json.decode(String.self, forKey: .action))
        case "bar":
            self = .bar(try json.decode(Double.self, forKey: .fraction), description: try json.decode(String.self, forKey: .description))
        case "spacer": self = .spacer
        default: self = .unknown
        }
    }
}

enum WidgetTextStyle: String { case title, body, label }

struct WidgetTokens: Decodable {
    struct TokenColor: Decodable { let light: UInt32; let dark: UInt32 }

    let background, text, mutedText, accent, onAccent: TokenColor
    let padding, spacing, cornerRadius, titleSize, bodySize, labelSize, imageSize: CGFloat
}

/// Where the app leaves the widget for its extension. Both need the same App Group.
struct SnapshotStore {
    let appGroup: String
    private var defaults: UserDefaults? { UserDefaults(suiteName: appGroup) }

    init(appGroup: String) { self.appGroup = appGroup }

    /// Each one has a name, such as its size. They are saved together with the time, so the extension knows how old they are.
    func save(_ snapshots: [String: String]) {
        defaults?.set(snapshots, forKey: "widgetkit.snapshots")
        defaults?.set(Date.now, forKey: "widgetkit.saved")
    }

    var saved: Date? { defaults?.object(forKey: "widgetkit.saved") as? Date }

    /// Something else the app saved with them, as it is.
    func text(_ name: String) -> String? { defaults?.dictionary(forKey: "widgetkit.snapshots")?[name] as? String }

    /// Nil until the app has run once, or when the saved text can't be read.
    func load(_ name: String) -> WidgetSnapshot? {
        guard let json = defaults?.dictionary(forKey: "widgetkit.snapshots")?[name] as? String else { return nil }
        return try? JSONDecoder().decode(WidgetSnapshot.self, from: Data(json.utf8))
    }
}
