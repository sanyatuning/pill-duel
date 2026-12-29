# Pill Duel

Android TV puzzle game for 1–2 players with gamepads. Clear the viruses in your bottle by matching 4 of a color; combos send junk to the opponent.

Inspired by Nintendo's Dr. Mario. Pill Duel is an independent, original implementation with its own code, graphics and sounds; it is not affiliated with or endorsed by Nintendo.

Controls: D-pad or left stick to move, down to drop faster, A/Y/R1 rotate clockwise, B/X/L1 rotate counter-clockwise, START pause.

## Build & install

```sh
docker run --rm -u $(id -u):$(id -g) -v $PWD:/p -v ~/Android/Sdk:/sdk -v ~/.android:/home/gradle/.android \
  -e HOME=/home/gradle -e ANDROID_HOME=/sdk -e GRADLE_USER_HOME=/p/.gradle-home -w /p \
  gradle:8.7-jdk17 ./gradlew --no-daemon testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## License

MIT, see [LICENSE](LICENSE).
