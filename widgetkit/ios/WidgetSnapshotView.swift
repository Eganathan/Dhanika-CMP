import SwiftUI
import WidgetKit

/// Draws a snapshot as a whole widget.
/// - Parameter link: the app link that a button's action opens.
struct WidgetSnapshotView: View {
    let snapshot: WidgetSnapshot
    let link: (_ action: String) -> URL

    @Environment(\.colorScheme) private var scheme
    private var tokens: WidgetTokens { snapshot.tokens }

    var body: some View {
        draw(snapshot.content)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
            .padding(tokens.padding)
            .containerBackground(color(tokens.background), for: .widget)
    }

    // AnyView because nodes nest to any depth, which a plain `some View` can't describe.
    private func draw(_ node: WidgetNode) -> AnyView {
        switch node {
        case .column(let children):
            AnyView(VStack(alignment: .leading, spacing: tokens.spacing) { each(children) })
        case .row(let children):
            AnyView(HStack(spacing: tokens.spacing) { each(children) })
        case .text(let text, let style):
            AnyView(Text(text).font(font(style)).foregroundStyle(color(style == .label ? tokens.mutedText : tokens.text)).lineLimit(1))
        case .image(let asset, let description):
            AnyView(Image(asset).resizable().scaledToFit().frame(width: tokens.imageSize, height: tokens.imageSize)
                .accessibilityLabel(description ?? "").accessibilityHidden(description == nil))
        case .button(let text, let action):
            AnyView(Link(destination: link(action)) {
                Text(text)
                    .font(.system(size: tokens.bodySize, weight: .medium))
                    .foregroundStyle(color(tokens.onAccent))
                    .lineLimit(1)
                    .padding(.horizontal, tokens.padding)
                    .frame(minHeight: 44)
                    .background(color(tokens.accent), in: Capsule())
            })
        case .bar(let fraction, let description):
            AnyView(Capsule().fill(color(tokens.mutedText).opacity(0.3)).frame(height: 8)
                .overlay { GeometryReader { area in Capsule().fill(color(tokens.accent)).frame(width: area.size.width * fraction) } }
                .accessibilityElement().accessibilityLabel(description))
        case .spacer: AnyView(Spacer(minLength: 0))
        case .unknown: AnyView(EmptyView())
        }
    }

    private func each(_ nodes: [WidgetNode]) -> some View {
        ForEach(Array(nodes.enumerated()), id: \.offset) { draw($0.element) }
    }

    private func font(_ style: WidgetTextStyle) -> Font {
        switch style {
        case .title: .system(size: tokens.titleSize, weight: .bold)
        case .body: .system(size: tokens.bodySize)
        case .label: .system(size: tokens.labelSize)
        }
    }

    private func color(_ token: WidgetTokens.TokenColor) -> Color {
        let argb = scheme == .dark ? token.dark : token.light
        func part(_ shift: UInt32) -> Double { Double((argb >> shift) & 0xFF) / 255 }
        return Color(.sRGB, red: part(16), green: part(8), blue: part(0), opacity: part(24))
    }
}
