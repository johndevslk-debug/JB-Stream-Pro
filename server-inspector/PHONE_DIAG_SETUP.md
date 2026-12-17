# JB Phone Diag 6.1 — private ChatGPT test bridge

This independent debug app retains local Media3 diagnostics and optional manual external MPV. The new bridge allows the existing ChatGPT GitHub connector to exchange limited diagnostic requests with the foreground Android test screen. This is not a custom MCP plugin, screen sharing, Android remote administration or an OpenAI API client.

## Pairing (once per session)
1. Create a dedicated **private** GitHub repository, initialize it with a README on main, and grant the ChatGPT GitHub connector access to it.
2. Generate a fine-grained GitHub personal access token restricted to this single repository, with Contents read/write permissions and a short expiration. Do not paste this token into ChatGPT or a repository. Do not use the public JB-Stream-Pro repository for diagnostic commands.
3. Install the separate JB Phone Diag 6.1 debug APK. Configure your provider-authorized account locally and open STREAM / CODEC / SEEK TEST. Scroll to the bridge.
4. Enter repository owner/name, branch and token; enable bridge and approve the notice. The app checks repository privacy, creates a random session ID and writes jb-phone-diag/report.json. Keep the screen in foreground.
5. Copy only the session ID and tell ChatGPT the repository, branch, and session ID. ChatGPT can read/write the relevant JSON files through its existing GitHub connection. Device approval is required for each request. Disconnect when finished; leaving the screen also disconnects. The token is not persisted.

## Command contract
Write or update jb-phone-diag/command.json on the paired repository branch.
Every request must contain schema=1, the exact current session_id, a unique command_id consisting of 8–64 ASCII letters/numbers/underscore/hyphen, action from the allowlist, and expires_at_ms (current Unix epoch milliseconds plus at most 5 minutes, generated at command time). The phone rejects stale and repeated commands. The bridge now verifies an initial private report write before confirming connection. The phone displays sanitized GitHub HTTP failure status. Limit: 30 accepted command IDs per session.

Actions:
- status: local confirmation, then reports ready or testing.
- run_sample: local confirmation, then runs a single official built-in Media3 diagnostic on the locally assigned provider profile. sample_type: 0 Tamil live, 1 Tamil movie, 2 Tamil episode, 4 Tamil 4K movie. sample_index: 1–10; vod_page: 1–5; seconds: 30, 60 or 120. No direct URL, arbitrary commands, account switching, bulk crawling or external app launching via bridge.
- stop_test: local confirmation, stops a remote-requested test if active.
- pause, resume, seek_forward (30s), seek_back (10s), next_audio, inspect_state: local confirmation; available only while an approved remote-requested Media3 test has an active player. A report indicates the request was made, not necessarily completed; read player state/position and final diagnostic results. Pause does not extend the approved playback time budget. Disconnect stops the remote-requested test.

Example fields (replace example values before sending):
```json
{"schema":1,"session_id":"PAIRING_SESSION_ID","command_id":"unique_test_001","action":"run_sample","sample_type":0,"sample_index":1,"vod_page":1,"seconds":30,"expires_at_ms":0}
```

Read jb-phone-diag/report.json. Match session and command ID. State ready, running, finished, denied, expired, rejected or could_not_start describes actual phone response. Stop test results include stop_command_id. Reports are deliberately limited to numeric metrics, booleans, a small MIME allowlist, and fixed status strings. No account/MAC, links, raw catalog names, captions, file contents, tokens, server response bodies, or device identity are published. The local export remains available; report upload errors do not imply playback failure. GitHub keeps commit history; keep the dedicated repository private and delete it when no longer needed. Publishing is not a confirmation that the physical device test succeeded.

MPV remains manual (external app). The bridge disconnects when the test screen loses foreground, including during MPV. It never controls external MPV or claims external playback metrics. Android and provider compatibility require testing with an authorized account. Do not retry denied access or bypass any restrictions.

No new paid AI API required; GitHub access and the existing ChatGPT GitHub connector are prerequisites. Debug signing is for testing only.
