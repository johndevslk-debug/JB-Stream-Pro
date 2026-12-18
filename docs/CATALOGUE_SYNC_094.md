# JB Stream Pro 0.9.4 — candidate
Based on 0.9.1 player (not QA-only launcher). Ports 0.9.3 strict episode file matching and its fixture tests. No provider access or provider modification during CI.

Settings → Catalogue Sync shows original directory → private account-scoped page cache → Live TV / Movies / Shows / Serials. Manual refresh and optional hourly foreground/idle refresh; no stop or screen switch on success. Automatic retry throttled. VOD pages are revalidated on next browse after an explicit directory refresh; unchanged pages get a new timestamp without rewrite. Existing category policy remains unchanged. Account, resume and favourites survive.

LIMITS: no provider delta API assumed. No provider-wide crawl of every season or confirmed-deletion reconciliation, no out-of-scope content exposed, no OS-background service sync; failed refresh keeps the visible prior catalogue, but successfully fetched individual pages may still update. Episode mismatches are not declared fixed until genuine provider episode identity and playback pass. Cached session-independent responses remain account-scoped. Layout proof is an Android emulator capture, not a TCL hardware test. Future work: validated full paginated reconciliation, unclassified permitted catalogue review, persistent normalized DB, on-device profiling, and authorized end-to-end QA.

CI runs unit fixtures, builds Android APK, checks signature/package, captures actual native layout via instrumentation on an emulator. Debug signed build candidate only.
