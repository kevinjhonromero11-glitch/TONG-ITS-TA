# TONG-ITS TA — Cloud Functions Reference (Server-Authoritative Economy & Referrals)

This Android project enforces client-side validation and hardened Firestore security rules (`firestore.rules`). For production deployment with server-authoritative referrals and online match settlement, deploy the following TypeScript Cloud Functions in your Firebase project (`gen-lang-client-0366184493`):

## 1. `claimReferralReward` (Callable HTTPS Function)
- Triggered when an invitee finishes profile setup (`profileCompleted == true`) with a non-empty `referredBy` code.
- Enforces **once per invitee** inside a Firestore transaction:
  - Looks up referrer profile matching `referralCode == invitee.referredBy`.
  - Checks `referrer.userId != inviteeUid` (prevents self-referral).
  - Writes `/users/{referrerUid}/referrals/{inviteeUid}` with `status: "REWARDED"` only if the doc does not already exist.
  - Atomically increments `coins` (`+1,000,000` virtual coins from `rules.json`) and `invitesCompleted` on the referrer, and grants `+500,000` welcome bonus coins to the invitee.

## 2. `submitGameIntent` (Online Room Authoritative Action Validator)
- Reads authoritative room state from `/rooms/{roomId}` (or RTDB live channel `/liveGames/{roomId}`).
- Reuses the exact `rules.json` ruleset (deck, First Three ace-high suit tiebreak, Taya stakes per seat, sets/runs/sapaw, fight threshold, win multipliers).
- Rejects illegal intents server-side so no modified client can forge cards, melds, or coin balances.
- Enforces the 60-second reconnect window before switching a disconnected seat to auto-play and forfeit.

## 3. Manual Console Setup Notes
Automatic provisioning in AI Studio enables **Cloud Firestore** and **Google Sign-In (Credential Manager)**.
If you want to also enable these items from the original spec:
- **Email/Password & Facebook Sign-In**: Enable in Firebase Console → Authentication → Sign-in method.
- **Firebase Storage** (for 512×512 uploaded profile photos): Enable in Firebase Console → Storage.
- **Apple / iOS Packaging**: Android native Kotlin + Jetpack Compose builds natively here; for iOS, port the pure `rules.json`, `TongitsEngine`, `TongitsAi`, and Firestore schema directly into Swift/KMP.
