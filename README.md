# AV Aviation Android App — starter source

This is an independent AV Aviation Android application, not a copy or repackaging of a third-party or government app.

## Included
- Android Studio project using Kotlin + Jetpack Compose
- Sign-in through the existing Cloudflare Worker `/api/app/login`
- Authenticated loading of published `design`, `content`, and `menu`
- Home, Services, Updates, and Profile screens
- Basic generic rendering of published JSON
- App name and primary/background colors from published design data

## Build
1. Open this folder in Android Studio.
2. Use JDK 17 and Android SDK 35; allow Gradle sync.
3. Build > Build Bundle(s) / APK(s) > Build APK(s).
4. Sign in using an active app-user account created in Generator Admin.

## Important
- This is a first foundation, not a pixel-perfect recreation of any third-party app.
- The Worker must already have its D1 tables and app routes configured. This project does not deploy or change the Worker.
- The Worker currently allows only a limited set of design fields. This app currently applies app name and primary/background colors; published menu/content are rendered as generic cards.
- Custom layouts, interactive service workflows, images, editable forms, and AI recognition are later phases.
- Source has not been compiled in this environment. Verify with Android Studio or GitHub Actions before distributing.
- No admin key, generator access key, or GitHub token is embedded in the APK.
