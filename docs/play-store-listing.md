# TONG-ITS TA — Google Play Store Listing & Compliance Package

## Virtual Coins & Non-Gambling Notice
- Virtual coins only. No real-money deposits, withdrawals, prizes, or cash-outs.
- Target SDK: Android API 37 (configured in `app/build.gradle.kts`, compatible with Play API 35+ mandate).

---

## English Listing

### Short Description (78 chars)
Classic Filipino Tong-its with AI practice, online rooms, and Wi-Fi hotspot play.

### Long Description
Pull up a seat on the sunlit beach felt! **TONG-ITS TA** brings the beloved Filipino card game to mobile with crisp white-and-red cards, smooth animations, and zero real-money gambling — virtual coins only.

**Features**
- **Practice vs AI**: Play 2 to 4 players against Easy, Medium, and Hard bots. Every bot follows the same validated rules and pauses naturally like real barkada players.
- **Online Rooms**: Create a room with a 6-character code and shareable invite link, pick your table stake (Barkada, Dalampasigan, Alta Mesa), and play with up to 4 friends.
- **LAN Hotspot Multiplayer**: No internet? One phone hosts a local Wi-Fi hotspot table and friends join right on the same network.
- **First Three & Taya Stakes**: Draw three cards to decide turn order (Aces high, suit tie-break), with clear seat stakes and pot tracking.
- **Classic Action Pad**: DROP sets or runs, DRAW from stock or discard, call FIGHT, SAPAW onto open melds, GROUP automatically, or sort by suit with accessible suit symbols.
- **Invite & Earn Virtual Coins**: Share your referral code with friends to unlock bonus virtual coins when they finish their profile.
- **Editable Rules (`rules.json`)**: Table stakes, buy-ins, timers, and scoring live cleanly in configuration.

---

## Filipino / Tagalog Listing

### Maikling Paglalarawan (76 chars)
Larong Tong-its na may AI practice, online rooms, at offline Wi-Fi hotspot play.

### Mahabang Paglalarawan
Maghanda ng upuan sa tabing-dagat! Hatid ng **TONG-ITS TA** ang paboritong larong baraha ng pamilyang Pilipino — malinaw at madaling basahin na baraha, swak na animasyon, at **virtual coins lamang** (walang totoong pera, deposito, o cash-out).

**Mga Tampok**
- **Practice laban sa AI**: 2 hanggang 4 na manlalaro laban sa Easy, Medium, at Hard bots na sumusunod sa parehong panuntunan.
- **Online Rooms**: Gumawa ng kwarto gamit ang 6-character room code, pumili ng table stake, at mag-imbita ng barkada.
- **LAN Hotspot (Walang Internet)**: Isang cellphone ang host sa Wi-Fi hotspot, at sasali ang ibang manlalaro sa parehong network.
- **First Three at Taya Stakes**: Bunot ng tatlong baraha bago ang laban para sa pagkakasunod-sunod ng tira (pinakamataas ang Alas, suit tie-break) at malinaw na Taya sa bawat upuan.
- **Kumpletong Action Pad**: DROP, DRAW/FIGHT, SAPAW, GROUP, at Sort suit — madaling pindutin na may malalaking touch target (48×48 dp pataas).
- **Invite at Earn**: Ibahagi ang iyong referral code para makatanggap ng dagdag na virtual coins.

---

## Content / Age Rating Questionnaire Answers (IARC)
- Category: **Game — Card Game**
- Violence / Gore: **No**
- Fear / Horror: **No**
- Sexual Content: **No**
- Crude Humor / Profanity: **No** (user display names are filtered)
- Simulated Gambling: **Yes — Virtual-only traditional card game; no real-money wagering, deposits, withdrawals, or prizes of monetary value**
- Social Features / Sharing: **Yes — Private room codes & invite links (no public open chat)**
- In-App Purchases: **No**

## Permissions Justification (Least Privilege)
- `INTERNET` / `ACCESS_NETWORK_STATE`: Firebase Sign-In, Cloud Firestore profiles, and online rooms.
- `ACCESS_WIFI_STATE` / `CHANGE_WIFI_MULTICAST_STATE`: LAN hotspot local multiplayer on the same Wi-Fi network.
- `CAMERA` (optional, `required="false"`): Requested at runtime only when scanning a room QR code.
- **Profile Photo Upload**: Uses the zero-permission Android Photo Picker (`ActivityResultContracts.PickVisualMedia`). No `READ_MEDIA_IMAGES` or `READ_EXTERNAL_STORAGE` requested.

## Facebook & Google Data Use Declaration
- Google Sign-In collects authentication UID, display name, and email solely for account identity and cloud profile sync.
- Facebook Login is optional and not enabled by default in this build; if enabled later in Firebase Console, declare `public_profile` and `email` strictly for sign-in and share dialogs.
- Users can delete their account and all Firestore profile/referral data directly inside the app under **Profile → Delete Account**.
