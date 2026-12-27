# Grisaia Translation

**English** · [Español](README.es.md)

*Grisaia: Shuuketsu no Hyakka* (グリザイア 集結の百果) is an Android game that is only available in Japanese. This project translates it: a small app downloads the translation and applies it to the game installed on your phone. No PC and no root needed.

> **This is an unofficial fan project.** It is not made, approved or supported by CLYRE or by anyone else who makes or owns the game. Please do not ask them for help with it.
>
> **This repository contains no complete game files.** You need the original game, installed from its store. Please do not share the game's files or the ones this app creates on your phone.

### [⬇ Download the app](https://github.com/Lyceriss/grisaia-hyakka-translation/releases/latest)

| Language | Status |
|---|---|
| Spanish (Spain) | Available |
| English | Available |

## What is translated

Menus, story scenes, characters, skills, items, missions, tutorials, and the text drawn inside images: buttons, titles, stickers, banners and attack sound effects. Character names and honorifics (-san, -chan, senpai) are kept.

Some things stay in Japanese because the game's server sends them each time:

- notices and news, the Help section and the legal texts;
- some names shown during battles, some shop labels and the squad's automatic messages;
- anything written by other players.

Ultimate skill names also stay in Japanese, because they are part of the videos. The English version is new, so some text may not fit its box: please [report it](#problems-or-mistakes).

## What you need

- Android 11 or later.
- A Wi-Fi connection, both for the setup and each time you press **Play** in the app.
- About 520 MB of free space.
- The original game installed from its store. **Open it at least once and let it finish downloading its data**, then close it.

## Installation (first time only)

You do this once. It takes a few minutes.

### 1. Install the app

1. On your phone, open the [download page](https://github.com/Lyceriss/grisaia-hyakka-translation/releases/latest) and download the `.apk` file.
2. Open the downloaded file. Android will ask you to allow installing apps from your browser, and Google Play Protect may show a warning. This is because the app does not come from the store.
3. Open **Grisaia Translation** and choose the language.

### 2. Turn on developer mode

If you already have it on, the app skips this step.

1. Tap **Set up permission** and then **Open Settings**.
2. Tap **Build number** 7 times. On Xiaomi it is called **OS version**; on Samsung it is inside **Software information**.
3. Go back to Grisaia Translation. It continues with the next step by itself.

### 3. Pair the app

This lets the app change the game's downloaded files.

1. Tap **Open Settings**. The app takes you to the developer options.
2. Turn on **Wireless debugging** and accept if Android asks you to confirm.
3. Tap the **name** "Wireless debugging", not the switch, to open it.
4. Choose **Pair device with pairing code**. Do not choose the QR code option.
5. A window with a 6-digit code appears. **Do not close it.** Pull down the notification bar, find the Grisaia Translation notification, tap **Enter code** and type the 6 digits.
6. When it says that the permission is ready, go back to the app.

If the code is wrong or has expired, open the pairing window again and use the new code.

### 4. Press Play

**The first time takes a while**: the app downloads about 70 MB and then applies the translation. How long depends on your connection and your phone. The app shows the progress at all times:

1. **Downloading**, with the MB downloaded so far.
2. **Applying the translation**, with the number of items done.
3. The game opens by itself when everything is ready.

Do not open the game yourself until it finishes. If it is interrupted, press **Play** again.

## From then on

Always open the game with **Play** in Grisaia Translation. It checks for changes, downloads only what is new and opens the game. If there is nothing new, it takes a few seconds.

You do not need to repeat the setup, even after restarting the phone. If you connect to a different Wi-Fi network, Android may ask about it: tick **Always allow** and tap **Allow**.

## Updates

- **Translation:** you do not need to download the app again. The translation files come from this repository, and the app gets the new ones when you press **Play**.
- **Game:** new content appears in Japanese until it is translated here. Then it arrives the same way.
- **App:** you only need a new version if a game update changes how the game works internally, or to fix a problem in the app itself. The app tells you when there is one; install it over the one you have.

## Problems or mistakes?

[Open an issue](https://github.com/Lyceriss/grisaia-hyakka-translation/issues) if something fails or you find a mistake in the translation. It will be fixed in the next update. Please include:

- For translation mistakes: a screenshot and where in the game it appears.
- For app problems: your phone model, your Android version and the text you get by tapping **Details** in the app, which is copied automatically. Issues are public, so check it before posting.

Do not post your game account details.

## Going back to Japanese

Tap **Back to Japanese** in the app **before uninstalling it**. The game will download its original files again (about 230 MB). Your account and progress are not touched.

## How it works

The game downloads its texts and images to your phone. The translation only changes those downloaded files:

1. The app reads the list of changes from this repository and compares it with the files on your phone.
2. It downloads **only the differences** between each original file and its translated version.
3. It applies them to **your own copy** of the files. Each original is checked first: if it is not the expected one, for example after a game update, it is left in Japanese.
4. It updates the game's file list, so the game accepts the new sizes, and opens the game.

The game's files are encrypted. The app finds the keys in the game installed on your phone; they are not included in the app or in this repository.

Android does not let one app change another app's files. That is why the setup uses **wireless debugging**, an Android developer feature: the app connects to your own phone, without root.

**What it does not do:**

- It does not modify or replace the game app, or bypass its store license.
- It does not change the game's rules, battles, purchases or your progress, and it gives no advantage.
- It does not ask for your game account.

## Legal and safety

- **Risk to your account:** changing the game's downloaded files **may be against its terms**, which allow penalties up to an account ban. Use it at your own risk.
- **What is in this repository:** the app's source code, the translated texts, and the differences for each file. The differences include the redrawn parts of the translated images, and they need the original files to work.
- **Legal status:** a fan translation is based on someone else's work, and the rules are different in each country. This project is free and non-commercial. If you hold rights to the game and have a concern, please [open an issue](https://github.com/Lyceriss/grisaia-hyakka-translation/issues).
- **Privacy:** the app connects only to GitHub, for the translation, and to the game's public file server, to check for updates and download original files. It has no ads or tracking and does not collect your data.
- **Wireless debugging:** the app turns it on while it works and off afterwards.

## License

The code written for this project is under the [MIT license](LICENSE). The libraries it uses keep their own licenses: see [third-party licenses](app/LICENCIAS.md).

The MIT license **does not cover the game or the translation content**. *Grisaia: Shuuketsu no Hyakka*, its name, characters, texts and images belong to their rights holders, and the translated texts and images are based on them.

[App source](app/)
