import SwiftUI

struct RootView: View {
    @EnvironmentObject var model: AppModel
    @State private var editingPlaylist = false
    @State private var switching = false

    var body: some View {
        Group {
            if !model.termsAccepted {
                TermsView(readOnly: false)
            } else if !model.guideSeen {
                GuideView(onFinish: { model.markGuideSeen() })
            } else {
                switch model.state {
                case .ready(let library):
                    HomeView(library: library)
                case .needUrl:
                    SetupView()
                case .loading:
                    LoadingView()
                case .error(let message):
                    ErrorView(
                        message: message,
                        onEdit: { editingPlaylist = true },
                        onSwitch: model.playlists.count > 1 ? { switching = true } : nil
                    )
                }
            }
        }
        .sheet(isPresented: $editingPlaylist) {
            if let p = model.activePlaylist {
                PlaylistEditor(playlist: p) { name, url in
                    model.updatePlaylist(id: p.id, name: name, url: url, forceReload: true)
                }
                .environmentObject(model)
            }
        }
        .confirmationDialog(model.t("switch_playlist"), isPresented: $switching, titleVisibility: .visible) {
            ForEach(model.playlists) { p in
                Button(p.name) { model.selectPlaylist(p.id) }
            }
        }
        .alert(
            model.message ?? "",
            isPresented: Binding(
                get: { model.message != nil },
                set: { if !$0 { model.message = nil } }
            )
        ) {
            Button(model.t("done"), role: .cancel) { model.message = nil }
        }
    }
}

func isHttpUrl(_ s: String) -> Bool {
    let lower = s.lowercased()
    return lower.hasPrefix("http://") || lower.hasPrefix("https://")
}

/// Screen for adding the first playlist.
struct SetupView: View {
    @EnvironmentObject var model: AppModel
    @State private var name = ""
    @State private var url = ""
    @State private var schemeError = false
    @FocusState private var urlFocused: Bool

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Image(systemName: "tv")
                    .font(.system(size: 64))
                    .foregroundStyle(.tint)
                Text("Vuex IPTV Player").font(.largeTitle.bold())
                Text(model.t("setup_subtitle"))
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)

                TextField(model.t("playlist_name"), text: $name)
                    .textFieldStyle(.roundedBorder)
                    .padding(.top, 8)
                TextField(model.t("m3u_link"), text: $url, prompt: Text("http://..."))
                    .textFieldStyle(.roundedBorder)
                    .keyboardType(.URL)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .submitLabel(.done)
                    .onSubmit(submit)
                    .focused($urlFocused)
                    // A pasted link arrives in one go: close the keyboard so the whole field is visible.
                    .onChange(of: url) { old, new in
                        if new.count - old.count > 1 { urlFocused = false }
                    }

                if schemeError {
                    Text(model.t("err_link_scheme")).font(.footnote).foregroundStyle(.red)
                }

                Button(action: submit) {
                    Text(model.t("save_and_load")).frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)
                .disabled(url.trimmingCharacters(in: .whitespaces).isEmpty)

                Text(model.t("link_local_note"))
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .padding(.top, 8)
                Text(model.t("project_of"))
                    .font(.footnote.weight(.medium))
                    .foregroundStyle(.tint)
                    .padding(.top, 16)
            }
            .frame(maxWidth: 520)
            .padding(24)
            .frame(maxWidth: .infinity, minHeight: 500)
        }
        .scrollDismissesKeyboard(.interactively)
    }

    private func submit() {
        let trimmed = url.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        if isHttpUrl(trimmed) {
            schemeError = false
            model.addPlaylist(name: name, url: trimmed)
        } else {
            schemeError = true
        }
    }
}

struct LoadingView: View {
    @EnvironmentObject var model: AppModel

    var body: some View {
        VStack(spacing: 14) {
            ProgressView().controlSize(.large)
            Text(model.t("loading")).font(.headline)
            Text(model.t("loading_hint")).font(.footnote).foregroundStyle(.secondary)
        }
    }
}

struct ErrorView: View {
    @EnvironmentObject var model: AppModel
    let message: String
    let onEdit: () -> Void
    let onSwitch: (() -> Void)?

    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "exclamationmark.circle")
                .font(.system(size: 56))
                .foregroundStyle(.red)
            Text(message)
                .multilineTextAlignment(.center)
                .frame(maxWidth: 480)
            Button(model.t("retry")) { model.load(force: true, keepOnFailure: false) }
                .buttonStyle(.borderedProminent)
            Button(model.t("edit_playlist"), action: onEdit)
            if let onSwitch {
                Button(model.t("other_playlists"), action: onSwitch)
            }
        }
        .padding(24)
    }
}

/// Add / edit playlist sheet (name + M3U link).
struct PlaylistEditor: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    let playlist: Playlist?
    let onSave: (String, String) -> Void

    @State private var name = ""
    @State private var url = ""
    @State private var schemeError = false
    @FocusState private var urlFocused: Bool

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(model.t("playlist_name"), text: $name)
                    TextField(model.t("m3u_link"), text: $url, prompt: Text("http://..."))
                        .keyboardType(.URL)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .focused($urlFocused)
                        .onChange(of: url) { old, new in
                            if new.count - old.count > 1 { urlFocused = false }
                        }
                } footer: {
                    if schemeError {
                        Text(model.t("err_link_scheme")).foregroundStyle(.red)
                    }
                }
            }
            .navigationTitle(model.t(playlist == nil ? "add_playlist" : "edit_playlist"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(model.t("cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(model.t("save")) {
                        let u = url.trimmingCharacters(in: .whitespacesAndNewlines)
                        if isHttpUrl(u) {
                            onSave(name, u)
                            dismiss()
                        } else {
                            schemeError = true
                        }
                    }
                    .disabled(url.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
            .onAppear {
                name = playlist?.name ?? ""
                url = playlist?.url ?? ""
            }
        }
    }
}
