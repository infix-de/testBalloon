## Android app whose test suites do not run

This template adds to `android-app`. Its host-side tests use the JUnit Platform with JUnit Jupiter, and it contains a Jupiter test alongside TestBalloon's `SimpleSuite`.

TestBalloon needs JUnit 4 on Android's host side. The JUnit Platform runs JUnit 4 only if the vintage engine is present, which requires the Gradle property `vintageEngine=true`. Without it, the Jupiter test runs, but `SimpleSuite` does not.
