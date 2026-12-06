# Neon Purple concept: analysis and implementation

## What the reference shows

The supplied `original-f4d7c5d9c9335a2709e2d1d82913e165.webp` is a two-screen mobile calendar concept.

Screen 1, Today:
- near-black navy surface with a low-contrast violet wash in the corner,
- avatar plus two-line greeting, notification bell,
- a `Today / Now` pair with date and live clock,
- full-width search field,
- `Upcoming event` hero card with a logo tile, status pill, time range and two action chips,
- `My tasks 16` with a `See all` link and checkbox rows,
- five-slot bottom bar with a raised violet add button.

Screen 2, Calendar:
- Day / Week / Month segmented control,
- Monday-first week strip (Mon 23 to Sun 29) with the selected day in violet,
- hour gutter and timeline with rounded event cards, colored left bars and a three-dot action,
- a highlighted `Large free slot` band with a `Schedule an event` button,
- the same bottom bar with Calendar selected.

Palette read from the image: background `#0B0A12`, surfaces `#171530`, primary violet `#6A5AE0` to `#8B7CF6`, secondary pink `#EF5DA8`, tertiary coral `#F25C6C`, primary text near-white, secondary text muted lavender.

## Design Read

Reading this as a companion-app dashboard for someone checking their day at a glance, in the supplied Neon Purple visual language, dial ENERGY 2 / RHYTHM 2 / MOTION 1. The reference is the owner's explicit direction, so the violet pair and dark surfaces are identity decisions, not defaults.

## Why each technique is here

- Dark base: calendar data is read in low light and event color bars need a dark ground to stay distinguishable.
- One violet gradient: reserved for the selected day, the add button and the primary CTA, so it marks the one action that matters on each screen.
- Pink and coral: event family colors, tied to real calendar events through `CalendarThemes.familyFor(title)`, not decoration.
- Radial corner wash: separates the app from system screens without tinting every card.
- Raised center add button: puts task creation at the thumb without shrinking the four navigation targets.
- Hour grid and absolute event blocks: time is spatial on the Calendar screen, so position carries the information a list would lose.
- Free-slot CTA: points at a real gap between meetings and opens the system event editor with that time prefilled.
- Initial avatar and calendar glyph: honest placeholders. No profile photo or invented brand mark was generated.
- White check notification glyph: Android requires a small icon for any notification. A plain check states the reminder's subject without inventing a logo.

## Where it lives

| Concept element | Implementation |
| --- | --- |
| Palette and event families | `ui/theme/CalendarThemes.kt` (`neonPurple`) |
| App color scheme bridge | `ui/theme/Theme.kt` |
| Theme picker entry | `ui/ThemeActivity.kt` |
| Greeting, search, hero card, tasks | `ui/app/TodayScreen.kt` |
| Mode switch, week strip, month grid, timeline | `ui/app/CalendarScreen.kt` |
| Timeline geometry | `ui/app/TimelineLayout.kt` |
| Bottom bar, gradient, chips, field, avatar | `ui/app/NeonDesign.kt` |
| Screen shell and background | `ui/app/AppShell.kt` |

## Task rows

`NeonTaskCheckbox` is the single checkbox used on both Today and Notes. A 22dp rounded square fills with the reserved violet accent when done, so completion reads the same wherever tasks appear. The 44dp hit box keeps the target thumb-sized. Finished rows drop to 0.35 alpha and strike the title: that carries the "finished" state without adding another color. Archive and Restore are icon actions on the row itself, so a task can leave the active list without being deleted. All actions use theme tokens; no second palette is introduced.

Priority stays out of the color system: High and Low use the labelled Priority High and Low Priority glyphs, and Normal shows nothing. That keeps the violet accent exclusive to completion and the one primary action. The same rounded-square checkbox ticks off steps inside an expanded row, so a checklist reads as part of the same task rather than a second component. Search reuses the one search field with a task-specific hint, and the sort switch is a plain text button rather than another chip in the already long filter strip.

Status and list are separate questions, so they get separate chip rows instead of one merged set of ambiguous labels. "Inbox" is a text label for a blank list, not a new color or badge. Repeat rules appear as plain text in the detail line because a glyph would add a fourth meaning to an already busy row. Undo lives in the snackbar because it is a temporary action, not a persistent control: it never adds another button to the task row.

Manual ordering reveals its up and down arrows only while manual sort is active. Adding them to the default row would give every task two controls nobody needs. History is its own filter rather than a second sort of the Completed view, so the word says what the list contains: a chronological log with the completion date on each entry. The same date is appended to finished rows everywhere, making the state readable without relying on the dimming alone.

## Tasks widget

The widget answers one question: what is left today. Active tasks come first and completed ones follow, dimmed and struck through, so a glance lands on the next action instead of a mixed list. The header count and the ten-segment progress track are the only emphasis on the surface. The violet accent marks exactly two things, the checked box and the progress already made, matching its role in the app.

Every color comes from `WidgetThemeHelper` reading the shared `CalendarTheme`, so the three earlier looks plus Glass and Auto apply without a second palette or a widget-specific theme. The preview vector uses the Neon Purple tokens as a real sample of that look. The widget has no decorative stripe, badge, glow or illustration: each row is only a checkbox, a title and its detail line. The short-height layout drops detail rather than clipping it, and an explicit `+N more` preserves the boundary between the widget and the full list.

## Real data, no placeholders

Counts, task rows, event titles, times, dots and the free slot all come from `CalendarRepository`, `TaskRepository` and `CalendarVisibilityRepository`. The greeting name is set by the user in Profile and defaults to a generic greeting, so no account identity is read or invented. The daily reminder counts the same tasks Today shows. Empty, loading, permission-denied and error states are present on Today and Calendar; Notes has per-filter empty states plus loading and DataStore error states.

## Verification

`./gradlew assembleDebug testDebugUnitTest` compiles the app and runs the unit suite, including `TimelineLayoutTest` for range, lanes, free-slot selection and past-time exclusion. No Android device or emulator image is available in this environment, so interactive click-through was not run; behavior was verified by code inspection and by unit tests around the pure timeline logic.
