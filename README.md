# FreshMart — Fresh Choices. Better Rewards.

Native **Java 17** Android supermarket, loyalty, and family membership app powered by **XML / Material 3**, **MVVM + LiveData**, **Firebase (Auth, Firestore, Storage, Cloud Functions in `asia-south1`, FCM)**, **Razorpay Test Mode**, **Glide**, **ZXing QR**, and **MPAndroidChart**.

## 1. Architecture & Modules
- **Android App (`/app/src/main/java/com/freshmart/app/`)**: 100% pure Java 17 (zero Kotlin, zero Compose) with ViewBinding, Navigation Component Fragments, English + Gujarati localization (`values` & `values-gu`), and Light/Dark Material 3 themes (`values` & `values-night`).
- **Firestore Schema & Zero-Trust Rules (`/firestore.rules`, `/firestore.indexes.json`, `/firebase-blueprint.json`)**: Client writes are strictly blocked on `subscriptions`, `payments`, `pendingOrders`, `loyalty`, and `adminAccounts`. Admin privileges come exclusively from Firebase custom claim `admin == true` (or `adminAccounts/{uid}`).
- **Cloud Functions (`/functions/index.js`)**: Node.js 20 callable functions, Firestore triggers, and scheduled jobs deployed to `asia-south1`. All membership and grocery totals are recomputed server-side and verified via Razorpay HMAC-SHA256 before activating subscriptions or creating paid orders.

## 2. Configure API Keys & Secrets
- **Android (`RAZORPAY_KEY_ID` public test key)**: Open the **Secrets panel in AI Studio** and set `RAZORPAY_KEY_ID` to your Razorpay Test Key ID (e.g., `rzp_test_...`). It is injected into `BuildConfig.RAZORPAY_KEY_ID` via `.env.example`. **Never** place the Razorpay Secret Key or SMTP credentials inside the Android app.
- **Firebase Cloud Functions Secrets** (run in your terminal with Firebase CLI):
  ```bash
  firebase functions:secrets:set RAZORPAY_KEY_ID
  firebase functions:secrets:set RAZORPAY_KEY_SECRET
  firebase functions:secrets:set SMTP_HOST
  firebase functions:secrets:set SMTP_USER
  firebase functions:secrets:set SMTP_PASS
  ```

## 3. Deploy Cloud Functions, Rules & Indexes
```bash
cd functions
npm install
cd ..
firebase deploy --only firestore:rules,firestore:indexes,functions
```

## 4. Seed the 40 Grocery Items, Plans, Coupons & Testimonials
Download a Firebase Service Account JSON key from Firebase Console → Project Settings → Service Accounts, then run:
```bash
cd functions
export GOOGLE_APPLICATION_CREDENTIALS="/path/to/serviceAccountKey.json"
npm run seed
```
This loads 6 categories, **40 Indian grocery items** (with English + Gujarati names, realistic ₹ pricing including Amul Taaza Milk 1L ₹66, Aashirvaad Whole Wheat Atta 10kg ₹445, India Gate Basmati Rice 5kg ₹625), 4 membership plans (`BASIC`, `SILVER`, `GOLD`, `PLATINUM`), 4 coupons (`WELCOME50`, `FRESH10`, `WEEKEND15`, `GOLDONLY`), 4 testimonials, and 3 sample orders.

## 5. Grant Admin Access
```bash
cd functions
node setAdminClaim.js your-admin-email@example.com
```
Sign out and sign back into the app to refresh your Firebase ID token and unlock the **Admin Control Center** & **Member QR Verifier** in the Profile dashboard.

## 6. Testing & Release Build
- **Firestore Security Rules Tests**:
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Build Debug / Release APK or AAB**:
  Use AI Studio's Build/Export menu or run `gradle :app:assembleRelease` / `gradle :app:bundleRelease` with your release keystore configured.
