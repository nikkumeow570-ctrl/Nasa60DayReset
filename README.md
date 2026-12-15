# Nasa's 60-Day Reset — Android app

Native Android app (WebView shell + bundled offline web app) with:
- Modern light/dark design with a "Now" card, water ring and chat-style AI coach
- Notification buttons: Done, +250 ml and Snooze 10 min (no need to open the app)
- Real system alarms for every reminder (work with app closed / phone asleep / after reboot)
- Home-screen widget (+250 ml water, Mark Done) that stays in sync with the app
- Pan 40 35-minute timer notification, Gemini AI coach, trackers, CSV/backup export via share sheet

## Get the APK
1. Create a new GitHub repo and push this folder's contents to `main`.
2. Open the repo -> **Actions** -> "Build 60-Day Reset APK" (runs on every push).
3. Download the APK from either:
   - **Releases** (right side of repo home) -> `Nasa-60Day-Reset.apk` (direct download on your phone), or
   - the run page -> **Artifacts** -> `Nasa-60Day-Reset-APK` (zip containing the APK).
4. On the phone, open the APK and allow "Install unknown apps" when asked.

## First run
- Allow notifications. Long-press home screen -> Widgets -> 60-Day Reset.
- Open the app once so reminders sync to the widget and alarms.
- Your data lives inside the app; use Progress -> JSON Backup before uninstalling.

The web app lives in `app/src/main/assets/index.html`.
