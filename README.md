# JB Stream Pro — 0.5.6 prototype
Native Java Android app for phones and Android TV; Media3 playback. No bundled channels, accounts, or subscriptions.

## Build
Actions > Build Android prototype > Run workflow, or push to main. Download JB-Stream-Pro-debug artifact, unzip and install app-debug.apk. Alternatively open in Android Studio with Android SDK 35 and Gradle 8.9, or run `gradle assembleDebug`. A debug APK is for initial tests only; permanent release signing is not configured and debug signing across clean CI runners may vary.

## Test
Confirm your provider permits third-party clients and provides an approved endpoint and MAC for this player. Open the app, enter those values, and connect. The experimental adapter implements a common legacy handshake, profile, list and link sequence; the actual GPROD interface has not been verified. If denied, stop and contact the provider; do not clone identities, spoof serials, or circumvent device restrictions. The URL is used as entered, with an empty path normalized to /. No implicit /portal.php rewrite is performed. The settings screen offers explicit /, /portal.php, /server/load.php and /stalker_portal/server/load.php selections; use only a provider-confirmed path. These path strings and get_genres/get_short_epg were confirmed in the supplied STB Air 1.4.9 DEX; this is an independent implementation, not copied app code. The subscriber client follows up to four standard HTTP redirects on the same host and effective port, or a standard same-host HTTP-to-HTTPS upgrade. It rejects cross-host redirects and HTTPS downgrades; it does not invent query parameters or endpoints. If a portal base URL serves HTML, redirects outside those limits or returns 404, obtain the actual supported subscriber API URL from your provider. Direct HTTP/HTTPS HLS/DASH/other supported stream URLs can test the player independently. A generated locally administered virtual MAC is saved in private app preferences and restored on reopening; the manually entered provider MAC is saved only when the user saves a portal configuration; session tokens are not persisted. Generate MAC restores the saved identifier if one already exists, rather than rotating it. Copy MAC is available for provider registration. No credentials are committed to GitHub. The portal field defaults to http://new.gprod.co/stalker_portal/server/load.php (reported working by the user). The obsolete bare-root default is migrated; other saved portal URLs are preserved and the field remains editable. HTTP portal login remains limited to that exact host and requires first-time network notice acceptance. HTTP/HTTPS media links can now use any valid hostname, including separate provider media hosts. Android permits cleartext traffic; the app saves the one-time network notice acceptance in private app preferences. HTTPS is preferred because HTTP may expose media URLs or credentials to network observers. TLS certificate validation and portal redirect safeguards remain intact. Unsupported schemes and URLs with embedded user info are still rejected. Providers requiring special headers, device registration, DRM or a different API may not be supported. TV focus/navigation and decoding depend on the device and need physical testing. Channel categories, local account-scoped favourites (long-press a channel), a collapsible setup panel and optional short EPG for the selected channel are implemented. The category and EPG response formats are experimental and provider-dependent. The saved portal URL and assigned MAC are stored in private app preferences; tokens are not saved. No VOD, series, permanent signing, automatic updates or guaranteed surround passthrough yet.

## Verification
Version 0.1.5 compiled in GitHub Actions; version 0.1.6 needs a fresh build. A user screenshot confirmed that a portal channel list loaded; playback compatibility is not yet verified. Use an authorized test stream before trying portal connectivity.

## Interface redesign
Independent native UI informed by the supplied STB Air 1.4.9 Android resource layouts and color values. Black background, blue accent, rounded cards, Home / TV / Movies / Radio / Series / Favorite / Offline navigation, separate portal settings, channel rows, fullscreen playback and EPG. Home, TV, Favorite, portal settings, basic appearance and category visibility work. Movies, Series, Radio, Offline, M3U, Xtream, profile import/share and full appearance customization are not implemented; unavailable sections are labeled. No original APK artwork, code or activation features copied. HTTP and HTTPS media URL validation supports separate streaming hosts in 0.2.1; provider playback still requires verification.

## 0.2.1 playback compatibility
Removed the same-host cleartext media restriction in both URL validation and Android network configuration. A one-time network notice is accepted during portal setup, or before direct HTTP playback if setup has not happened. No portal authorization changes; no portal credentials are forwarded to unrelated media hosts. Live playback is not yet verified.

## 0.2.3 setup and persistence
Settings → Portal Configuration contains the editable URL, endpoint selector, MAC, Save configuration and Save & connect actions. Valid configuration is saved before attempting a connection, including if the network request fails. After first-time notice acceptance and a saved profile, the app reconnects at launch; Home has a reload-saved-portal action rather than an editor. The notice acceptance, URL and MAC survive ordinary restarts and compatible in-place updates. App data clearing or uninstall removes local settings; Android backup is disabled and permanent signing is not configured. Manual MAC is stored in app-private preferences, not encrypted separately. No session tokens are persisted. Runtime behaviour still requires testing.

## 0.2.4 movies
Experimental authorized Stalker VOD category and paged catalogue support, provider-side search, movie description and fullscreen player. Uses the current authenticated subscriber session and standard VOD link resolution; no alternative authentication or bypass. Portal must authorize and support VOD; provider response compatibility and actual movie playback are untested. Series/radio/offline remain unavailable. Live playback stops when leaving TV/Favorite. No posters or persistent movie history yet.

## 0.2.5 simplified navigation and bulk favourites
Only TV, Movies and Favourite appear in bottom navigation; TV is the initial screen. Settings retains portal configuration and reload. Search matches both TV channel names and provider category titles. When a nonempty search has results, Add all shows the number of unique matching channels not already saved; tapping saves all current filtered results to portal-scoped private preferences without duplicates. Switching to Favourite clears the previous search so all saved channels are visible. No provider or playback protocol changes. Physical device testing pending.

## 0.2.6 Tamil shortcuts
Live TV has dedicated Tamil TV, English, Sports and All TV filters. Tamil matching supports both Tamil and தமிழ் in provider channel names and categories; Add all still saves matching channels to Favourite. Movies has Tamil Movies and All Movies shortcuts. Tamil Movies uses actual provider category titles, offering a selection when multiple Tamil categories exist and a clear message when none exist. No News shortcut, no additional bottom tabs. Movie catalogue access remains provider-dependent and device testing is pending.

## 0.2.7 movie shortcuts
Movies now offers Tamil Movies, English Movies and All Movies. English Movies matches provider category labels containing English, with a category picker if multiple match; All Movies uses the existing unfiltered catalogue. Availability and playback remain provider-dependent.

## 0.2.9 movie category navigation
Movie landing screen loads VOD categories from the authenticated portal. Tamil (Tamil or தமிழ்), English (English) and All Movies open separate searchable two-column grids of actual provider categories, preserving provider titles and IDs. All includes the existing unfiltered catalogue. Selecting a category opens paginated movie results and category-scoped search; back returns through the category grid to the language screen. No invented categories, no protocol changes. Runtime provider category compatibility remains untested.

## 0.3.0 category-first TV dashboard
App opens to JB Stream Pro category tiles (Tamil TV, English TV, Sports, All TV) and movie shortcuts, with only TV / Movies / Favourite navigation. The channel list and search are shown only on entering a TV category or Favourite. The player, EPG and fullscreen controls are hidden until a channel is selected and a playable URL is resolved. Back returns to category tiles and stops playback. Saved portal reconnects in background; bulk favourites and movie category grids retained. Runtime device testing pending.

## 0.3.1 optional fullscreen Tamil startup
Settings contains a persistent, off-by-default Auto-play Tamil TV in fullscreen switch. On activity launch with a saved and accepted portal, the normal authorized connection loads channels, then opens the last opened matching Tamil channel for that portal (or the first matching channel) in an immersive player. Back or Menu dismisses the player and returns to the category dashboard. Navigating elsewhere during startup cancels auto-play. No repeated auto-play when returning to the menu. No hourly sync added in this change. Runtime device testing pending.

## 0.3.2 Tamil movie startup
Settings includes a second persistent startup switch for opening தமிழ் Movies directly at launch, retrieving Tamil-labelled categories from the saved authenticated portal. The two startup switches are mutually exclusive; both off opens the normal dashboard. No movie is played automatically. Back uses existing movie category navigation. Runtime testing pending.

## 0.3.3 Google TV
Universal phone/TV APK with existing Leanback launcher entry and banner; TV mode detects Android television or Leanback, uses landscape, wider dashboard rows and movie category grids, TV safe padding, larger controls and visible D-pad focus, native remote text input, remote Favourite action and fullscreen live TV on channel selection. Back returns from manual fullscreen to the list, then to dashboard; startup fullscreen retains direct return to dashboard. Portal setup, MAC and startup options remain local. No touchscreen required. Debug sideload only; not a Play Store submission. No physical TV or codec testing yet.

## 0.3.4 Tamil-first Google TV visual design
TV mode uses a cinematic navy background, bilingual Tamil/English section headings, distinct gradient cards, gold Tamil accents, larger remote-friendly tiles, visible focus borders and subtle focus scaling. Live TV has four cards in a row and Movies has three. The standalone Movies screen has a three-card language layout, followed by provider category grids. Phone UI remains unchanged in layout. No provider imagery is assumed or copied; physical TV testing and playback validation pending.

## 0.3.5 Google TV first setup
Fresh TV installs prefill the configured GPROD subscriber endpoint and generate a locally administered random device MAC once, preserving an existing saved MAC or portal. The activation screen displays the MAC and portal beside onboarding steps, with copy and check connection actions. The existing one-time HTTP notice must be accepted before network access. On later launches or re-entry while disconnected, the app attempts the saved authorized connection; failed requests return to setup with a connection error, not a claim that activation is missing. Successful channel retrieval enters the existing dashboard or selected startup mode; movie categories load on entry. Provider registration remains required. Clearing app data or uninstalling removes locally saved identity. Phone flow unchanged; no background hourly sync or device test.

## 0.3.6 activation screen cleanup
The first-run TV activation card displays only the generated device MAC and its explanatory text. Portal URL and Copy MAC are removed from that screen; both remain available in Advanced portal settings. Saved identity and automatic connection behavior are unchanged.

## 0.3.7 TV remote channel switching
Live fullscreen dialogs intercept Android CHANNEL_UP/DOWN and MEDIA_NEXT/PREVIOUS keys; D-pad up/down also switches channels while playback controls are hidden on TV. Changes use the current filtered channel order (including favourites), wrap at either end and reuse the existing player and dialog. One request at a time; closing fullscreen invalidates any pending switch. Movie playback is unaffected. TV remote mapping and actual playback require device testing.

## 0.3.8 recently added movies
Movies opens with a Recently Added Movies shortcut above the language groups; provider-labelled recently added categories are prioritized inside each group. VOD catalogue requests include sortby=added, with a descending added-timestamp sort within each returned page when all movies have valid metadata. If dates are missing, provider order is retained. Global newest-first order depends on the portal honoring the sort parameter; no claim about live catalogue ordering or hourly sync. Existing movie category navigation and remote playback retained.

## 0.3.9 continuous movie pagination
Preloads up to three pages, appends distinct movies, fetches additional pages near the bottom, and provides a remote-friendly Load more / Retry control. Handles bare-array responses and unreliable total/page-size metadata by probing until an empty or repeated page; reported total is advisory and may include series. Search/category changes invalidate old loads. Existing newest-first request retained. Provider pagination and full catalogue availability still require device testing.

## 0.4.0 movie ordering correction
Remove the app-created Recently Added Movies shortcut and restore provider category order. The three language menus remain Tamil Movies, English Movies and All Movies. Each actual movie catalogue requests sortby=added and inserts new pages in descending added timestamp across loaded titles while all dates are available; if metadata is missing, continue appending in provider order. Continuous pagination remains. Global ordering depends on portal support and metadata; no hourly sync introduced.

## 0.4.1 catalogue sorting control
Every existing movie catalogue opens with Recently added first selected by default. The Sort button offers Recently added first or Provider order, resetting pagination and retaining the search term on change. No app-generated category or shortcut is added. Newest-first requests sortby=added and uses returned timestamps where available; provider behavior determines global ordering. Continuous loading remains.

## 0.4.2 cinematic TV movie catalogue
Google TV category lists use a recycled five-column poster grid, selection counter, focused movie details at right, sort/search controls and direct playback. Poster URLs and metadata are taken from authorized provider catalogue responses; no external movie database or invented artwork. Bounded image cache, separate image executor, no auth headers forwarded to artwork URLs. Missing artwork/metadata use placeholders. Continuous pagination and default date-added ordering retained; phone catalogue unchanged. Physical TV testing required.

## 0.4.3 larger VOD requests and complete TV catalogue loading
Request up to 200 items per page with explicit standard VOD list parameters and recognize page_size/items_per_page/limit and last_page/max_page metadata. TV continues fetching while the category is open, yielding between requests and stopping on repeated/empty pages or confirmed final metadata. Diagnostics show last response count, server total and page number. Server may cap page size or reject parameters; no live provider verification. No authentication changes. Existing sorting and category layout retained.

## 0.5.0 remote-first TV polish
TV movie catalogue uses more screen area by hiding global chrome until returning to categories. Adaptive poster proportions, visible focus outline, refresh, stable movie IDs, selection retention as pages arrive, deduplicated bounded artwork requests and cache, and foreground-only continuous paging. Stops at reported total or final page, with existing empty/repeat guards. Movie playback uses an immersive TV dialog and restores grid focus on exit. Phone retains previous list UI. Provider sorting, activation, stream behavior and TV layout require device testing.

## 0.5.1 Tamil-first TV identity
Tamil welcome and diaspora-friendly tagline, bilingual TV navigation and category guidance, gold-accented deep teal/maroon Tamil tiles, Tamil search/sort/play labels with English accessibility descriptions, and localized activation welcome. Original provider category names, English content, MAC, startup settings, paging and phone layout retained. This is targeted TV localization, not a complete Tamil translation. Physical TV font and layout checks are required.

## 0.5.2 Tamil tiger welcome
Cold launch displays a 2.6-second skippable original animated tiger GIF and gold வாழ்க தமிழ் text, with a separately bundled synthetic roar sound at reduced volume using media audio focus. Both welcome animation and roar can be disabled in Settings. The app then starts its saved authorized connection and startup mode; playback never intentionally overlaps the intro. All assets are original stylized graphics and synthesized sound, not a real tiger recording. Device sound and animation still require testing.

## 0.5.3 Branded opening screen
Replaces tiger GIF and roar with a silent, skippable 2.6-second opening screen. Add the approved original PNG as app/src/main/res/drawable/welcome_screen.png; the app preserves its full aspect ratio on TV and phone. Until that file is uploaded, a simple dark text-and-progress fallback is shown. The exact PNG has a static loading graphic. Existing portal, startup preferences and browsing behavior are unchanged. Device testing is still required.

## 0.5.4 Google TV dashboard polish
Black, red and gold dashboard palette matching the bundled opening artwork, wider one-line settings control, concise bilingual labels, fixed-height label rows with autosizing on API 26+, and gold-focused category tiles. Phone layout and all catalogue, sorting, remote key, authentication and playback logic retained. Physical display checks still required.

## 0.5.5 Mobile dashboard
Portrait-friendly multicolour two-column category cards with wrap-content bilingual labels and minimum touch area, Tamil welcome, dark gradient and gold active navigation. Uses Android's system font and Tamil fallback; no bundled custom font. Existing Google TV dashboard styling, portal configuration, movie catalogue and playback logic retained. Same universal APK, physical phone/TV tests pending.

## 0.5.6 Catalogue export
Dashboard and Settings include Pull channels & movies. Uses the authorized connected session, refreshes live names, pages through real movie categories sequentially, excludes series, exports UTF-8 CSV metadata and category status, and offers cancellation, Android share and Save CSV. No explicit credentials, commands, links or poster fields are exported. Names are sanitized for common URLs/MACs and spreadsheet formulas. Exports are bounded to 500 pages/category and 5000 overall and marked partial when interrupted or incomplete. Share last catalogue uses local cache, which Android can clear. No automatic ChatGPT connection or menu import. Phone/TV runtime testing required.

## 0.5.7 Tamil-only pull
Export now writes jb_tamil_catalogue.csv. Live API returns accessible channels and filters locally using Tamil-labelled genres, title/script, language metadata and a small Tamil channel-name list. Movie requests are limited to Tamil-labelled provider categories, with item filtering in mixed-language categories. No fallback to all movies. Unlabelled Tamil movies may be missed; metadata is not independently verified. Existing full browsing stays available. Old all-content exports are not offered by Share last catalogue.

## 0.5.8 Tamil-first TV dashboard
Virtual network packages and thematic shortcuts are matched against the current authorized channel names, genres and available language metadata. Provider order is retained within priority groups. Counts recalculate after connection/filters. TV settings uses a gear only. Movie categories and pagination remain provider-driven, mobile UI retained. Device MAC is entered and saved locally; no personal MAC embedded in public source. Physical TV verification required.

## 0.5.9 Tamil Shows
Separate Shows tab and dashboard shortcut. Discovers current Tamil show/serial/series VOD categories; popular show buttons search current provider results and never assume availability. Adds paged show/season/episode navigation with provider-returned commands and episode numbers, plus local account-scoped episode resume on reopening. Date-added sorting within returned pages; provider sorting requested across pages. Legacy VOD hierarchy and episode playback require real provider testing, no alternate access or authentication bypass. Existing live packages and movie lists retained.

## 0.6.0 TV startup stability
Precompute package membership once on the connection worker, avoid repetitive regex and UI counts, report connection stages, guard dashboard setup and prevent resume reconnect loops. Lower-memory splash decode. Saved MAC is preserved across updates; no subscriber MAC in source. Root cause not verified without device logs.

## 0.6.1 Google TV focus
Explicit focus targets on page/category transitions; first content tile, channel list, movie grid and episode list. Keep focus on the selected navigation tab while loading and move into content when available. Settings remains manually reachable by D-pad. Phone behavior unchanged. Physical remote verification pending.

## 0.6.2 Episode playback compatibility
Treat rows at episode depth as playable even if provider marks is_series. If command missing, request details using the selected provider episode ID within the authorized session and accept only matching provider-returned commands. No guessed stream URLs. More specific missing-command errors; physical portal playback remains to be tested.

## 0.6.3 Separate movie and show categories
TV shows, serials and series categories are excluded from movie language groups. Tamil show categories remain in Shows with a shortcut from Movies and defensive redirect. Movie selection counter reflects loaded movie rows, not unfiltered provider totals. No provider catalogue changes.

## 0.6.4 Smart Organize
Dashboard and Settings action refreshes current authorized TV genres, live channels and VOD category metadata, builds existing virtual Tamil package membership on a worker and shows category counts. Does not download every movie or episode or modify provider data. Preserves favourites, assigned MAC and playback history. Retains previous lists on network failure; previous genre labels used if genre refresh fails. Latest successful VOD category snapshot is a session-local fallback. Explicit movie-labelled collections retained, series categories separated; no Shows shortcut within movie categories. Physical-device and provider verification pending.

## 0.6.5 Front MAC selector
Front toolbar MAC ID dropdown opens a remote-friendly saved-profile chooser, with active identity and Add authorized MAC. Saved identities scoped to the locally configured provider URL, selected only by explicit user action, and stored on device. Switching reconnects through the existing authorized session flow with per-profile favourites. New TV installs prompt for a provider-assigned MAC instead of automatically generating one. No personal MACs or tokens committed to public source. Smart Organize retained; physical TV testing pending.

## 0.6.6 Tamil channel classification
Exclude Kuwait / KW KTV and Ethra variants from Tamil virtual packages and Tamil-only CSV, even when a shared KTV name or mislabelled category would otherwise match. Explicit Arabic-only language metadata is also excluded. Genuine Tamil KTV retained; other channels remain accessible in All TV. Smart Organize recomputes package membership.

## 0.6.7 Server Intelligence JSON
Mobile dashboard and Settings export bounded Tamil channel metadata, classifier decisions, category lists, first two VOD pages per category, up to five series hierarchy samples and three EPG samples. Only allowlisted metadata and field types, redacted text, presence flags for commands/artwork; no raw bodies, credentials, URLs or create_link calls. Explicit partial coverage, cancellation and timing. Share/save JSON. Existing CSV retained. Provider/device testing required.

## 0.6.8 Report-driven TV browsing
Based on sanitized provider report: retain all nine movie categories; sort Tamil category labels latest, 4K, collections, dubbed, service-labelled and CAM last, with no extra category. Compact four-column category layout and faster existing automatic TV pagination. Strong language/category exclusions for shared foreign network names and Tamil package search uses the shared index. Show artwork and description, horizontal season selector, compact episode grid with automatic paging and episode-number ordering within each returned page. Existing authorized episode resolution retained: no guessed parent playback commands or URLs; report lacks playable episode commands and actual playback still needs provider verification. All metadata remains dynamic and profile-scoped. Physical device verification required.

## 0.6.9 Mobile show fixes
Filter explicitly foreign-language titles in Tamil shows and shortcut search. Mobile show/episode cards use a two-column layout, compact MAC selector, and clear stale status on entering search/detail. Episode resolver checks bounded nested supported response containers and requires exact provider episode ID; false/null/zero command placeholders rejected. If no exact playable command exists, display match count and provider requirement instead of guessing a link. Playback of the reported episode remains unverified.

## 0.7.0 Intelligence Lab
Opt-in bounded in-memory capture and ZIP share/save. Sanitized API status, timing, allowlisted response field types, exact episode match diagnostics, Media3 playback states/errors/selected track formats, buffer durations, app memory snapshots and navigation keys. No raw HTTP bodies, account responses, URLs, credentials, system-wide logs or raw stream manifests. No extra server requests. Capture not persistent across process death. Device and actual playback validation pending.
