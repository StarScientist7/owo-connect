# OWO CONNECT

**Every chat, one inbox. Read and reply to WhatsApp, Instagram, TikTok, Facebook, Messenger, X, Telegram and more from one place, and jump between your apps with one swipe. No ads, no account, and your messages never leave your phone.**

Part of the **OWO** family, alongside [OWO Planner](https://github.com/StarScientist7/owo-planner), [OWO TIK](https://github.com/StarScientist7/owo-tik), [OWO Buzz](https://github.com/StarScientist7/owo-buzz), [OWO Volt](https://github.com/StarScientist7/owo-volt), [OWO Sentinel](https://github.com/StarScientist7/owo-sentinel), [OWO DROP](https://github.com/StarScientist7/owo-drop), and the desktop [OWO Match Centre](https://github.com/StarScientist7/DLS-match-centre).

<p align="center">
  <img src="docs/screens/inbox.png" width="40%">&nbsp;&nbsp;<img src="docs/screens/chat.png" width="40%">
</p>

## What it does

### 📥 One inbox
Every message that lands on your phone from a chat app lands in CONNECT too, grouped by person or group, newest first, with unread counts per app. Tap an app at the top to see only its chats.

### 💬 Reply right here
Open a chat and answer from CONNECT. Your reply goes out through the real app's own Reply button, exactly like replying from a notification, so it's sent by WhatsApp (or Instagram, Telegram...) itself.

### ⚡ The swipe bar
A slim handle on the edge of your screen, on top of every app:
- **swipe up or down** to jump to the previous or next app, instantly
- **tap it** to fan out all your apps with their unread counts
- **hold and drag** to move it

Status, feeds and calls stay in the real apps, one swipe away.

### 🎧 Meet OWO
A little operator in a headset lives in the header. He juggles chat bubbles, types, plugs cables together, takes selfies, catches every new message as it lands, cheers when you reply, and naps after 22:00. Tap him or drag him around.

### Also
- **Your apps:** switch any app off, and set the swipe bar's order
- **Unread widget** with a glow in the colours of the apps that are waiting
- **Light and dark**, following your phone
- **A short tour** on first open
- **Updates itself** from GitHub, downloading on free Wi-Fi in the background

## How it works (and why it's safe)

CONNECT uses Android's **notification access**: with your OK, Android hands it a copy of each notification. CONNECT keeps the ones from chat apps as chats **on your phone only** (they're forgotten after 30 days, or whenever you clear them). It never logs in to your accounts, never asks for passwords and doesn't modify other apps, so there's nothing for WhatsApp or anyone else to ban.

Limits that come with that: only messages that arrive after you install it show up, and quick reply works while the chat's notification is still on your phone (once you read it in the app, the reply box points you there instead).

## Install

1. Download the APK from **[Releases](../../releases)**. Android 9+.
2. Open OWO CONNECT, tap **Turn on access** and switch on OWO CONNECT.
   - Android 13+ may grey the switch out for apps installed from a file: open **App info → ⋮ → Allow restricted settings**, then try again.
3. Tap **Allow** on the swipe bar card (Display over other apps).

## Build

```bash
git clone https://github.com/StarScientist7/owo-connect && cd owo-connect
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
JAVA_HOME=/path/to/jdk-17 ./gradlew assembleDebug
```

## Credits & notices

- **Font:** [Outfit](https://github.com/Outfitio/Outfit-Fonts) by the Outfit Project Authors (SIL Open Font Licence 1.1, see `app/src/main/assets/fonts/OFL.txt`).
- App icons in the inbox are the ones installed on your phone; all names and logos belong to their owners. OWO CONNECT is not affiliated with any of them.

## Privacy

Your messages, names and pictures stay on your phone. They are never uploaded anywhere, not even for backup.

So the developer can see how many phones use OWO CONNECT (right now, and ever), the app sends a few **anonymous** numbers to the OWO stats server (Google Firebase):

- a random ID made on first launch (not linked to your name, number, Google account or phone serial)
- once a day: the app version, your country (from the mobile network or SIM, not GPS), phone model, Android version, which app installed it, how many times you opened it, how long it was on screen, and how many replies you sent and how many times you switched apps with the swipe bar (just the counts, never which app or what you wrote)
- while the app is on screen: a tiny "I'm here" ping every 3 seconds, so the live count stays accurate (nothing when the app is closed)
- if the app crashes: a short note of what broke in OWO's own code, with links, numbers and paths blanked out

Message text, contact names and app content are never sent. Only the developer can read these numbers.

## Support OWO ♥

OWO apps are free, with no ads, made by one person. If one of them made your day easier, a small tip helps keep them coming:

**MTN Mobile Money: 0780 449828**

(In the app: ⓘ → *Support & feedback* copies the number and opens the MoMo menu for you.)

## Licence

**GNU GPL v3.0**. See [LICENSE](LICENSE).
