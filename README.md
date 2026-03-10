# History DB — Burp Suite Extension

Persistent HTTP history for Burp Suite Community Edition. Logs all traffic to a SQLite database so your history survives across sessions.

## Features

- **Project-based storage** — Create/open `.burpdb` files to organize history
- **Full HTTP logging** — Captures requests, responses, headers, and bodies from all Burp tools
- **Search & filter** — Wildcard search across URLs, methods, status codes, headers, and notes
- **Repeater tab persistence** — Save and restore Repeater tabs with your project
- **Export to JSON** — Export your history for external analysis
- **Import proxy history** — Pull in existing Burp proxy history

## Build

Requires Java 17+.

```bash
./gradlew build
```

The extension jar is output to `build/libs/burp-community-project-history-all.jar`.

## Install

1. Build the jar (or grab a release)
2. In Burp Suite, go to **Extensions → Add**
3. Select the jar file
4. A new **History DB** tab will appear

## Usage

1. Click **New Project** or **Open Project** to set up a `.burpdb` file
2. Browse the web — all traffic is logged automatically
3. Use the search bar to filter entries
4. Right-click entries to send to Repeater, add notes, copy URLs, or export