# Play Console: ready-to-paste answers

App: **MoneyTracker** · package `in.amrahul.moneytracker` · personal developer account · SMS permissions declared.

## 1. Create app
- App name: `MoneyTracker`
- Default language: English (United States)
- App or game: **App** · Free or paid: **Free**
- Declarations: tick Developer Program Policies and US export laws.

## 2. App content (Policy › App content)

### Privacy policy
`https://github.com/RAHUL1115/MoneyTrackerKMP/blob/release/play-dashboard/PRIVACY.md`

### Ads
**No**, my app does not contain ads.

### App access
**All functionality is available without special access.** (No accounts or logins. The optional passcode is set by the user.)

### Content rating (IARC questionnaire)
- Category: **All other app types** (utility / productivity).
- Violence, sexuality, language, controlled substances, gambling, horror: **No** to all.
- Do users interact or exchange content? **No.**
- Does the app share the user's current location with other users? **No.**
- Does the app allow purchases of digital goods? **No.**
- Expected result: **Everyone / PEGI 3**.

### Target audience and content
- Target age: **18 and over** only.
- Could the app unintentionally appeal to children? **No.**

### News app
**No.**

### Data safety
Review the [Data safety form](https://support.google.com/googleplay/android-developer/answer/10787469) for the Play bundle and all active versions on Play. Do not automatically reuse a previous “No” answer.
- Transactions, account records, bank SMS processing and approximate entry tags are local by default. The Play edition has no user accounts, analytics, advertising SDK or GitHub updater.
- Exchange-rate requests go to api.frankfurter.dev over HTTPS with currency codes. The provider also sees the network IP address.
- Check the speech service fallback (it may use online recognition), coordinates handed to a user-selected map app and user-directed backups, exports and folder sync. Review applicable collection and sharing exemptions separately. Do not claim that no data ever leaves the device.
- Explain local deletion and exported file retention as described in the privacy policy. The optional dashboard serves financial records over unencrypted HTTP. Do not claim all traffic is encrypted. Review the [User Data policy](https://support.google.com/googleplay/android-developer/answer/10144311) before submission.

### Government apps
**No.**

### Financial features
Complete the [financial features declaration](https://support.google.com/googleplay/android-developer/answer/13849271). Choose personal budgeting if available, otherwise describe it under **Other**. MoneyTracker records income, expenses and budgets. It does not process payments or provide loans, trading, investments or financial advice.

### Health
**No** health features.

### Permissions declaration form (SMS)
- Core functionality: **SMS-based money management**.
- Permissions: `READ_SMS`, `RECEIVE_SMS`.
- Description (paste):

  > MoneyTracker is a personal budget and expense tracker. Its core feature, "Bank SMS detection", reads payment messages from the user's bank and card issuers as they arrive (RECEIVE_SMS) and lets the user import recent ones (READ_SMS) so that income and expenses are recorded automatically: amount, account and category are suggested for the user to confirm. The feature is off by default; a prominent in-app disclosure explains what is read and why before Android's permission prompt. Messages are parsed only on the device and message content is never uploaded (exchange-rate requests contain only currency codes) or shared. Non-financial messages are ignored, and users can block senders or words.

- Demo video (30–60 s, unlisted YouTube link). Record on a phone with a bank SMS:
  1. Open More › Bank SMS › Bank SMS settings.
  2. Turn on **Detect bank SMS**; show the in-app disclosure dialog, then Android's permission prompt.
  3. Receive (or send yourself) a bank-style SMS; show the "Spent ₹…" notification.
  4. Open **Detected SMS**, review the suggested entry, Save; show it in the Daily list.
  5. Show **Import SMS** adding older bank messages.

### Foreground service and location
Version code 65 restores the optional local dashboard. Complete the [foreground service declaration](https://support.google.com/googleplay/android-developer/answer/13392821) for specialUse. Explain that the user starts a local server for their browser session and that deferring or interrupting it prevents viewing and editing entries. Show Start, the persistent notification, the browser session with sample data, and Stop in the demo video.

Optional entry location uses foreground approximate location only. The Play manifest removes precise location. Review the [location declaration requirements](https://support.google.com/googleplay/android-developer/answer/17033915) if another active version still requests precise access.

## 3. Store presence
- Main store listing: title, short and full description from `fastlane/metadata/android/en-US/`.
- App icon: `fastlane/metadata/android/en-US/images/icon.png` (512 × 512).
- Feature graphic: `.../images/featureGraphic.png` (1024 × 500).
- Phone screenshots: `.../images/phoneScreenshots/1_daily.png` … `6_detected.png` (1080 × 2137, retaken 2026-11-05 at Galaxy S24 size and density with the status and navigation bars trimmed to fit Play's 2:1 limit; made-up demo data). Regenerate with `DemoData.kt` (see its header) if the UI changes.
- App category: **Finance**. Tags: budget, expense tracker, personal finance.
- Contact email: required (shown publicly). Website: `https://github.com/RAHUL1115/MoneyTrackerKMP`.

## 4. Releases
1. **Internal testing** first: upload the `play-bundle` AAB from the dashboard branch’s manual CI run. It is built from the `play` build type, which leaves out the app's own updater and its install permissions (Play policy: Play updates the app); never upload a bundle built from `release`. For an existing listing, check the registered upload certificate and confirm version code 65 has not been used. **For a new listing only**, set up app signing with **your own key** (App integrity › App signing › "Use a different key" › export and upload the release keystore with Google's PEPK tool). Don't accept the Google-generated key: Play installs would then be signed differently from the GitHub/F-Droid APKs, and users couldn't update across them. This can't be changed later.
2. **Closed testing** (required for personal accounts created after Nov 2023): at least **12 testers** opted in for **14 consecutive days**. Add them by email list or Google Group and share the opt-in link.
3. Then **Apply for production** on the Dashboard; answer the questions about the closed test.
4. Each later release: bump `versionCode` (+1) and `versionName`, add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`, tag `v<versionName>`.

## 5. Things that commonly cause rejection
- SMS declaration without a clear video, or without the disclosure shown before the permission prompt.
- Store text naming another app's brand prominently. "Import .mmbak backups" is fine; don't put "Money Manager" in the title, short description or graphics.
- Missing or unreachable privacy policy link.
