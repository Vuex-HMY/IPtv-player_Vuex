import SwiftUI

/// Terms of use. `readOnly` = opened from Settings; acceptance is required on first launch.
struct TermsView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    let readOnly: Bool
    @State private var checked = false

    var body: some View {
        VStack(spacing: 0) {
            if !readOnly {
                HStack {
                    Spacer()
                    Picker("", selection: $model.appLang) {
                        ForEach(appLanguages) { lang in Text(lang.name).tag(lang.code) }
                    }
                    .pickerStyle(.menu)
                }
                .padding(.horizontal)
            }

            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(model.t("terms_title")).font(.title.bold())
                    Text(model.t("terms_intro"))
                    Divider()
                    ForEach(1...6, id: \.self) { i in
                        let raw = model.t("terms_p\(i)")
                        let parts = raw.split(separator: "|", maxSplits: 1, omittingEmptySubsequences: false)
                        VStack(alignment: .leading, spacing: 2) {
                            if parts.count == 2 {
                                Text("\(i). \(parts[0])").font(.headline)
                                Text(String(parts[1]))
                            } else {
                                Text(raw)
                            }
                        }
                    }
                    Text(model.t("project_of")).font(.footnote.weight(.medium)).foregroundStyle(.tint)
                }
                .frame(maxWidth: 720, alignment: .leading)
                .padding(20)
                .frame(maxWidth: .infinity)
            }

            Divider()
            VStack(spacing: 10) {
                if readOnly {
                    Button { dismiss() } label: { Text(model.t("close")).frame(maxWidth: .infinity) }
                        .buttonStyle(.borderedProminent)
                } else {
                    Toggle(model.t("terms_check"), isOn: $checked)
                        .toggleStyle(CheckboxStyle())
                    Button { model.acceptTerms() } label: {
                        Text(model.t("terms_accept")).frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(!checked)
                    // Closing the app from code is discouraged on iOS; "Decline" simply keeps waiting for acceptance.
                    Button { checked = false } label: {
                        Text(model.t("terms_decline")).frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                }
            }
            .controlSize(.large)
            .frame(maxWidth: 720)
            .padding(16)
        }
    }
}

struct CheckboxStyle: ToggleStyle {
    func makeBody(configuration: Configuration) -> some View {
        Button { configuration.isOn.toggle() } label: {
            HStack(alignment: .top, spacing: 10) {
                Image(systemName: configuration.isOn ? "checkmark.square.fill" : "square")
                    .font(.title3)
                    .foregroundStyle(configuration.isOn ? Color.accentColor : .secondary)
                configuration.label.multilineTextAlignment(.leading)
                Spacer(minLength: 0)
            }
        }
        .buttonStyle(.plain)
    }
}
