<div align="center">
  <img src="brand_assets/fire_safety_logo_1024.png" alt="Fire & Safety Learning Logo" width="110" />

  <h1>🔥 Fire &amp; Safety Learning</h1>
  <p><strong>Learn • Practice • Protect</strong></p>

  <p>
    An Android learning app built for Fire &amp; Safety training institute students — courses, study notes, video lessons, mock exams, and progress tracking all in one place.
  </p>

  <p>
    <a href="https://iftikhariscoding.netlify.app">
      <img src="https://img.shields.io/badge/Rebuild%20in%20Progress-SpidyCoder-ff5722?style=for-the-badge&logo=github&logoColor=white" alt="Rebuild in progress by SpidyCoder" />
    </a>
    <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android" />
    <img src="https://img.shields.io/badge/Status-Active%20Rebuild-f59e0b?style=for-the-badge" alt="Active Rebuild" />
  </p>
</div>

---

## 👨‍💻 About This Rebuild

> 🚧 **Rebuild in progress by [SpidyCoder](https://iftikhariscoding.netlify.app)**

Hey there! This app is currently being rebuilt from the ground up by **[SpidyCoder](https://iftikhariscoding.netlify.app)** to make it faster, cleaner, and way nicer to use for students preparing for fire and safety certifications. The goal is simple: take a rough early build and turn it into a solid, dependable Android app with proper offline caching, smooth video playback, and clean Material 3 screens.

Want to see my other work or get in touch? Check out my portfolio here 👉 **[iftikhariscoding.netlify.app](https://iftikhariscoding.netlify.app)**

---

## 🛠️ Tech Stack

<p>
  <img src="https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Material%203-757575?style=for-the-badge&logo=materialdesign&logoColor=white" alt="Material 3" />
  <img src="https://img.shields.io/badge/Room%20DB-003B57?style=for-the-badge&logo=sqlite&logoColor=white" alt="Room Database" />
  <img src="https://img.shields.io/badge/Firebase-DD2C00?style=for-the-badge&logo=firebase&logoColor=white" alt="Firebase" />
  <img src="https://img.shields.io/badge/Cloudflare%20Workers-F38020?style=for-the-badge&logo=cloudflareworkers&logoColor=white" alt="Cloudflare Workers" />
  <img src="https://img.shields.io/badge/Media3%20ExoPlayer-0F9D58?style=for-the-badge&logo=googleplay&logoColor=white" alt="Media3 ExoPlayer" />
  <img src="https://img.shields.io/badge/Gradle%20KTS-02303A?style=for-the-badge&logo=gradle&logoColor=white" alt="Gradle Kotlin DSL" />
</p>

- **UI & Navigation:** Jetpack Compose with Material 3 and Navigation Compose
- **Local Storage:** Room Database + KSP for offline chapters, attempts, and guest progress
- **Auth & Cloud Sync:** Firebase Auth, Cloud Firestore, Cloud Functions, and Cloudflare Workers API
- **Media:** AndroidX Media3 (ExoPlayer) for in-app lesson video playback
- **Async:** Kotlin Coroutines & Flow

---

## ✨ What's Inside

- 🔐 **Student Login & Guest Mode** — Sign in via Mobile OTP or Student ID, or jump straight in as a guest with local device progress.
- 📚 **Courses & Study Materials** — Browse structured chapters, bundled PDF study notes, and institute content.
- 🎬 **Lesson Video Player** — Watch course videos right inside the app using ExoPlayer.
- 📝 **Mock Tests with Answer Locking** — Practice under exam-like conditions where confirmed answers lock in just like a real test.
- 📊 **Results & Progress Tracking** — Review past attempts, check scores, and see where you're improving over time.

---

## 🚀 Running It Locally

You'll need **Android Studio** (JDK 11+, Android SDK 36).

1. Clone this repo:
   ```bash
   git clone https://github.com/Spidycoder-AS/Fire-safety-App.git
   ```
2. Open the folder in **Android Studio** and let Gradle sync finish.
3. Copy `.env.example` to `.env` in the project root and fill in your API keys / backend URL if needed.
4. Make sure `app/google-services.json` is set up for your Firebase project.
5. Hit **Run** on an emulator or physical Android device (Android 7.0 / API 24+).

---

<div align="center">
  <p>Crafted &amp; rebuilt with ☕ by <a href="https://iftikhariscoding.netlify.app"><strong>SpidyCoder</strong></a></p>
</div>
