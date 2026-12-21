<p align="center">
  <img src="app/src/main/ic_launcher-playstore.png" width="96" alt="Lunaris Read Aloud icon">
</p>

<h1 align="center">Lunaris Read Aloud</h1>

<p align="center"><b>Listen to EPUB books, PDFs, Markdown and text files with your phone's own voices: with the screen off, up to 4x speed, offline. No ads.</b></p>

<p align="center">by <a href="https://github.com/martindavinci">Martin DaVinci</a></p>

<p align="center">
  <a href="https://github.com/martindavinci/lunaris-essentials/releases?q=lunaris-read-aloud&expanded=true"><img src="https://img.shields.io/github/v/release/martindavinci/lunaris-essentials?filter=lunaris-read-aloud-*&label=release" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84" alt="Android 8.0+">
  <a href="../LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue" alt="License: GPL-3.0-or-later"></a>
</p>

<p align="center">
  <img src="docs/screenshots/library.webp" width="32%" alt="The first screen: Open a document, Paste, the book to continue with its chapter, progress and play, and below it the documents opened today with their kind, time left and how far they are">
  <img src="docs/screenshots/reader.webp" width="32%" alt="A chapter of a book with the sentence being read highlighted, and below it the player bar: the chapter, a progress line, the sentence count and time to the chapter end, previous chapter and sentence, Pause in the middle, next sentence and Boost">
  <img src="docs/screenshots/player.webp" width="32%" alt="The player: previous and next chapter and sentence, the normal and the Boost speed, the sleep timer, the voices and Stop reading">
</p>
<p align="center">
  <img src="docs/screenshots/contents.webp" width="32%" alt="The chapters of the book with the one being read marked, a bookmark, and Mark this sentence">
  <img src="docs/screenshots/search.webp" width="32%" alt="A search in the book: one result with its chapter and the word in bold">
  <img src="docs/screenshots/voice.webp" width="32%" alt="The voices of the document's language, one chosen, with the fastest speed one has read at and a speaker to hear each">
</p>
<p align="center">
  <img src="docs/screenshots/notification.webp" width="32%" alt="The media control in the notification shade: title, chapter, previous, pause, next, Boost and Stop">
  <img src="docs/screenshots/settings.webp" width="32%" alt="The settings: speeds, audio mode, voices, code and formulas, stop at the end of the chapter, follow the voice at each paragraph, battery limits and the alarm">
</p>

## Download

<p>
  <a href="https://github.com/martindavinci/lunaris-essentials/releases?q=lunaris-read-aloud&expanded=true">Get the APK from GitHub Releases</a>
  &nbsp;·&nbsp;
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22io.github.martindavinci.lunaris.readaloud%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmartindavinci%2Flunaris-essentials%22%2C%22author%22%3A%22martindavinci%22%2C%22name%22%3A%22Lunaris%20Read%20Aloud%22%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Afalse%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22filterReleaseTitlesByRegEx%5C%22%3A%5C%22%5ELunaris%20Read%20Aloud%20v%5C%22%2C%5C%22apkFilterRegEx%5C%22%3A%5C%22%5Elunaris-read-aloud-%5B0-9.%5D%2B%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22verifyLatestTag%5C%22%3Afalse%7D%22%7D"><img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" height="40" align="center" alt="Get it on Obtainium"></a>
</p>

Each release has one APK, `lunaris-read-aloud-<version>.apk`, for Android 8.0 or newer. With
[Obtainium](https://github.com/ImranR98/Obtainium) the app updates itself from this repository; the button sets it up
for you. To add it by hand, use this repository's URL and filter the release titles by `^Lunaris Read Aloud v`, since
other Lunaris apps publish their releases here too.

## What it does

**Bringing text in**
- Open a file with the picker or with "Open with" from another app: EPUB, PDF, Markdown and plain text
- Paste, or share text from any app: it is read at once, or, while something else is being read, you choose between
  reading it now and keeping it for later
- The first screen shows the book to continue, then every document with how far it is and how long is left
- Every document is turned into sentences once, when it comes in. The voice reads from that, never from the original
  file, and a long book can be listened to while the rest of it is still being read in

**Listening**
- Reading goes on with the screen off and with the app closed, with play, pause, previous and next sentence, Boost and
  Stop in the notification and on headphones
- Speeds from 0.5x to 4x, and a second speed, Boost, a tap away: in the reader and in the notification
- The sentence being read is highlighted and the text follows it; scroll away and it comes back to the voice at the
  next paragraph, or at once with "Back to the voice"
- The bar under the text has previous chapter and sentence, play in the middle, next sentence and Boost; pull it up or
  tap it for the whole player
- Tap a sentence: while the voice reads it jumps there, while it is paused that is where it will start
- Next and previous sentence or chapter, contents, bookmarks with Undo, and search with or without accents
- A sleep timer (15, 30 or 60 minutes, or the end of the chapter); it counts only while the voice reads
- Calls, other apps' sound and unplugged headphones pause the reading; it carries on by itself after a call
- Code blocks stay on screen and the voice skips them, saying a short word instead

**Formats**

| Format | What is read | What is not |
|---|---|---|
| EPUB | chapters in reading order, with the titles of the book's contents | notes, parts the book keeps aside, books with DRM (refused, with the reason) |
| PDF | the text put back into paragraphs, words split at the end of a line joined, running heads and page numbers left out; a page that is only a picture is announced where it was | scans with no text (refused, with the reason); two columns are read but you are warned that the order may jump |
| Markdown | headings, paragraphs, lists and quotes, in the language set in the front matter | code blocks |
| Text, pasted or shared text | paragraphs; a very long one is cut at the end of a sentence | |

A PDF with a password asks for it; the password opens the file and is not kept anywhere.

**Voices**
- The app uses the voices installed on the phone, through Android's text-to-speech. It downloads nothing
- One voice per language is remembered. A document is read in its own language: the one it declares, or a guess from
  its words, or, when unsure, the one you pick. The app never switches to another language's voice without saying so
- Voices that need the internet are labelled. If the network goes away while one is reading, the app goes on with a
  voice of the same language on the phone and says so
- Two audio modes: **Direct**, where the engine speaks at the chosen speed, and **Prepared**, where each sentence is made
  first and then sped up by the app, which keeps some voices clearer at high speed

**When the voice stops**
- If the engine stops answering, the app starts it again and repeats the sentence. If it still cannot read, it stops
  with a message and three short beeps, which you can turn off
- "Why did it stop?" in the settings shows the last 20 events, without any of the text
- If Android closes the app while it reads, the next time it opens it says so and offers to carry on from the sentence
  where it stopped. On phones that stop apps in the background, the settings link to the battery page of the app

## Privacy

There is no internet permission: the app has no way to send anything anywhere. The voices are another app, Android's
text-to-speech engine; the voices labelled "uses internet" are the engine's online voices, and with those the engine,
not this app, sends the text to its service.

Pasted and shared texts are kept as a private file of the app and deleted with the document. A book is copied into the
app's own storage while it is being read in and deleted when that is done. There are no ads, no analytics and no
account. Android's cloud backup is turned off for the app and its data is excluded from device-to-device transfer.

You can check it yourself: the [manifest](app/src/main/AndroidManifest.xml) declares only what reading in the
background needs, and on a downloaded APK

```
aapt2 dump permissions lunaris-read-aloud-<version>.apk
```

lists `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, to keep reading with the app closed, `WAKE_LOCK`,
to keep the phone awake only while it reads, and
`io.github.martindavinci.lunaris.readaloud.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. AndroidX adds that last one so
that only the app itself can send messages to its own internal receivers; it gives access to nothing.

## Build from source

You need JDK 17 or newer and the Android SDK (platform 36).

```
git clone https://github.com/martindavinci/lunaris-essentials.git
cd lunaris-essentials/lunaris-read-aloud
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

Point Gradle to your SDK with `ANDROID_HOME` or a `local.properties` file containing `sdk.dir=…`. The tests of the
PDF layout run with Node: `node --test "tools/ingest-tests/*.test.js"`. `tools/pdfjs/fetch-pdfjs.ps1` downloads PDF.js again and
checks it against the recorded SHA-256.

## License

GPL-3.0-or-later, see [LICENSE](../LICENSE). The name "Lunaris Read Aloud" and its icon are not licensed as
trademarks: see [TRADEMARKS.md](../TRADEMARKS.md).

The text of books and PDFs is taken out with code from MochiReader, by the same author and under the same license, and
PDFs are read with [PDF.js](https://github.com/mozilla/pdf.js) (Apache-2.0). Markdown is read with
[commonmark-java](https://github.com/commonmark/commonmark-java) (BSD-2-Clause) and the reading screen uses the
[Literata](https://github.com/googlefonts/literata) font (SIL Open Font License). All the components and their licenses
are listed in the app, under Settings, Licenses.
