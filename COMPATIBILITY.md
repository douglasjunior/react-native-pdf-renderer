# Feature Compatibility

`react-native-pdf-renderer` uses only the PDF engines built into each platform: `android.graphics.pdf.PdfRenderer` on Android and `PDFKit` on iOS. Some features exist only on newer OS versions. On older versions they are left out: the PDF still renders, but that feature is not available.

The list covers Android 7+ and iOS 16.4+.

## Android versions at a glance

| Android version | Feature level |
|---|---|
| 15+ (API 35+) | All Android features below |
| 11–14 (API 30–34) | Same as 15+ when the device has received the Google Play system update that ships `PdfRendererPreV` (SDK extension 13); otherwise same as 7–10 |
| 7–10 (API 24–29) | Page rendering, zoom, `scrollToIndex` and `testID` only |

SDK extensions arrive with Google Play system updates, not only with new Android versions: an Android 13 device can have the same extension level as an Android 16 one. Check a device with `adb shell getprop build.version.extensions.s`.

## Feature matrix

On both platforms a tap on a link is handled about 300 ms after it, once the double tap that zooms is ruled out.

| Feature | Android | iOS |
|---|---|---|
| **Annotations rendering** (highlight, sticky note, stamp, free text) | **15+:** highlight and sticky note. Stamp and free text also need SDK extension 18.<br>**11–14:** same as 15+, only with SDK extension 13.<br>**7–10:** not supported. | **16.4+:** supported. |
| **Screen reader: page text** (TalkBack / VoiceOver) | **15+:** text exposed in paragraph blocks, each with its position on screen.<br>**11–14:** same as 15+, only with SDK extension 13.<br>**7–10:** not supported. | **16.4+:** supported. |
| **Screen reader: image alt text** | **15+:** alt text is read as part of the page, without its own position on screen.<br>**11–14:** same as 15+, only with SDK extension 13.<br>**7–10:** not supported. | **16.4+:** supported, as its own element with position. |
| **Screen reader: links** | **15+:** each link is its own element. Links that use a direct destination (`/Dest`) are not included.<br>**11–14:** same as 15+, only with SDK extension 13.<br>**7–10:** not supported. | **16.4+:** supported, all link types. |
| **Screen reader: scanned pages** (OCR) | Not supported. | Not guaranteed. iOS may run its own OCR on scanned pages, but the result varies between OS versions and runs. |
| **Screen reader: note and free-text contents** | Not supported. | Not supported. |
| **Internal links** (tap to go to a page) | **15+:** supported, except links that use a direct destination (`/Dest`).<br>**11–14:** same as 15+, only with SDK extension 13.<br>**7–10:** not supported. | **16.4+:** supported, all link types. |
| **External links** (`onLinkPress({ url })`; the library never opens the URL itself) | **15+:** supported.<br>**11–14:** same as 15+, only with SDK extension 13.<br>**7–10:** not supported. | **16.4+:** supported. |
| **`testID`** (as `resource-id` / accessibility identifier) | **7+:** supported. | **16.4+:** supported. |
| **Password-protected PDFs** (`password`) | **15+:** supported.<br>**11–14:** same as 15+, only with SDK extension 13.<br>**7–10:** not supported; `onError` with `reason: 'password'`. | **16.4+:** supported. |
| **Text search** (`search`, `focusSearchMatch`, `clearSearch`) | **15+:** supported, with highlights.<br>**11–14:** same as 15+, only with SDK extension 13.<br>**7–10:** not supported; `search` rejects with `reason: 'unsupported'`. | **16.4+:** supported, with highlights. |
| **Text selection and copy** (`selectable`) | Not supported. | **16.4+:** supported, on by default. |
| **Document outline** (bookmarks) | Not supported. | Not supported. |
