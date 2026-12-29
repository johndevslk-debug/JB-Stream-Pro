#!/usr/bin/env python3
"""Summarise a JB Intelligence Lab ZIP: server timing, playback startup, buffering, errors.

Usage: python3 -I tools/analyze_capture.py jb_diagnostics.zip
"""
import csv, io, sys, zipfile

SLOW_API_MS, SLOW_START_MS = 2000, 4000
LIMIT = 5_000_000  # bytes read per CSV


def rows(z, name):
    if name not in z.namelist():
        return []
    with z.open(name) as f:
        text = f.read(LIMIT).decode("utf-8", "replace")
    out = []
    for r in csv.DictReader(io.StringIO(text)):
        details = dict(p.split("=", 1) for p in (r.get("details") or "").split(";") if "=" in p)
        out.append((r.get("event") or "", details))
    return out


def number(d, key):
    v = d.get(key, "")
    return int(v) if v.isdigit() else None


def stats(values):
    s = sorted(values)
    return "n=%d median=%dms worst=%dms" % (len(s), s[len(s) // 2], s[-1])


def report(path):
    with zipfile.ZipFile(path) as z:
        api, playback = rows(z, "api.csv"), rows(z, "playback.csv")
    timing, bad, startup, buffering, errors, findings = {}, {}, [], [], {}, []
    for event, d in api:
        code, ms = number(d, "http"), number(d, "ms")
        if code is not None:  # one "http=" row per request
            if ms is not None:
                timing.setdefault(event, []).append(ms)
            if code >= 300:
                bad[(event, code)] = bad.get((event, code), 0) + 1
    previous = ""
    for event, d in playback:
        # The buffer_end logged right after "ready" is the initial load, not rebuffering.
        initial, previous = previous == "ready", event
        if event == "ready" and number(d, "startup_ms") is not None:
            startup.append(number(d, "startup_ms"))
        elif event == "buffer_end" and not initial and number(d, "duration_ms") is not None:
            buffering.append(number(d, "duration_ms"))
        elif event == "player_error":
            name = d.get("name", "unknown")
            errors[name] = errors.get(name, 0) + 1
    out = ["SERVER REQUESTS"]
    for event, values in sorted(timing.items()):
        out.append("  %s: %s" % (event, stats(values)))
        if sorted(values)[len(values) // 2] >= SLOW_API_MS:
            findings.append("Slow server response: " + event)
    out += ["  HTTP %d on %s x%d" % (code, event, n) for (event, code), n in sorted(bad.items())]
    out.append("PLAYBACK")
    out.append("  startup: " + (stats(startup) if startup else "not observed"))
    out.append("  rebuffering: " + (stats(buffering) + " total=%dms" % sum(buffering) if buffering else "not observed"))
    out += ["  error %s x%d" % item for item in sorted(errors.items())]
    if startup and sorted(startup)[len(startup) // 2] >= SLOW_START_MS:
        findings.append("Slow playback start")
    if buffering:
        findings.append("Rebuffering observed: check network and stream bitrate before changing buffers")
    if errors:
        findings.append("Player errors observed")
    if bad:
        findings.append("Server returned non-success HTTP status")
    out.append("FINDINGS")
    out += ["  " + f for f in findings] or ["  Nothing over thresholds in this capture"]
    return "\n".join(out)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    print(report(sys.argv[1]))
