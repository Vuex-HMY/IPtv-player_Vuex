import SwiftUI

struct SettingsView: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    let library: Library

    @State private var editing: Playlist?
    @State private var adding = false
    @State private var deleting: Playlist?
    @State private var confirmClear = false
    @State private var cleared = false

    private var languageOptions: [LangOption] {
        preferenceLanguages.map { LangOption(code: $0, name: languageName($0, uiLang: model.appLang)) }
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(model.t("app_language"), selection: $model.appLang) {
                        ForEach(appLanguages) { lang in
                            Text(lang.name).tag(lang.code)
                        }
                    }
                }

                Section(model.t("appearance")) {
                    Picker(model.t("appearance"), selection: $model.themeMode) {
                        Text(model.t("theme_system")).tag("system")
                        Text(model.t("theme_light")).tag("light")
                        Text(model.t("theme_dark")).tag("dark")
                    }
                    .pickerStyle(.segmented)
                }

                Section(model.t("playlists")) {
                    ForEach(model.playlists) { p in
                        HStack {
                            Button {
                                model.selectPlaylist(p.id)
                            } label: {
                                HStack {
                                    Image(systemName: p.id == model.activeId ? "largecircle.fill.circle" : "circle")
                                    Text(p.name)
                                }
                            }
                            .buttonStyle(.plain)
                            Spacer()
                            Button { editing = p } label: { Image(systemName: "pencil") }
                                .buttonStyle(.borderless)
                            Button(role: .destructive) { deleting = p } label: { Image(systemName: "trash") }
                                .buttonStyle(.borderless)
                        }
                    }
                    Button { adding = true } label: {
                        Label(model.t("add_playlist"), systemImage: "plus")
                    }
                }

                Section {
                    Picker(model.t("default_audio"), selection: $model.audioLang) {
                        Text(model.t("auto_default")).tag("")
                        ForEach(languageOptions) { opt in
                            Text(opt.name).tag(opt.code)
                        }
                    }
                    Picker(model.t("default_subtitle"), selection: $model.subtitleLang) {
                        Text(model.t("off")).tag("off")
                        ForEach(languageOptions) { opt in
                            Text(opt.name).tag(opt.code)
                        }
                    }
                } header: {
                    Text(model.t("playback_prefs"))
                } footer: {
                    Text(model.t("lang_hint"))
                }

                Section(model.t("history_section")) {
                    Text(model.t("items_count", model.history.count))
                    Button(role: .destructive) {
                        confirmClear = true
                    } label: {
                        Label(model.t("clear_history"), systemImage: "trash")
                    }
                    .disabled(model.history.isEmpty)
                }

                Section(model.t("list_section")) {
                    Text(model.t("list_summary", library.live.count, library.movies.count, library.shows.count))
                    Button {
                        dismiss()
                        model.load(force: true)
                    } label: {
                        Label(model.t("refresh_list"), systemImage: "arrow.clockwise")
                    }
                }

                Section(model.t("help_section")) {
                    NavigationLink(model.t("guide_title")) {
                        GuideView(onFinish: {})
                            .navigationBarTitleDisplayMode(.inline)
                    }
                    NavigationLink(model.t("terms_title")) {
                        TermsView(readOnly: true)
                    }
                }

                Section(model.t("about_section")) {
                    Text("Vuex IPTV Player")
                    Text(model.t("project_of")).foregroundStyle(.secondary)
                }
            }
            .navigationTitle(model.t("settings"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(model.t("done")) { dismiss() }
                }
            }
            .confirmationDialog(
                model.t("clear_history_title"),
                isPresented: $confirmClear,
                titleVisibility: .visible
            ) {
                Button(model.t("clear"), role: .destructive) {
                    model.clearHistory()
                    cleared = true
                }
                Button(model.t("cancel"), role: .cancel) {}
            } message: {
                Text(model.t("clear_history_msg"))
            }
            .alert(model.t("history_cleared"), isPresented: $cleared) {
                Button(model.t("done"), role: .cancel) {}
            }
            .sheet(isPresented: $adding) {
                PlaylistEditor(playlist: nil) { name, url in
                    model.addPlaylist(name: name, url: url)
                    dismiss()
                }
                .environmentObject(model)
            }
            .sheet(item: $editing) { p in
                PlaylistEditor(playlist: p) { name, url in
                    model.updatePlaylist(id: p.id, name: name, url: url)
                }
                .environmentObject(model)
            }
            .confirmationDialog(
                model.t("delete_playlist_title"),
                isPresented: Binding(get: { deleting != nil }, set: { if !$0 { deleting = nil } }),
                titleVisibility: .visible
            ) {
                Button(model.t("delete"), role: .destructive) {
                    if let d = deleting { model.removePlaylist(id: d.id) }
                    deleting = nil
                }
                Button(model.t("cancel"), role: .cancel) { deleting = nil }
            } message: {
                Text(model.t("delete_playlist_msg", deleting?.name ?? ""))
            }
        }
    }
}
