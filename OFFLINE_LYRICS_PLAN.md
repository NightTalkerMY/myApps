# Offline lyrics for an Android music player

**Codex implementation plan** · Android APK · Local audio files · Line-by-line lyrics

A user should be able to open an unknown MP3 in airplane mode, import lyrics or generate them from the recording, and see the correct line highlighted during playback. Once saved, the lyrics should load instantly on subsequent plays. **Only an explicit user action may replace saved lyrics.**

## 1. Start here, Codex

Inspect the existing repository, its instructions, build configuration, player, track identifiers, persistence layer and UI conventions. Identify where the player exposes its current track and playback position. Use the existing stack and extend the current player. Preserve unrelated changes and existing playback behavior.

Implement the milestones in section 6 in order. Start with a working import, save and replay flow, then integrate actual offline transcription. Use the project's normal build and test commands. If the target device or model weights are unavailable, complete the independent work and identify the exact checks still pending. Never present simulated transcription as a working feature.

**Scope for the first release**

- Ship the inference runtime and required model weights inside the APK. The first launch must work without a connection or prior model download.
- Accept local MP3 audio with missing tags, arbitrary filenames, alternate introductions, edits, covers or live performances. Recognition quality will vary.
- Keep playback available throughout. Preprocess audio before transcription, without making playback wait for lyrics.
- Support imported timed lyrics, imported plain text, automatic generation, local persistence, manual timing correction and explicit regeneration.
- Keep audio, text and processing on the device. Do not call a song recognition service, lyrics database, cloud model or remote fallback. Do not add network or microphone permissions for this feature.

## 2. What the listener sees

When the user opens the lyrics panel, check for saved lyrics and any job already running for this recording. Show the choice below only when neither exists. Avoid a popup every time a track starts.

| Choice | App behavior |
|---|---|
| **Import lyrics** | Open the Android file picker for LRC or TXT. Inspect the content, preview it and save a private copy. |
| **Generate offline** | Read the actual recording, transcribe the singing locally, create timestamps and save the result. Show progress and Cancel. |
| **Play without lyrics** | Continue playback with no inference. Keep both actions available in the lyrics panel. |

**Timed LRC.** Use the supplied timestamps immediately. Allow a global adjustment in 100 ms steps and a reset to zero. A fixed adjustment handles an added intro. It cannot repair a cut halfway through a song.

**Plain text.** Display and persist the supplied words immediately. Offer **Sync to this recording** when an offline aligner is available. Preserve the user's exact wording. If alignment fails or is unavailable, retain readable static lyrics. Never invent timestamps by distributing lines evenly.

**Saved lyrics.** Open directly on the active line. Offer **Adjust timing**, **Regenerate**, **Import replacement**, **Edit**, **Export LRC** and **Delete saved lyrics**. For static text, offer TXT export. Confirm replacement of imported or edited content. Deleting saved lyrics must leave the source MP3 and original imported file untouched.

**While processing.** Show the current stage and progress derived from processed audio. Use an indeterminate indicator when the total is unknown. Switching tracks must not redirect the result to the new song. If the user returns, reconnect to the existing job.

## 3. Build the offline processing path

### Audio with no lyrics

1. Resolve the selected local audio URI and decode the file independently of playback. Use the existing decoder or Android MediaExtractor and MediaCodec. For Whisper, convert to mono 16 kHz PCM in bounded buffers.
2. Start with multilingual [whisper.cpp for Android](https://github.com/ggml-org/whisper.cpp/tree/master/examples/whisper.android) and the [Base Q5_1 model](https://huggingface.co/ggerganov/whisper.cpp). Its weights are about 57 MiB. Compare Small Q5_1 at about 181 MiB if Base misses too many words. Bundle only the chosen model in the release APK. Record the version, checksums and required license notices.
3. Transcribe the original mix first. Use automatic language detection with an optional manual override. Preserve the sung language. Evaluate vocal separation as a separate experiment if recognition is poor.
4. Keep each segment's position on the original recording. If processing in windows, convert relative times to absolute milliseconds once, reconcile overlaps and remove duplicate boundary text. Keep real repeated choruses. Never compress the timeline when skipping silence.
5. Form readable lines from timestamped segments. Validate ordering, bounds and nonempty text. Suppress obvious repetition loops and spurious text during instrumental sections. If no reliable singing is detected, report that outcome and offer import or retry.
6. Save the validated result and show it at the player's **current** position. Release native model handles, buffers and temporary audio on completion, cancellation or failure.

### Audio with supplied lyrics

Forced alignment matches known words to the recording. Keep this separate from free transcription. A first experiment can match supplied text to local timestamped recognition results and use confident matches as timing anchors. Mark uncertain passages for review. If whole sections differ, retain plain text or let the user generate an independent version. Treat full singing-specific forced alignment as a later improvement.

### Playback rule

Store integer milliseconds on the original media timeline. Normalize any file-level timing adjustment once on import. Keep the user's adjustment separate.

```text
displayStartMs = line.startMs + userOffsetMs
activeLine = last line whose displayStartMs <= playerPositionMs
```

A positive adjustment delays the highlight. A line starting at 12,000 ms with a +500 ms adjustment appears at 12,500 ms. Show no active line before the first cue. Recompute from the player position on seek, resume, speed change and track change. Avoid an independent wall-clock timer.

## 4. Save once and reuse

Use persistent app-private storage. Store a normalized lyric document in the existing database or a versioned local file referenced by the database. Reserve the cache directory for disposable processing files. Use UTF-8 and preserve the original script.

| Data | Purpose |
|---|---|
| `recordingId`, `audioHash` | Associate lyrics with the exact recording across renames and distinguish edits with the same title. |
| `activeRevisionId`, `source` | Identify the selected document and whether it was imported, generated or edited. |
| `lines[]` | Store text, optional start time and optional end time. Missing timing represents static text. |
| `language`, `modelVersion`, `userOffsetMs` | Keep recognition details and the user adjustment with each revision. |
| `jobId`, `recordingId`, `baseRevisionId`, `status`, `progress`, `error` | Track background work independently of the saved document. |

Use the existing stable library ID for fast lookups. Compute a content hash off the playback thread when needed for new, moved or changed files. A whole-file hash survives renaming but changes after a tag rewrite. Keep prior records recoverable on ambiguous matches. A changed recording must never silently inherit incompatible timing.

### Replacement and recovery

- Allow one active job per recording. Initially run one transcription at a time across the app to limit memory and heat. Keep heavy work off the UI and playback threads.
- Continue displaying the saved version while regenerating. Write the candidate separately. Validate it, check the recording and base revision still match, then switch the active reference in one transaction.
- Discard stale job results if the user edited, imported or deleted lyrics during processing. On failure or cancellation, keep the previous version and its adjustment intact.
- Recover interrupted jobs after process restart. Offer resume or retry when safe. Never start a fresh transcription just because the app restarted, the model changed or the user replayed the track.
- Handle unreadable input, revoked file access, insufficient storage and unavailable models with specific recovery messages. Keep playback usable. Exclude private lyric data from cloud backup and avoid logging audio or lyric text.

## 5. Acceptance tests

Use original, user-provided or appropriately licensed local test recordings. Keep fixtures out of the release package. Test actual AI output separately from deterministic playback and storage tests.

| Test | Expected result |
|---|---|
| Fresh install in airplane mode | An untagged MP3 generates timed lines with no network, account or model download. |
| Import UTF-8 LRC | Multiple timestamps per line, fractional seconds and non-Latin text display correctly. Malformed entries cannot crash playback. |
| Import TXT | The supplied words survive restart unchanged. Failed alignment leaves readable text. |
| Replay after app restart | The same revision and offset load with **zero inference calls**. A model update also leaves them intact. |
| Rename or duplicate the same file | The saved lyrics can be associated with identical audio bytes. A different edit with the same name remains separate. |
| Add 10 seconds of silence at the start | Generated cues follow the new audio, approximately 10 seconds later than corresponding cues in the original. |
| Insert 5 seconds midway | Earlier cues stay in place. Later cues move about 5 seconds. A single global correction would fail this test. |
| Seek, pause, resume and change speed | The highlighted line follows the player. A +500 ms adjustment delays each line exactly 500 ms. |
| Tap Generate twice, then switch songs | One job runs. Its result belongs only to the original recording. |
| Cancel, interrupt or run out of storage during regeneration | The previous saved version remains available after restart. |
| Edit while a job runs | The late result cannot overwrite the edit. |
| Instrumental or unclear vocals | The app can return no reliable lyrics and leaves existing content intact. |

## 6. Implementation milestones

- [ ] **1. Local playback and persistence.** Add the chooser, LRC and TXT parsing, saved revisions, line highlighting, timing adjustment and replay tests.
- [ ] **2. Offline generation.** Bundle the model, add audio decoding and real local inference, then prove the first-run airplane-mode flow on Android.
- [ ] **3. Background jobs and recovery.** Add progress, cancellation, deduplication, track switching, safe regeneration and restart handling. Use a background execution mechanism compatible with the project's Android targets.
- [ ] **4. Lyrics management.** Add edit, replacement, export and deletion. Evaluate offline alignment for supplied text and expose it when reliable.
- [ ] **5. Device evaluation.** Compare models and preprocessing on the same recordings. Measure accuracy, timing, processing time, peak memory, battery use and APK size. Document limitations before selecting release defaults.

### Feasibility targets

Treat these as initial experiments, not measured results or release guarantees. Test complete songs on a physical target phone, including Mandarin, English, Malay, live vocals, long introductions and instrumental breaks. Record the device, Android version, model, thread count and build type.

| Metric | Initial target |
|---|---:|
| English word error rate | Below 20% |
| Mandarin character error rate | Below 20% |
| Mean absolute line-start error for matched lines | Below 300 ms |
| Processing time for a four-minute recording | Below 60 seconds |
| Peak app RAM | Below 1 GB |
| Release APK including weights | Below 200 MB |

Compare against manually checked text and timing. Report missed lines, extra lines and the 95th percentile timing error alongside the mean. If a target is missed, report the measurement and the tradeoff. Keep offline operation and saved lyrics intact.

## 7. Codex handoff

At the end of the implementation, summarize the files changed, build and test commands, actual results, packaged model, storage location and remaining gaps. Provide a short airplane-mode walkthrough covering import, generation, replay and failed regeneration. Clearly distinguish phone measurements from estimates.

### Technical references

- [Android app-specific storage](https://developer.android.com/training/data-storage/app-specific)
- [Android long-running background work](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running)
- [whisper.cpp Android example](https://github.com/ggml-org/whisper.cpp/tree/master/examples/whisper.android) and [model sizes](https://huggingface.co/ggerganov/whisper.cpp)
- [Research on vocal separation and segment boundaries](https://arxiv.org/abs/2506.15514)
- [KaraokIAndroid reference implementation](https://github.com/TheJorseman/KaraokIAndroid) uses optional online features and model downloads. Adapt only the parts compatible with a self-contained APK.
