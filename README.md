# Solo Levelling

An Android app for building an early-morning routine: a wake alarm that moves earlier in steps, a short daily habit list, and locks on the apps that waste your time.

Android 8 or newer. No account, no ads, no internet permission. All data stays on the phone.

## What it does

- **Sleep steps.** Wake time moves from 5:30 to 4:00 AM in 30-minute steps, one a week, with 7 hours of sleep every night. "Repeat this week" pushes the later steps back.
- **Wake alarm.** Follows the current step. No snooze.
- **Daily habits.** Lights out, wake time, Bible, exercise and Instagram time, plus any you add. Bible and exercise have a minimum version for bad days, and the app warns you before you miss twice in a row.
- **App locks.** Pick apps and give each a daily limit. At the limit the app is covered until the next day. Locks can also run from lights out until Bible and exercise are marked.
- **No giving in.** Stricter lock settings apply at once. Looser ones start the next day.

## Install

Download the APK from [Releases](../../releases), open it on the phone and allow the install. Then turn on the permissions listed in the app's Setup tab.

| Permission | Why |
|---|---|
| Notifications, full-screen alarm | Wake alarm and evening reminders |
| Usage access | Counts minutes and sees when a locked app opens |
| Display over other apps | Shows the lock screen |
| Unrestricted battery | Keeps the alarm and locks running |

If a permission is greyed out, open App info, tap the three dots and choose "Allow restricted settings".

## Limits

- Early version: not yet tested across phone models.
- A locked app's website still opens in a browser unless the browser is locked too.
- The locks are for self-control, not parental control. Turning off a permission or uninstalling the app removes them.
- The start date (29 Dec 2026), sleep steps and exercise counts are set in the code: `Plan.java`, `Store.java` and `assets/index.html`.

## Build

Needs Windows with Android Studio, SDK platform 35 and build tools 35.0.0. There is no Gradle and there are no dependencies.

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1
```

The first build creates a signing key in `signing/`. Keep it private and backed up: updates only install over an app signed with the same key. Git ignores that folder.
