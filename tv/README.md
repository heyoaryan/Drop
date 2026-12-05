# Drop — TV App 📺

Drop ko TV pe **asli app** ki tarah install karo: home screen pe icon aata hai, remote se chalta hai, aur phone se QR scan karke turant connect ho jaata hai.

| TV brand | App file | Kaise milega |
|---|---|---|
| **Android TV / Google TV** (Mi, OnePlus, Sony, TCL, Realme, Vu, Hisense-Android, Philips-Android…) | `Drop-TV-x.y.z-release.apk` | GitHub Actions apne aap banata hai |
| **Amazon Fire TV Stick** | wahi `.apk` | GitHub Actions |
| **LG Smart TV** (webOS) | `app.drop.tv_x.y.z_all.ipk` | GitHub Actions apne aap banata hai |
| **Samsung Smart TV** (Tizen) | `.wgt` | Tizen Studio mein sign karna padta hai (neeche steps) |

> TV app aapki **live website** kholta hai. Website update karoge toh TV app mein bhi turant update dikhega — app dobara install nahi karna padega. App file sirf tab dobara banani hai jab `tv/` folder mein kuch badle.

---

## Step 0 — Ek baar: website ka URL daalo

`tv/app-url.txt` kholo aur placeholder hata ke apni live site ka URL daalo:

```
https://your-drop-site.vercel.app/
```

Bas yahi ek jagah hai. Android, LG, Samsung — teeno isi se URL lete hain.

---

## Step 1 — App files banao (GitHub pe, apne aap)

1. Changes commit karke `main` pe push karo.
2. GitHub repo → **Actions** tab → **TV apps** workflow → latest run kholo.
3. Neeche **Artifacts** mein download karo:
   - `Drop-AndroidTV-APK` → Android TV / Fire TV ke liye
   - `Drop-LG-webOS-IPK` → LG TV ke liye
   - `Drop-Samsung-Tizen-folder` → Samsung ke liye

**Release banana ho** (download link sabko dene ke liye): tag push karo —
```bash
git tag v1.0.0 && git push origin v1.0.0
```
Teeno files GitHub **Releases** page pe aa jayengi.

> Actions tab mein **Run workflow** button se bhi bina push kiye build kar sakte ho (wahan URL bhi daal sakte ho).

---

## Step 2 — TV pe install karo

### 🟢 Android TV / Google TV (sabse aasaan)

**Tarika A — Pen drive se**
1. `.apk` file pen drive mein copy karo, TV mein lagao.
2. TV pe **File Manager** (ya "Files") kholo → APK pe click karo → **Install**.
3. Pehli baar pucha jayega "Unknown sources allow karein?" → File Manager ko **Allow** kar do.
   - Settings → Device Preferences → Security & restrictions → **Unknown sources** → File Manager ON.

**Tarika B — Bina pen drive (Send Files to TV / Downloader app)**
1. TV pe Play Store se **"Downloader"** (AFTVnews) install karo.
2. APK ka GitHub Release link Downloader mein daalo → download → Install.

**Tarika C — Computer se (adb)**
1. TV: Settings → Device Preferences → About → **Build** pe 7 baar click → Developer options ON → **USB/Network debugging** ON.
2. Computer se:
   ```bash
   adb connect <TV-ka-IP>        # TV ka IP: Settings → Network
   adb install -r Drop-TV-*.apk
   ```

Install hone ke baad **Drop** TV home screen ki Apps row mein dikhega (banner ke saath).

### 🔥 Amazon Fire TV Stick
1. Settings → My Fire TV → Developer Options → **Apps from Unknown Sources** ON (Developer Options nahi dikh raha? About → Fire TV Stick naam pe 7 baar click).
2. Store se **Downloader** app install karo → APK ka link daalo → Install.

### 🔴 LG Smart TV (webOS)
LG mein bahar ki app sirf **Developer Mode** se install hoti hai (free hai):
1. TV pe LG Content Store se **"Developer Mode"** app install karo, LG developer account se login karo, **Dev Mode Status ON** karo → TV restart.
2. Computer pe: `npm install -g @webos-tools/cli`
3. TV add karo: `ares-setup-device` (TV ka IP aur Developer Mode app mein dikh raha passphrase daalo)
4. Install: `ares-install --device <tv-naam> app.drop.tv_*.ipk`

> Developer Mode har 50 ghante mein expire hota hai — Developer Mode app mein **Extend** dabate raho. Permanent ke liye LG Content Store pe app submit karni padti hai.

### 🔵 Samsung Smart TV (Tizen)
Samsung mein app ko Samsung certificate se sign karna zaroori hai:
1. **Tizen Studio** install karo (+ Package Manager se "TV Extensions" aur "Samsung Certificate Extension").
2. Tizen Studio → Tools → **Certificate Manager** → naya **Samsung** certificate profile banao, naam rakho `drop` (TV ka DUID add karna padega).
3. TV pe **Developer Mode** ON: Apps kholo → remote pe `1 2 3 4 5` dabao → Developer mode ON, apne computer ka IP daalo → TV restart.
4. Computer pe (repo folder mein):
   ```bash
   ./tv/build-tv.sh tizen          # → tv/dist/Drop.wgt
   sdb connect <TV-ka-IP>
   tizen install -n tv/dist/Drop.wgt -t <tv-naam>
   ```
   (GitHub se aaya `Drop-Samsung-Tizen-folder` zip bhi Tizen Studio mein "Import" karke **Build Signed Package** se `.wgt` ban jaata hai.)

> Samsung/LG TV pe kuch bhi install nahi karna? Bas TV ke **browser** mein apni site kholo — Drop TV mode apne aap pehchaan leta hai.

---

## TV app mein kya-kya hai

- TV home screen pe icon + banner
- Full-screen 10-foot UI, remote D-pad se chalta hai
- **Back** button: photo band → session se bahar → home pe dobara Back = app band (Android pe "dobara dabao" message)
- Bada QR code — phone se scan karo, turant same session join
- Internet chala jaye toh saaf "No internet" screen, net aate hi apne aap reconnect
- Bahar ke links TV ke browser mein khulte hain (agar TV mein browser hai)
- Android TV app phone/tablet pe bhi install ho sakta hai

---

## Signing key (Android) — updates ke liye zaroori

Android sirf usi key se signed APK ko **update** ki tarah install karta hai. Agar key set nahi ki, toh har build alag temporary key se banta hai aur TV pe nayi APK daalne se pehle purani uninstall karni padegi.

**Ek baar ka setup:**
```bash
keytool -genkeypair -keystore drop-release.jks -alias drop -keyalg RSA -keysize 2048 -validity 10000
base64 -i drop-release.jks | pbcopy      # Mac: clipboard mein copy
```
GitHub repo → Settings → Secrets and variables → Actions → **New repository secret**:
- `ANDROID_KEYSTORE_BASE64` → clipboard wala text
- `ANDROID_KEYSTORE_PASSWORD` → jo password diya
- `ANDROID_KEY_ALIAS` → `drop`

⚠️ `drop-release.jks` file ka backup rakho aur **git mein kabhi commit mat karo** (`.gitignore` already isse block karta hai).

---

## Apne computer pe build (optional)

```bash
# Android APK  (JDK 17 + Android SDK + Gradle chahiye)
brew install openjdk@17 gradle && brew install --cask android-commandlinetools
./tv/android/build.sh                  # → tv/dist/Drop-TV-*.apk

# LG + Samsung
npm install -g @webos-tools/cli
./tv/build-tv.sh                       # → tv/dist/*.ipk  (+ .wgt agar Tizen CLI hai)

# Icons/banner dobara banane hon
node tv/make-icons.js
```

## Files

```
tv/
├── app-url.txt         ← site URL (sirf yahi badalna hai)
├── android/            ← Android TV / Fire TV app (WebView, Java, koi extra library nahi)
├── webos/              ← LG app manifest + icons
├── tizen/              ← Samsung app config + icon
├── wrapper.html        ← LG/Samsung ka shell page (site ko full-screen kholta hai)
├── build-tv.sh         ← LG/Samsung packages banata hai
└── make-icons.js       ← sab icons/banner generate karta hai
```

## Problem aaye toh

| Dikkat | Hal |
|---|---|
| "App not installed" (Android) | Purana Drop uninstall karo (alag key se bana tha), phir install karo |
| Android TV pe blank screen | Play Store se **Android System WebView** update karo |
| Remote se kuch select nahi ho raha | App ek baar band karke kholo; D-pad se upar/neeche karo |
| LG pe app gayab | Developer Mode expire ho gaya — Developer Mode app mein Extend karo, dobara install |
| Samsung/LG pe khali screen | Site pe `X-Frame-Options` / `frame-ancestors` header mat lagana — LG/Samsung app site ko frame mein kholta hai |
