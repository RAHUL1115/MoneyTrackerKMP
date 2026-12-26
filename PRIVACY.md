# Privacy policy

_Last updated: 26 December 2026_

MoneyTracker stores your financial records on your phone. We do not operate a cloud account service, run ads or use analytics. The Google Play edition uses Google Play for updates, requests approximate location only and has no web dashboard.

## Exchange rates
If you add other currencies (for example a dollar account), the app asks api.frankfurter.dev, a free open-source service that publishes the European Central Bank's daily reference rates, for today's rates: once a day when you open the app, and whenever you tap Update now. If you have no other currencies, nothing is requested. The request contains only your currency codes (for example INR and USD). Like any web request it reveals your IP address to that service. To stop the daily check, turn off Settings › Money › Other currencies › Update automatically; you can still type rates by hand. Entries you already saved keep the rate they were entered with.

## App updates
The version downloaded from GitHub (not the Google Play version, and not one installed by an app store) can update itself. Once a day when you open the app, and whenever you tap Check now, it asks github.com (api.github.com) for MoneyTracker's newest release. The request contains nothing about you, your entries or your accounts; like any web request it reveals your IP address to GitHub. When there is a newer version, the app downloads it from GitHub, on Wi-Fi only unless you allow mobile data, and checks it before offering it: the file must match the release's checksum and be signed with the same key as the installed app, or it is deleted. It installs only when you tap Install. To stop the daily check, turn off Settings › Help & about › App updates › Check for updates (More › About › App updates in the classic layout).

## Web dashboard (outside Google Play only)
If you turn on More › Web dashboard (Settings › Web dashboard in the new layout), the phone serves a web page to computers on the **same Wi-Fi network**, so you can see and edit your entries in a browser. The page and your data travel only between your phone and that computer over your local network; nothing goes to the internet, to us or to anyone else. The phone listens only on its Wi-Fi (or hotspot) address, refuses requests from outside the local network, and the page loads nothing from the internet.

You can set a password, which is stored on the phone only as a salted hash; after 5 wrong tries a computer has to wait a minute, and a computer is signed out after 30 minutes idle. Without a password, anyone on the same Wi-Fi who knows the address can open it, so set one on shared or public Wi-Fi. The connection is plain HTTP inside your network, like most home devices, so other people on an untrusted network could watch the traffic: use it on Wi-Fi you trust. The dashboard runs only while you have it on, shows an ongoing notification, and stops by itself after the time you choose (30 minutes by default) with no visits, or when the phone leaves the Wi-Fi.

## What the app stores
Everything you enter (accounts, entries, categories, budgets, notes, tags, receipt photos, settings) is stored only in the app's private storage on your phone. Daily automatic snapshots are kept there too (the last 10).

When you export or share a backup, CSV or Excel file, it goes where you choose in the system file picker or share sheet. Backups may include sensitive financial records. If you choose a **backup folder**, the daily and manual backups are also saved there (newest 10 kept). Like any file in that folder, other apps that can open the folder, and a cloud app that syncs it, can read those backups; pick a folder you trust.

The app is excluded from Android's cloud backup, so nothing is copied to your Google account. When you set up a new phone by copying directly from the old one (cable or Wi-Fi), Android 12 and later may bring the app's data across; otherwise, export a backup file and restore it on the new phone (More › Backup & security › Backup & restore).

Uninstalling the app deletes its data, except files you exported.

## Permissions
Android grants some permissions automatically. MoneyTracker asks for SMS, location, microphone and notification access when you use the corresponding features.

| Permission | Used for |
|---|---|
| Internet, network state | The daily exchange-rate update when you use other currencies (can be turned off; the request contains currency codes and nothing else), the daily app-update check with GitHub (GitHub version only, can be turned off), and the optional local Wi-Fi dashboard outside Google Play. Network state tells whether you're on Wi-Fi, so updates don't download on mobile data unless you allow it. |
| Install apps | Installing MoneyTracker's own updates when you tap Install (GitHub version only; not in the Google Play version). It installs nothing else. Android asks you once to allow it. |
| Foreground service, keep awake | Keeping the optional web dashboard running with a notification outside Google Play. |
| Location (approximate on Play, precise or approximate elsewhere) | Attaching where you were to a new entry, when "Save location" is on. Only latitude and longitude are saved with that entry; there is no background location. |
| SMS (receive and read) | Bank SMS detection, when turned on, and "Import SMS": bank messages are read on the phone to suggest entries; other messages are ignored. Messages are never uploaded, shared or sent anywhere. |
| Notifications | Daily reminder, quick-add notification, detected-SMS alerts, the "Web dashboard is on" notification, and silent app-update notes (GitHub version only). |
| Microphone | Smart entry: MoneyTracker's own listening sheet, only while it is open after you tap a mic (or use the Voice shortcut). Speech is turned into text by your phone's speech recognizer (on the phone where it supports that; otherwise it may process audio online). Understanding the words (amount, category, account, date) happens entirely on the phone. |
| Run at startup | Restoring the reminder after the phone restarts. |
| Fingerprint / face | Unlocking the app when a passcode is set. The app never sees your biometric data; Android only reports success or failure. |

When you open a saved location in a map app, MoneyTracker passes the coordinates to that app. The camera, map app and speech recognition service handle data under their own privacy policies.

## Passcode
The passcode is stored only as a salted hash. A passcode imported from a Money Manager backup is hashed the same way.

## Children
The app does not collect any data from anyone, including children.

## Changes and contact
Changes to this policy are made in this file, and its history is public in the repository. For privacy questions, [contact the maintainer](https://github.com/RAHUL1115/MoneyTrackerKMP/issues). Please keep personal and financial details out of public issues.
