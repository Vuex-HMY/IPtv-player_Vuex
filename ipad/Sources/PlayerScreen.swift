import SwiftUI
import AVFoundation
import UIKit
import MobileVLCKit

// MARK: - Player model (VLC)

struct TrackOption: Identifiable, Equatable {
    let id: Int32
    let name: String
    var selected: Bool
}

@MainActor
final class PlayerModel: NSObject, ObservableObject, VLCMediaPlayerDelegate {

    let player = VLCMediaPlayer()

    @Published var title = ""
    @Published var isPlaying = false
    @Published var isBuffering = true
    @Published var positionMs = 0
    @Published var durationMs = 0
    @Published var errorText: String?
    @Published var audioTracks: [TrackOption] = []
    @Published var subtitleTracks: [TrackOption] = []
    @Published var index = 0

    private(set) var items: [Stream] = []
    private var model: AppModel?
    private var pendingSeekMs = 0
    private var prefsApplied = false
    private var lastRefresh = Date.distantPast
    private var saveTimer: Timer?

    var hasQueue: Bool { items.count > 1 }
    var isLive: Bool { items.indices.contains(index) && items[index].kind == .live }

    // MARK: Start / stop

    func start(items: [Stream], index: Int, model: AppModel) {
        self.items = items
        self.model = model
        player.delegate = self

        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .moviePlayback)
        try? session.setActive(true)
        UIApplication.shared.isIdleTimerDisabled = true

        open(index)
        saveTimer = Timer.scheduledTimer(withTimeInterval: 10, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.saveProgress() }
        }
    }

    func stop() {
        saveProgress()
        saveTimer?.invalidate()
        saveTimer = nil
        player.delegate = nil
        player.stop()
        player.drawable = nil
        UIApplication.shared.isIdleTimerDisabled = false
    }

    func open(_ newIndex: Int) {
        guard items.indices.contains(newIndex), let model else { return }
        if !items.isEmpty, items.indices.contains(index), positionMs > 0 { saveProgress() }

        index = newIndex
        let stream = items[newIndex]
        title = stream.name
        errorText = nil
        isBuffering = true
        isPlaying = false
        positionMs = 0
        durationMs = 0
        audioTracks = []
        subtitleTracks = []
        prefsApplied = false
        pendingSeekMs = stream.kind == .live ? 0 : model.resumePosition(stream.id)

        guard let url = URL(string: stream.url) else {
            errorText = model.t("err_bad_url")
            isBuffering = false
            return
        }
        let media = VLCMedia(url: url)
        media.addOption(":http-user-agent=\(Config.userAgent)")
        media.addOption(":network-caching=1500")
        player.media = media
        player.play()
    }

    func retry() {
        open(index)
    }

    func next() { open(index + 1) }
    func previous() { open(index - 1) }

    // MARK: Controls

    func togglePlay() {
        if player.isPlaying {
            player.pause()
            isPlaying = false
        } else {
            player.play()
            isPlaying = true
        }
    }

    func pauseIfPlaying() {
        if player.isPlaying {
            player.pause()
            isPlaying = false
        }
        saveProgress()
    }

    func seek(toMs ms: Int) {
        let clamped = min(max(ms, 0), max(durationMs - 1000, 0))
        player.time = VLCTime(int: Int32(clamped))
        positionMs = clamped
    }

    func skip(bySeconds seconds: Int) {
        seek(toMs: positionMs + seconds * 1000)
    }

    // MARK: Resume position

    func saveProgress() {
        guard let model, items.indices.contains(index) else { return }
        let stream = items[index]
        guard stream.kind != .live, durationMs > 0 else { return }
        model.recordProgress(stream: stream, positionMs: positionMs, durationMs: durationMs)
    }

    // MARK: VLC events

    nonisolated func mediaPlayerStateChanged(_ aNotification: Notification!) {
        Task { @MainActor [weak self] in self?.handleStateChange() }
    }

    nonisolated func mediaPlayerTimeChanged(_ aNotification: Notification!) {
        Task { @MainActor [weak self] in self?.handleTimeChange() }
    }

    private func handleStateChange() {
        switch player.state {
        case .opening, .buffering:
            if !player.isPlaying { isBuffering = true }
        case .playing:
            isBuffering = false
            isPlaying = true
            applyPendingSeek()
            refreshTracks()
        case .paused:
            isPlaying = false
            isBuffering = false
        case .esAdded:
            refreshTracks()
        case .ended:
            handleEnded()
        case .error:
            isBuffering = false
            isPlaying = false
            errorText = model?.t("play_generic", "VLC")
        case .stopped:
            isPlaying = false
        @unknown default:
            break
        }
    }

    private func handleTimeChange() {
        isBuffering = false
        positionMs = Int(player.time.intValue)
        let length = Int(player.media?.length.intValue ?? 0)
        if length > 0 { durationMs = length }
        applyPendingSeek()

        if !prefsApplied {
            if positionMs > 8_000 {
                prefsApplied = true
            } else if Date().timeIntervalSince(lastRefresh) > 1 {
                refreshTracks()
            }
        }
    }

    private func applyPendingSeek() {
        guard pendingSeekMs > 0, durationMs > 0 || player.isPlaying else { return }
        let target = pendingSeekMs
        pendingSeekMs = 0
        player.time = VLCTime(int: Int32(target))
    }

    private func handleEnded() {
        if isLive {
            isPlaying = false
            errorText = model?.t("play_net")
            return
        }
        positionMs = durationMs
        if index + 1 < items.count {
            open(index + 1)
        } else {
            saveProgress()
            isPlaying = false
        }
    }

    // MARK: Audio and subtitles

    private func ints(_ a: [Any]?) -> [Int32] {
        (a ?? []).compactMap { ($0 as? NSNumber)?.int32Value }
    }

    private func strings(_ a: [Any]?) -> [String] {
        (a ?? []).compactMap { $0 as? String }
    }

    func refreshTracks() {
        lastRefresh = Date()

        let aIdx = ints(player.audioTrackIndexes)
        let aNames = strings(player.audioTrackNames)
        let curAudio = player.currentAudioTrackIndex
        var audio: [TrackOption] = []
        for (i, id) in aIdx.enumerated() where i < aNames.count && id >= 0 {
            audio.append(TrackOption(id: id, name: aNames[i], selected: id == curAudio))
        }

        let sIdx = ints(player.videoSubTitlesIndexes)
        let sNames = strings(player.videoSubTitlesNames)
        let curSub = player.currentVideoSubTitleIndex
        var subs: [TrackOption] = []
        for (i, id) in sIdx.enumerated() where i < sNames.count && id >= 0 {
            subs.append(TrackOption(id: id, name: sNames[i], selected: id == curSub))
        }

        if audio != audioTracks { audioTracks = audio }
        if subs != subtitleTracks { subtitleTracks = subs }
        tryApplyPreferences()
    }

    func selectAudio(_ id: Int32) {
        player.currentAudioTrackIndex = id
        refreshTracks()
    }

    /// `nil` = turn subtitles off
    func selectSubtitle(_ id: Int32?) {
        player.currentVideoSubTitleIndex = id ?? -1
        refreshTracks()
    }

    var subtitlesOff: Bool { !subtitleTracks.contains(where: { $0.selected }) }

    private func matches(_ trackName: String, code: String) -> Bool {
        let n = trackName.lowercased()
        let ui = model?.appLang ?? "en"
        let candidates = [
            Locale(identifier: "en").localizedString(forLanguageCode: code),
            Locale(identifier: code).localizedString(forLanguageCode: code),
            Locale(identifier: ui).localizedString(forLanguageCode: code),
        ]
        return candidates.compactMap { $0?.lowercased() }.contains { !$0.isEmpty && n.contains($0) }
    }

    /// Applies the default audio and subtitle language from Settings once, as tracks appear.
    private func tryApplyPreferences() {
        guard !prefsApplied, let model, !(audioTracks.isEmpty && subtitleTracks.isEmpty) else { return }
        var audioDone = true
        var subDone = true

        if !model.audioLang.isEmpty {
            if let t = audioTracks.first(where: { matches($0.name, code: model.audioLang) }) {
                if !t.selected { player.currentAudioTrackIndex = t.id }
            } else {
                audioDone = false
            }
        }

        if model.subtitleLang == "off" {
            if player.currentVideoSubTitleIndex != -1 { player.currentVideoSubTitleIndex = -1 }
        } else if let t = subtitleTracks.first(where: { matches($0.name, code: model.subtitleLang) }) {
            if !t.selected { player.currentVideoSubTitleIndex = t.id }
        } else {
            subDone = false
        }

        if audioDone && subDone { prefsApplied = true }
    }

    /// Converts the .srt/.vtt/.ass file chosen from the device to UTF-8 and adds it to the player.
    func addSubtitle(from url: URL) throws {
        let accessing = url.startAccessingSecurityScopedResource()
        defer { if accessing { url.stopAccessingSecurityScopedResource() } }

        let ext = url.pathExtension.lowercased()
        guard ["srt", "vtt", "ass", "ssa"].contains(ext) else { throw AppError(key: "sub_unsupported") }
        guard let data = try? Data(contentsOf: url) else { throw AppError(key: "sub_unreadable") }

        let text = SubtitleDecoder.decode(data)
        let out = FileManager.default.temporaryDirectory
            .appendingPathComponent("ext_sub_\(Int(Date().timeIntervalSince1970)).\(ext)")
        try Data(text.utf8).write(to: out)
        _ = player.addPlaybackSlave(out, type: .subtitle, enforce: true)

        Task { @MainActor [weak self] in
            try? await Task.sleep(nanoseconds: 800_000_000)
            self?.refreshTracks()
        }
    }
}

// MARK: - VLC video surface

struct VLCVideoView: UIViewRepresentable {
    let player: VLCMediaPlayer

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.backgroundColor = .black
        player.drawable = view
        return view
    }

    func updateUIView(_ uiView: UIView, context: Context) {}
}

// MARK: - Player screen

struct PlayerScreen: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase

    let request: PlayRequest

    @StateObject private var player = PlayerModel()
    @State private var controlsVisible = true
    @State private var hideTask: Task<Void, Never>?
    @State private var showTracks = false
    @State private var scrubbing = false
    @State private var scrubValue = 0.0
    @State private var importing = false
    @State private var alertText: String?

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()

            VLCVideoView(player: player.player)
                .ignoresSafeArea()

            Color.clear
                .contentShape(Rectangle())
                .onTapGesture { toggleControls() }

            if player.isBuffering && player.errorText == nil {
                ProgressView().controlSize(.large).tint(.white)
            }

            if controlsVisible {
                controls
                    .transition(.opacity)
            }

            if let error = player.errorText {
                VStack(spacing: 12) {
                    Text(error)
                        .multilineTextAlignment(.center)
                        .foregroundStyle(.white)
                    Button(model.t("retry")) { player.retry() }
                        .buttonStyle(.borderedProminent)
                }
                .padding(20)
                .background(Color.black.opacity(0.8), in: RoundedRectangle(cornerRadius: 12))
                .padding(32)
            }
        }
        .statusBarHidden(true)
        .persistentSystemOverlays(.hidden)
        .onAppear {
            player.start(items: request.items, index: request.startIndex, model: model)
            scheduleHide()
        }
        .onDisappear { player.stop() }
        .onChange(of: scenePhase) {
            if scenePhase != .active { player.pauseIfPlaying() }
        }
        .sheet(isPresented: $showTracks) {
            TrackSheet(player: player, importing: $importing)
                .environmentObject(model)
                .presentationDetents([.medium, .large])
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.item]) { result in
            switch result {
            case .success(let url):
                do {
                    try player.addSubtitle(from: url)
                } catch {
                    alertText = model.friendlyError(error)
                }
            case .failure:
                alertText = model.t("sub_add_failed")
            }
        }
        .alert(
            alertText ?? "",
            isPresented: Binding(get: { alertText != nil }, set: { if !$0 { alertText = nil } })
        ) {
            Button(model.t("done"), role: .cancel) { alertText = nil }
        }
    }

    // MARK: Control overlay

    private var controls: some View {
        VStack {
            HStack(spacing: 12) {
                Button { dismiss() } label: {
                    Image(systemName: "xmark").font(.title3.weight(.semibold))
                }
                .accessibilityLabel(model.t("back"))

                Text(player.title)
                    .font(.headline)
                    .lineLimit(1)
                    .frame(maxWidth: .infinity, alignment: .leading)

                Button {
                    showTracks = true
                    scheduleHide()
                } label: {
                    Image(systemName: "captions.bubble").font(.title3)
                }
                .accessibilityLabel(model.t("audio_and_subs"))
            }
            .foregroundStyle(.white)
            .padding(16)
            .background(
                LinearGradient(colors: [.black.opacity(0.7), .clear], startPoint: .top, endPoint: .bottom)
            )

            Spacer()

            HStack(spacing: 44) {
                if player.hasQueue {
                    Button { player.previous(); scheduleHide() } label: {
                        Image(systemName: "backward.end.fill").font(.title)
                    }
                    .disabled(player.index == 0)
                }
                if !player.isLive {
                    Button { player.skip(bySeconds: -10); scheduleHide() } label: {
                        Image(systemName: "gobackward.10").font(.largeTitle)
                    }
                }
                Button { player.togglePlay(); scheduleHide() } label: {
                    Image(systemName: player.isPlaying ? "pause.fill" : "play.fill")
                        .font(.system(size: 44))
                }
                if !player.isLive {
                    Button { player.skip(bySeconds: 10); scheduleHide() } label: {
                        Image(systemName: "goforward.10").font(.largeTitle)
                    }
                }
                if player.hasQueue {
                    Button { player.next(); scheduleHide() } label: {
                        Image(systemName: "forward.end.fill").font(.title)
                    }
                    .disabled(player.index >= player.items.count - 1)
                }
            }
            .foregroundStyle(.white)

            Spacer()

            if !player.isLive && player.durationMs > 0 {
                VStack(spacing: 2) {
                    Slider(
                        value: Binding(
                            get: { scrubbing ? scrubValue : Double(player.positionMs) },
                            set: { scrubValue = $0 }
                        ),
                        in: 0...Double(max(player.durationMs, 1)),
                        onEditingChanged: { editing in
                            if editing {
                                scrubbing = true
                                hideTask?.cancel()
                            } else {
                                player.seek(toMs: Int(scrubValue))
                                scrubbing = false
                                scheduleHide()
                            }
                        }
                    )
                    HStack {
                        Text(formatTime(scrubbing ? Int(scrubValue) : player.positionMs))
                        Spacer()
                        Text(formatTime(player.durationMs))
                    }
                    .font(.caption.monospacedDigit())
                }
                .foregroundStyle(.white)
                .padding(16)
                .background(
                    LinearGradient(colors: [.clear, .black.opacity(0.7)], startPoint: .top, endPoint: .bottom)
                )
            }
        }
    }

    private func toggleControls() {
        withAnimation(.easeInOut(duration: 0.2)) { controlsVisible.toggle() }
        if controlsVisible { scheduleHide() }
    }

    private func scheduleHide() {
        hideTask?.cancel()
        hideTask = Task {
            try? await Task.sleep(nanoseconds: 4_000_000_000)
            guard !Task.isCancelled else { return }
            if player.isPlaying && !showTracks && !scrubbing {
                withAnimation(.easeInOut(duration: 0.25)) { controlsVisible = false }
            }
        }
    }
}

// MARK: - Audio and subtitle selection

struct TrackSheet: View {
    @EnvironmentObject var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @ObservedObject var player: PlayerModel
    @Binding var importing: Bool

    var body: some View {
        NavigationStack {
            List {
                Section(model.t("audio_language")) {
                    if player.audioTracks.isEmpty {
                        Text(model.t("no_audio_info")).foregroundStyle(.secondary)
                    }
                    ForEach(player.audioTracks) { track in
                        optionRow(track.name, selected: track.selected) { player.selectAudio(track.id) }
                    }
                }

                Section(model.t("subtitles")) {
                    optionRow(model.t("off"), selected: player.subtitlesOff) { player.selectSubtitle(nil) }
                    if player.subtitleTracks.isEmpty {
                        Text(model.t("no_embedded_subs")).foregroundStyle(.secondary)
                    }
                    ForEach(player.subtitleTracks) { track in
                        optionRow(track.name, selected: track.selected) { player.selectSubtitle(track.id) }
                    }
                    Button {
                        dismiss()
                        // Open the picker only after the sheet has closed
                        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { importing = true }
                    } label: {
                        Label(model.t("add_subtitle_file"), systemImage: "folder")
                    }
                }
            }
            .navigationTitle(model.t("audio_and_subs"))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(model.t("done")) { dismiss() }
                }
            }
            .onAppear { player.refreshTracks() }
        }
    }

    private func optionRow(_ name: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack {
                Text(name).foregroundStyle(.primary)
                Spacer()
                if selected {
                    Image(systemName: "checkmark").foregroundStyle(.tint)
                }
            }
            .contentShape(Rectangle())
        }
    }
}
