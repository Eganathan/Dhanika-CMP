import SwiftUI
import WidgetKit

@main
struct DhanikaWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "DhanikaWidget", provider: Provider()) { entry in
            if let snapshot = entry.snapshot {
                WidgetSnapshotView(snapshot: snapshot) { URL(string: "dhanika://\($0)")! }
            } else {
                Text("Open Dhanika once to set up this widget.")
                    .font(.footnote)
                    .padding()
                    .containerBackground(.background, for: .widget)
            }
        }
        .configurationDisplayName("Dhanika")
        .description("The widget you built in Dhanika, under Settings")
        .supportedFamilies([.systemMedium, .systemLarge]) // iOS ignores links in the small size
        .contentMarginsDisabled() // the tokens have their own padding
    }
}

private struct Entry: TimelineEntry {
    let date: Date
    let snapshot: WidgetSnapshot?
}

/// Shows what the app saved last, and asks for a reload after every change. The app also saves how the widget looks
/// when the next month starts, so a new month doesn't show the old one's numbers when the app wasn't opened.
private struct Provider: TimelineProvider {
    private let store = SnapshotStore(appGroup: "group.dev.eknath.dhanika")

    private func entries(_ context: Context) -> [Entry] {
        let size = context.family == .systemLarge ? "large" : "medium"
        let now = Entry(date: .now, snapshot: store.load(size))
        guard let saved = store.saved, let month = Calendar.current.dateInterval(of: .month, for: saved) else { return [now] }
        let next = Entry(date: max(month.end, .now), snapshot: store.load(size + "Next"))
        return month.end <= .now ? [next] : [now, next]
    }

    func placeholder(in context: Context) -> Entry { entries(context)[0] }
    func getSnapshot(in context: Context, completion: @escaping (Entry) -> Void) { completion(entries(context)[0]) }
    func getTimeline(in context: Context, completion: @escaping (Timeline<Entry>) -> Void) {
        completion(Timeline(entries: entries(context), policy: .never))
    }
}
