# Talking Alarm: design

An Android alarm clock that says the time out loud. "Talking Alarm" is the name for now.

Personal, sideloaded app. English only. Built to be extended later.

## Devices and stack

- Realme 6 and Redmi Note 10 Pro Max. `minSdk 26`, `targetSdk 36`, compile SDK 37.1.
- Kotlin, Jetpack Compose, Material 3.
- `AlarmManager.setAlarmClock()` for alarms and reminders (exact, not throttled in idle).
- Foreground service plus full-screen activity for ringing.
- Android `TextToSpeech`; `MediaPlayer` for tunes, device ringtones and beeps.
- Room for alarms, DataStore for settings.
- Built on GitHub Actions; `scripts/build-local.sh` is the fallback.

## Look

Reference: [design/themes.webp](design/themes.webp). It shows the theme colours and style only. Its tabs and layout are not a specification; the Screens section is.

| Theme | Background | Card | Text | Accent |
|---|---|---|---|---|
| Sunrise (light) | `#FFF8F0` | `#FFFFFF` | `#1F1B16` | `#B84A00` |
| Midnight (dark) | `#0E1320` | `#1A2133` | `#E8EAF2` | `#FFB454` |
| Pure black | `#000000` | `#121212` | `#EDEDED` | `#FFB454` |

- Theme setting: System (default, Sunrise or Midnight), Sunrise, Midnight, Pure black.
- The ringing screen is always dark, with very large time digits.
- Material You is not part of this build.

## Screens

Bottom tabs: **Alarm, Reminders, Timer, Stopwatch**. The top bar has "say the time now" and Settings.

- **Alarm:** next alarm, cards with time, repeat summary and switch. Add button. Tap to edit; delete from the editor.
- **Editor:** time, repeat, label, sound (talking, ringtone, beep), ringtone picker, phrase order, volume, gradual increase, vibrate, snooze length.
- **Reminders:** list of spoken chimes, each with interval, time window, days and a switch.
- **Timer**, **Stopwatch**.
- **Ringing:** time, label, Snooze button, swipe to stop.
- **Settings:** theme, silent/DND/call behaviour, button action, retry policy, upcoming-alarm notice, reminder hours.
- **Phone setup:** notifications, exact alarms, full-screen alarms, battery, autostart, installed voice, test ring.

## Behaviour

| Topic | Rule | Default (configurable) |
|---|---|---|
| Speech | Time first, then label; per-alarm switch for label first. No label: time only. The label is spoken exactly as typed. | "It's 2 PM. Wake up." |
| Talking sound | Voice over a quiet tune, repeated | every few seconds |
| Volume | Per alarm; alarm stream set while ringing, then restored | |
| Gradual increase | Per alarm | off |
| Snooze | Per alarm | 10 min |
| Ignored alarm | Ring, retry, then a "missed alarm" notification | 3 rings in total, 5 min apart, 1 min each |
| Upcoming alarm | Notification with "Turn off" for that occurrence only; repeats stay on | 30 min before |
| Swipe | Stops | |
| Power or volume button | Snooze, stop, or nothing | snooze |
| Silent and DND | Separate settings for alarms and reminders | alarms ring, reminders quiet |
| Calls | Separate settings | alarms vibrate with a quiet beep, reminders quiet |
| Reminders | Every 5, 15 or 60 min inside a time window; speak once, no ringing screen | 9 AM to 6 PM |
| Time format and zone | Follow the phone | |

## Repeats

Once on a date; daily; chosen weekdays; every N days from a start date; monthly nth weekday (1st to 4th, or last) and monthly date. A month without the date is skipped.

## Edge cases

- Times are local wall-clock times. A time skipped by a clock change rings at the next valid minute; a repeated time rings once.
- Alarms are rescheduled after reboot, app update, time change and time-zone change.
- Alarms must ring after reboot before the first unlock: keep data in device-protected storage.
- If speech fails or is not ready within 3 seconds, play the beep. An alarm is never silent because of the voice.
- Alarms due in the same minute share one ringing screen; both labels are spoken; one swipe stops both.
- An alarm beats a reminder due in the same minute.
- The power button cannot be read directly. "Screen turned off while ringing" counts as the press; keep the screen on so a timeout does not trigger it.
- A force-stopped app cannot ring. Android limitation; say so on the Phone setup screen.
