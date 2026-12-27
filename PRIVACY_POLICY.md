# Privacy Policy for PaceBand

**Effective Date:** January 1, 2025  
**Last Updated:** January 1, 2025  

Northfield Software LTD ("we", "our", or "us") operates the **PaceBand** Android application (`com.northfield.paceband`). This Privacy Policy explains how we collect, use, and protect your information when you use PaceBand.

---

## 1. Information Collection & Storage

### 1.1 Offline-First Local Storage
PaceBand is designed with an **offline-first** architecture. All race plans, split checkpoints, fuel schedules, VDOT benchmarks, and workout history are stored securely and locally on your device using Android Room and Encrypted DataStore. Your race data remains on your device unless you explicitly choose to sync it.

### 1.2 Optional Google Sign-In & Cloud Firestore Sync
If you choose to use Pro features or enable cloud backup, PaceBand supports optional Google Sign-In (via Credential Manager and Firebase Authentication using tenant `pace-band-rdow5`). When authenticated, your race plans and pacing configurations are securely synced to an encrypted named collection in Cloud Firestore (`pace-band`) tied to your authenticated account. We do not sell, rent, or monetize your personal fitness data.

### 1.3 Optional AI Course & Gel Label Scans (Firebase AI Logic)
PaceBand includes optional AI-powered course elevation profile scanning and gel wrapper nutrition label parsing via Firebase AI Logic (Gemini 2.5 Flash). When you explicitly select and upload a PDF, image, or race notes for AI analysis, the file and notes are transmitted securely to the AI model solely to generate your pacing and fueling recommendations. We do not retain these files for model training.

### 1.4 Google Play Billing
Purchases, subscriptions, and billing entitlements for PaceBand Pro are processed securely by Google Play Billing v8. We do not collect, process, or store your credit card or payment details on our servers; all payment transactions are handled entirely by Google Play.

---

## 2. Analytics, Ads, and Third-Party Trackers
- **Zero Ads**: PaceBand contains zero advertisements.
- **Zero Third-Party Trackers**: We do not embed third-party analytics SDKs, marketing trackers, or telemetry beacons in our FOSS or Play builds.

---

## 3. Data Retention & Deletion
You maintain complete control over your data:
- **In-App Deletion**: You can delete individual race plans instantly using the in-app delete action, or sign out of your account to clear local cache.
- **Account & Cloud Deletion**: You can request full deletion of your cloud-synced account data by contacting us at **maanindersinghsidhu@gmail.com**.
- **Uninstallation**: Uninstalling the app removes all locally stored Room databases and DataStore preferences from your device.

---

## 4. Children's Privacy
PaceBand is not directed to children under the age of 13. We do not knowingly collect personal information from children under 13.

---

## 5. Changes to This Privacy Policy
We may update our Privacy Policy from time to time. We will notify you of any changes by posting the new Privacy Policy on this page and updating the "Effective Date".

---

## 6. Contact Us
If you have any questions, concerns, or requests regarding this Privacy Policy, please contact us:
- **Company Name:** Northfield Software LTD
- **Developer:** Maani Singh
- **Registered Address:** 89 Queens Head Road, Birmingham, UK
- **Support Email:** `maanindersinghsidhu@gmail.com`
- **Phone:** `+447821354276`
- **Policy URL:** `https://maansinghsidhu.github.io/northfield-software-ltd/privacy-policy.html#pace-band`
