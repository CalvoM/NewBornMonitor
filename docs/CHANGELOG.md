# Changelog

Write release notes for parents and caregivers. Use plain language and explain both what changed and why it helps. Name the feature families will recognize, describe the visible result, and include any step they need to take. Leave out internal implementation details unless they change how someone uses the app.

Before pushing a `vX.Y.Z` tag, add a `## [X.Y.Z] - YYYY-MM-DD` section with the release notes. Keep the sections that apply; remove empty sections and template prompts. Make each bullet specific enough that someone can understand the change without knowing the code or issue number. The GitHub release workflow reads this file from `docs/CHANGELOG.md` and publishes the matching version section.


## [1.1.4] - 2026-12-31

### What's new
- Optional activity reminders can gently prompt you to consider a feed, sleep, or diaper check after time has passed since the last logged activity.
- Reminder intervals can be adjusted separately for each baby, or switched off. Reminders do not repeat until the related activity is logged again.

### Important notes
- Reminder intervals are editable check-ins, not a medical schedule. Follow your baby’s cues and care plan.

## [1.1.3] - 2026-12-31

### What's new
- Bottle feeding logs let you record formula or pumped milk, the amount in mL or oz, when the bottle was fed, and optionally when pumped milk was expressed.
- Breastfeeding and sleep sessions now support optional notes when saving or later from history.

### Improvements
- Bottle feeds appear with breastfeeding in Feeding history, the timeline, and daily feed counts.

### Important notes
- Web sync for Bottle feeds and the new notes requires a backend that supports the updated sync fields and Bottle record type.

## [1.1.2] - 2026-12-30

### What's new
- Update prompts show the complete release notes, including headings, lists, and links. Long notes can be scrolled so important details are not cut off.

### Improvements
- Each GitHub release now publishes curated notes for that version, and the app shows the same notes in its update prompt.

### Important notes
- When installing an APK update, Android may ask you to allow NewBornMonitor to install apps. Follow the Android prompt to continue.
