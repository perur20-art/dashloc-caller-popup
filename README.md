# Dashloc Caller Popup (Android)

When a Google / Dashloc IVR call rings on the dealer's phone, this app:

1. notices the call is from the IVR number,
2. opens the Dashloc app and refreshes **Call Leads**,
3. reads the newest customer number,
4. looks it up in the phone's contacts,
5. shows a popup with the **name (or "New number")**, the number, and buttons: Call back, WhatsApp, Save contact.

The app has **no internet permission**. Nothing leaves the phone.

## 1. Get the APK (no coding needed)

**Option A: GitHub (easiest)**
1. Create a free account at github.com and a new private repository.
2. Upload everything in this folder (keep the `.github` folder).
3. Open the **Actions** tab > **Build APK** > **Run workflow**.
4. After about 5 minutes, open the finished run and download **DashlocCallerPopup-apk** (it contains `app-debug.apk`).

**Option B: Android Studio**
1. Install Android Studio, choose **Open**, select this folder, let it sync.
2. Menu **Build > Build APK(s)**. The file is in `app/build/outputs/apk/debug/`.

Copy `app-debug.apk` to the dealer's phone and open it (allow "install unknown apps" if asked).

## 2. Set up on the dealer's phone (one time, 5 minutes)

Open **Dashloc Caller Popup**. Work through the buttons from top to bottom until every line shows a tick:

1. **Allow phone, call log and contacts**: tap Allow on all.
2. **Allow display over other apps**: switch it on.
3. **Turn on the accessibility service**: find *Dashloc Caller Popup* and switch it on.
   If the switch is greyed out (Android 13+): Settings > Apps > Dashloc Caller Popup > menu (3 dots, top right) > **Allow restricted settings**, then repeat step 3.
4. **Choose the Dashloc app**: picked automatically if the app's name contains "Dashloc"; otherwise choose it from the list.
5. Enter the **IVR number** that shows on the phone when a Google call rings (look in the phone's call log). The saved-contact-name word defaults to `dashloc`; if the IVR number is saved with that word in the name, it is detected automatically.
6. Tap **Save numbers**.
7. Set the app's battery usage to **Unrestricted** (Settings > Apps > Dashloc Caller Popup > Battery) so Android doesn't stop it.

## 3. Test

- **Test now** button: pretends a call is ringing. The app opens Dashloc, reads the top lead and shows the popup.
- Then make a real test call to the Google number and watch the popup while the phone rings.

## Things to know

- It works while the phone is **unlocked**. On a locked screen Android won't let any app open Dashloc.
- Popup timing: normally 3 to 6 seconds after the ring starts. The phone's ringing screen may shrink to a banner while Dashloc opens; tap **Answer** on that banner.
- It reads only the Dashloc app's screen, only during a lookup.
- If Dashloc changes its Call Leads screen, the app may stop finding numbers. Fix: update `LeadParser.java` (the rules that recognise a number and a time).
- Android only (no iPhone).
- Check Dashloc's terms of use before using this at scale; the app reads the dealer's own Dashloc screen on the dealer's own phone.

## Project layout

- `LeadParser.java`, `PhoneNumbers.java`: logic with no Android parts, covered by `tests/run.sh` (needs only a JDK).
- `CallReceiver.java`: detects the IVR call.
- `DashlocReaderService.java`: opens Dashloc, refreshes, reads the number.
- `CallerPopup.java`: the popup. `ContactLookup.java`: contact match. `MainActivity.java`: setup screen.
