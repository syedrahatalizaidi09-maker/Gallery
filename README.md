# Gallery — Android app (Moto / har Android 11+ phone)

Samsung Gallery ke andaaz par banayi gayi nayi Gallery app (Kotlin + Jetpack Compose).

## Features
- **Pictures tab:** tamam photos/videos date-wise (Today, Yesterday, ...)
- **Pinch zoom grid:** do ungliyon se grid bara/chhota (2 se 7 columns)
- **Albums tab:** Camera, Screenshots, WhatsApp waghera + Favourites aur Videos
- **Stories tab:** har mahine ki photos ki khud-ba-khud story
- **Viewer:** swipe karke agli photo, pinch zoom, double-tap zoom
- **Video player:** play/pause aur seek bar
- **Selection:** long-press karke multiple select; date header dabane se poora din select
- **Favourite, Share, Edit (kisi bhi editor app se), Set as wallpaper, Details**
- **Recycle bin:** delete ki hui cheezein 30 din tak, Restore / Delete forever / Empty
- **Search:** naam, album, date (jaise "december", "2025") ya "video"
- **Dark mode** aur phone ke wallpaper ke colors (Android 12+)
- Phone ki **default gallery** ke taur par chuni ja sakti hai, aur WhatsApp/File Manager se photo khol sakti hai

## APK kaise banayein (Android Studio)
1. Computer par **Android Studio** install karein: https://developer.android.com/studio
2. Yeh zip extract karein.
3. Android Studio → **File → Open** → `Gallery` folder chunein.
4. Pehli dafa Gradle sync hoga (internet chahiye, 5-15 minute lag sakte hain).
5. Menu: **Build → Build App Bundle(s) / APK(s) → Build APK(s)**
6. Neeche "APK(s) generated" aayega → **locate** dabayein.
   File yahan hogi: `app/build/outputs/apk/debug/app-debug.apk`
7. Yeh APK apne Moto Fusion par bhejein aur install karein
   (Settings mein "Install unknown apps" allow karna parega).

## Bina computer ke (GitHub se)
1. GitHub par nayi repository banayein aur yeh tamam files upload karein.
2. **Actions** tab mein "Build APK" khud chalega (ya "Run workflow" dabayein).
3. ~5 minute baad build ke page par **Gallery-apk** download karein. Zip ke andar APK hogi.

## Zaroori
- Android 11 ya naya chahiye (Moto Fusion ke liye theek hai).
- Delete / Restore par Android khud "Allow?" poochta hai. Yeh Android ka security rule hai.
- Agar build mein koi error aaye to error ka text copy karke Claude ko bhejein.
