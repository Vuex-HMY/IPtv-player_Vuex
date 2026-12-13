import SwiftUI

/// 5 sayfalık kısa kullanım kılavuzu.
struct GuideView: View {
    @EnvironmentObject var model: AppModel
    let onFinish: () -> Void
    @State private var page = 0

    private let icons = ["tv", "link", "magnifyingglass", "captions.bubble", "slider.horizontal.3"]

    var body: some View {
        VStack {
            HStack {
                Text(model.t("guide_title")).font(.headline)
                Spacer()
                if page < icons.count - 1 {
                    Button(model.t("guide_skip"), action: onFinish)
                }
            }
            .padding()

            TabView(selection: $page) {
                ForEach(0..<icons.count, id: \.self) { i in
                    VStack(spacing: 20) {
                        Image(systemName: icons[i])
                            .font(.system(size: 80))
                            .foregroundStyle(.tint)
                        Text(model.t("guide_\(i + 1)_title"))
                            .font(.title.bold())
                            .multilineTextAlignment(.center)
                        Text(model.t("guide_\(i + 1)_body"))
                            .font(.title3)
                            .foregroundStyle(.secondary)
                            .multilineTextAlignment(.center)
                            .frame(maxWidth: 560)
                    }
                    .padding(32)
                    .tag(i)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .always))

            Button {
                if page == icons.count - 1 { onFinish() } else { withAnimation { page += 1 } }
            } label: {
                Text(model.t(page == icons.count - 1 ? "guide_start" : "guide_next"))
                    .frame(maxWidth: 400)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(.large)
            .padding(.bottom, 24)
        }
    }
}
