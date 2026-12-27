# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Voz Reader: an unofficial Android app (Kotlin + Jetpack Compose, single `:app` module) for reading voz.vn (a XenForo forum) as a guest. Voz has no public API, so the app **downloads HTML pages and scrapes them with Jsoup**. When voz changes its web markup, the fix is usually in `data/parser/`.

Code comments, UI strings, README and commit messages are in Vietnamese; keep new ones in Vietnamese to match.

## Commands

Requires JDK 17+ and Android SDK (compileSdk 37, minSdk 35).

```bash
./gradlew assembleDebug                 # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug                  # install on connected device
./gradlew assembleRelease               # minified + resource-shrunk, signed (see below)
./gradlew testDebugUnitTest             # JVM unit tests
./gradlew testDebugUnitTest --tests "com.vozreader.app.data.parser.VozParserTest.thread"   # single test
./gradlew lintDebug
```

`VozParserTest` runs the parsers against **real saved voz HTML** and is skipped (JUnit `assume`) unless `VOZ_FIXTURES` points to a directory containing `home.html`, `forum.html`, `feed.html`, `thread.html` (saved with curl). `app/build.gradle.kts` forwards that env var into the test JVM:

```bash
VOZ_FIXTURES=/path/to/fixtures ./gradlew testDebugUnitTest
```

Release signing reads `keystore.properties` + `keystore/voz-release.jks` at the repo root (both gitignored, never commit them). On a new machine, `npx wrangler login` then `scripts/signing-key.sh pull` fetches both from the private R2 bucket `signing-keys` (prefix `voz-android/`); `push` uploads them, and refuses if the bucket is public or already holds a different key. Without `keystore.properties`, release falls back to the debug key. Bump `versionCode`/`versionName` in `app/build.gradle.kts` for releases; built APKs are kept in `dist/` (gitignored).

The `/release` skill (`.claude/skills/release/`) covers the whole flow: `bump.sh` raises the version, `build.sh` tests, builds and checks the signed APK; publishing only on explicit request.

**In-app updates (no Play Store):** releases are published with `scripts/release.sh "notes"` (bump the version first). It builds the signed release APK and uploads it plus `update.json` (`versionCode`, `versionName`, `url`, `notes`) as assets of a GitHub Release on this (public) repo, `khuonglnguyen/voz-android`; the tag `vX.Y.Z` is created on the remote default branch. The app reads `BuildConfig.UPDATE_URL` (`.../releases/latest/download/update.json`), and `data/update/AppUpdater.kt` compares `versionCode`, downloads the APK into `cacheDir/updates/` and opens the system installer via a `FileProvider` (`REQUEST_INSTALL_PACKAGES`). `ui/update/UpdateDialog.kt` sits at the root in `MainActivity`; release builds check silently on launch, Menu has a manual check. Updates only install if signed with the same key as the installed APK.

## Architecture

No DI framework. `VozApp` (Application) builds singletons in `onCreate` and exposes them via `VozApp.instance.repository` / `.settings`; ViewModels grab them directly. ViewModels with arguments are created with `viewModel(key = ...) { FooViewModel(args) }` inside the screen composable.

**Data flow:** `VozClient.fetch(url)` → Jsoup `Document` → `VozParser` / `ContentParser` (run on `Dispatchers.Default` via `VozRepository.parse`) → immutable models in `data/model/Models.kt` → ViewModel `StateFlow` → Compose.

- `data/net/VozClient.kt`: single shared `OkHttpClient`. Its `CookieJar` is `CookieStore` (voz cookies persisted to `noBackupFilesDir/cookies`), and the User-Agent is the WebView's default UA (with `; wv` stripped, cached in prefs per WebView version) because Cloudflare's `cf_clearance` cookie is tied to the UA. **Don't touch `CookieManager`/`WebSettings`/`WebView` outside the verify flow, clearing cookies, or first run:** any call loads all of Chromium into the process (~40 MB RAM, 20+ threads). Coil's image loader (in `VozApp`) reuses this same client (minus the HTTP cache, since Coil has its own disk cache) so images load with the same cookies/UA. `fetch` throws `CloudflareChallengeException` on a CF challenge and `VozException` for XenForo error/login templates (which can come back as HTTP 200).
- **Cloudflare flow:** UI shows an error with a verify action → `VerifyScreen` (WebView) copies OkHttp's cookies in, passes the challenge, copies `cf_clearance` back (`VozClient.copyCookiesTo/FromWebView`) → `VerificationBus.notifyPassed()` → ViewModels collecting `VerificationBus.passed` auto-retry anything that failed with `CloudflareChallengeException` (`BookmarkAwareViewModel.retryAfterVerification`, `ThreadViewModel.init`).
- `data/repo/VozRepository.kt`: owns all URL construction and voz pagination conventions (`page-N` path suffix for forums/threads/whats-new, `?page=N` for `/feeds/*`, search uses the redirected `/search/<id>/` URL for pages > 1). `stripPage` / `threadBase` normalize URLs. `FeedKind` enumerates feed tabs. `thread()` goes through `ThreadPageCache` (in-RAM LRU, 20 pages; 5 min, but only 1 min for a thread's last page since it can still gain posts); pull-to-refresh passes `fresh = true`, and `markOpened` drops a thread's cached pages when the list shows newer replies.
- `data/parser/VozParser.kt`: page-level scraping (forum list, thread list used for forums **and** feeds, thread posts, search, page nav). `ContentParser.kt`: turns a post's `bbWrapper` HTML into a list of `ContentBlock`s (Text with `AnnotatedString` + inline smilies, Image, Quote, Spoiler, Code, Video, LinkCard...) that `ui/components/PostContent.kt` renders natively in Compose (no WebView for posts).
- `data/local/`: Room DB (`AppDatabase`: `bookmarks`, `history`, `hidden_users`, `pinned_forums`, `blocked_words` and `search_history` tables, manual `Migration` objects, `exportSchema = false`) and `Settings` (SharedPreferences exposed as `StateFlow`). Adding a column means bumping the DB version and adding a migration whose SQL matches Room's generated schema exactly (compare with `app/build/generated/ksp/`).
- `data/filter/`: `ThreadFilter` (hidden users + blocked title words, whole-word and accent-sensitive) is applied in `ThreadFeed` at display time, so `PagedList` always holds the unfiltered items; auto-loading pauses when a long run of trailing threads is hidden. `LocalQuery` is the accent-insensitive on-device search used by the Saved/History tab. Pinned forums are keyed by `forumKey(url)`, not `Forum.id`.
- `data/media/ImageSaver.kt`: saves the original image bytes from the viewer (Coil disk cache first, else `VozClient.http`) to `Pictures/Voz Reader`, on its own scope. Uses MediaStore, no permission needed.
- `data/ai/`: thread summaries. The default `KILO` provider needs no key (`keyUrl == null`): Kilo Gateway serves free models anonymously, rate-limited per IP, so no shared key ships in the APK (never embed one). The user can switch to another provider with their own API key; `AiConfig.normalized()` falls back to `KILO` when the chosen provider has no key. If its default model errors, `AiClient.chat` retries once with `fallbackModel` (Kilo's auto router). Every `AiProvider` speaks the OpenAI `/chat/completions` format, so adding one is an enum entry (constant names are persisted; don't rename). `AiClient` has its own `OkHttpClient`, never derived from `VozClient.http`, so voz cookies/UA don't leak. Keys live in `noBackupFilesDir/ai` (`AiSettings`), not in `Settings`, to stay out of device backups. `SummaryLevel` sets how many pages are read (page 1 plus the last N−1, fetched newest first and stopped once the digest is `full`) and how detailed the prompt asks to be. `threadDigest` builds the text without author names or hidden users' posts, capped at `AiProvider.maxChars`.
- **Read history:** every opened thread is upserted into `history` (`VozRepository.markOpened` on tap from a list, `recordVisit` on each page load, `saveReadPosition` on leave). All DB writes go through `VozRepository.write` (one Mutex, in call order, on its own scope). `knownReplies` is only exact on a thread's last page (highest post `#number` − 1) or from the list's reply count; `readStateOf` in `ThreadCard.kt` compares it with the list to dim read threads and show "+N bài mới" (falls back to page counts when voz shows shortened numbers like "1,2K"). `markOpened` overwrites `knownReplies` on tap, so it stashes the old value in memory; `ThreadViewModel` reads it once per open via `takeSeenReplies`, before `recordVisit`, to place the "Bài mới từ đây" divider.
- **Saved threads with new posts:** `SavedNewsChecker` (`ui/feed/SavedNews.kt`, owned by `FeedViewModel`) re-checks up to 20 bookmarked threads on `ON_START` (at most every 10 min) and on pull-to-refresh, in the foreground only, via `VozRepository.threadProgress`. Results live in RAM; `newsOf` compares them with `history.knownReplies`, falling back to `bookmarks.knownReplies` (set on save or first check) for threads never opened. The section sits inside the feed's header item.

**UI layer:** Material 3 Expressive (opted in globally in `app/build.gradle.kts`), modelled on Android's own Settings app.
- `ui/theme/Theme.kt`: use `colorScheme.page` (screen background), `.card` (cards and grouped rows) and `.inset` (quote/code inside a card) instead of raw surface roles. Dynamic color is on by default; Sepia and AMOLED are custom schemes. No hard-coded colors: the parser leaves links unstyled and `RichText` tints them with the theme's primary.
- `ui/components/Expressive.kt`: shared pieces, i.e. `GroupItem`/`groupShape` (segmented rows with `GroupGap`), `ConnectedButtons`, `RefreshBox`, card shapes and margins. In the thread screen a post card is several LazyColumn rows, so only its header and footer rows round their corners.
- `ui/Navigation.kt`: string-route Navigation Compose. `AppNavigator` is provided via `LocalNavigator` and also replaces `LocalUriHandler`, so any link click routes through `openUrl` (voz `/t/`, `/goto/`, `/p/` → thread screen, `/f/`, `/s/` → forum screen, others → external browser). Image lists are passed to the viewer through the `Gallery` object, not route args. Deep links from other apps arrive via `MainActivity.pendingLink`.
- `ui/PagedList.kt`: generic infinite-scroll loader (`PagedList` + `ListState`) with dedup by key; used by feed/forum/search ViewModels.
- `ui/thread/`: the thread screen flattens each page's posts into LazyColumn rows (post header / one row per `ContentBlock` / footer) with stable string keys like `"<postId>#<index>"`. Long text blocks are pre-split at newlines by `ContentParser.splitText`; extra parts get keys `"<postId>#<index>~<part>"` (part 0 keeps the plain key). Those keys are what `ReadAnchor(key, offset)` stores to restore scroll position: on reload, and for bookmarked threads (`saveReadPosition` is called on `ON_STOP`/dispose, written via the repository's own `writeScope` so it survives ViewModel cancellation). Changing row keys breaks saved read positions. Rows, the image list and the reply index are built off the main thread by `ThreadContentBuilder` (`ThreadRows.kt`), which caches each page's part so appending a page only builds that page; the UI collects `ThreadViewModel.view`, where `content` always matches `state`. Don't iterate all rows or posts in composition. Collapsed posts of hidden users (`PostRow.Hidden`) reuse the header's key; the new-posts divider is never used as a read anchor.

**Performance:** never read Scaffold's `padding.calculate*()` directly in composition on screens with a collapsing top bar (it changes every scroll frame; use `Modifier.padding(PaddingValues)` or `derivedStateOf`). models are `@Immutable` and LazyColumn items set `contentType` for scroll performance. `app/src/main/baseline-prof.txt` AOT-compiles app code plus Jsoup/Coil/OkHttp. R8 is on for release; keep rules in `app/proguard-rules.pro`.
