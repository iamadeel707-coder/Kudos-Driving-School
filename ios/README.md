# Kudos Driving School — iOS (SwiftUI)

This folder contains the native **SwiftUI (iOS 17+)** companion app for **Kudos Driving School**, designed to share the **exact same Firebase project and live Firestore database** as the Android app.

## Included Features
- **Apple-inspired Kudos design** (`#F5C400`, `#171717`, `#F7F7F5`, `#FFFFFF`, `#777777`, `#EAEAEA`), light & dark modes, rounded `18–22pt` cards, monospaced numeric readouts.
- **Animated Kudos startup splash logo** + bouncing top popup banner on every tab/window/action.
- **Interactive Overview cards**:
  - **Fleet Status** (`Instructors`, `Online`, `Offline`) jump directly to the filtered **Team** tab.
  - **Inquiry Pipeline** (`Pending`, `Assigned`, `Completed`, `Rejected`, plus unallocated alerts) jump directly to the filtered **Inquiries** tab.
- **Swipe-to-delete** with confirmation alerts on both **Inquiries** and **Instructors**.
- **Real-time Live Team Chat** floating button & sheet backed by Firestore `chatMessages`.
- **Native MapKit** live fleet map (no Google Maps API key required).
- **UK Postcode Lookup** via free `postcodes.io`.
- **CoreLocation** working-hours instructor GPS with explicit consent prompt.
- **One-tap WhatsApp, Phone Call, Email**, and direct **Enable Gmail API** link.

## How to Build & Run on a Mac (Xcode)
1. **Install XcodeGen** (one time):
   ```bash
   brew install xcodegen
   ```
2. **Generate the Xcode project**:
   ```bash
   cd ios
   xcodegen generate
   ```
3. **Add `GoogleService-Info.plist`**:
   - Open [Firebase Console → Project Settings](https://console.firebase.google.com/project/gen-lang-client-0406465937/settings/general).
   - Click **Add app → iOS**, use Bundle ID: `com.kudos.drivingschool`.
   - Download `GoogleService-Info.plist` and drag it into `ios/KudosDrivingSchool/Resources/` inside Xcode (checked **Copy items if needed**).
4. **Configure Google Sign-In URL Scheme**:
   - Open your downloaded `GoogleService-Info.plist` and copy `REVERSED_CLIENT_ID`.
   - Replace `REPLACE_WITH_REVERSED_CLIENT_ID` in `ios/KudosDrivingSchool/Resources/Info.plist`.
5. **Select your Apple Developer Team** in Xcode → Signing & Capabilities, plug in your iPhone (or choose a Simulator), and press **Run (⌘R)**.

## Shared Firebase Identifiers
- **Project ID:** `gen-lang-client-0406465937`
- **Firestore Database ID:** `ai-studio-android-drivedis-a66b002c-a601-4bf7-819f-a77654267fe0`
- **Bootstrapped Admin:** `iamadeel707@gmail.com`
