# Arcade

Small offline games for an old Android 4.1 phone (320x480): Blockpop, Spring Up, Snake, Doubles, Glide, Mines, Bricks and Blackjack. Native Java, no libraries apart from Conscrypt, which is only there so the app can reach GitHub to update itself.

## Updates

`./release.sh "What changed"` bumps the version, builds, pushes and publishes a GitHub release with the APK. The app checks for new releases when it opens (at most every 6 hours), and also from "Check for updates" at the bottom of the menu.

## Build

    gradle assembleDebug
