# main @ d6e99d7

- время: 2026-12-16T04:55:27Z
- сборка: failure
- запуск: https://github.com/svladimir-cloud/harness-android/actions/runs/49721842560

## Ошибки
```
ScreenshotTest > widget_now_dark FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > task_sheet_dark FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > capture_typed FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > ideas_empty FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > settings_first_run FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > ideas_filtered FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > settings_dark FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > ideas_dark FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > widget_now FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_offline_pending FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_empty FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_swipe FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > ideas FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_wallpaper FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > widget_now_empty FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > capture_idea_more FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > capture_question FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > capture_dark FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > capture_done FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > settings_cert_picked FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > task_sheet FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > widget_quick FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_busy FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_dark FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_tile_open FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_swipe_later FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
> Task :app:testDebugUnitTest FAILED
* What went wrong:
BUILD FAILED in 1m 43s
```
## Хвост
```
    java.lang.AssertionError at MavenArtifactFetcher.java:129
        Caused by: java.util.concurrent.ExecutionException at AbstractFuture.java:596
            Caused by: java.io.IOException at HttpURLConnection.java:2059

ScreenshotTest > now_tile_open FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
        Caused by: java.util.concurrent.ExecutionException at AbstractFuture.java:596
            Caused by: java.io.IOException at HttpURLConnection.java:2059

ScreenshotTest > now_swipe_later FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
        Caused by: java.util.concurrent.ExecutionException at AbstractFuture.java:596
            Caused by: java.io.IOException at HttpURLConnection.java:2059

36 tests completed, 26 failed

> Task :app:testDebugUnitTest FAILED
> Task :app:finalizeTestRoborazziDebug
> Task :app:compileReleaseKotlin
gradle/actions: Writing build results to /home/runner/work/_temp/.gradle-actions/build-results/gradle-1797396826734.json

[Incubating] Problems report is available at: file:///home/runner/work/harness-android/harness-android/build/reports/problems/problems-report.html

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:testDebugUnitTest'.
> There were failing tests. See the report at: file:///home/runner/work/harness-android/harness-android/app/build/reports/tests/testDebugUnitTest/index.html

* Try:
> Run with --scan to get full insights.

Deprecated Gradle features were used in this build, making it incompatible with Gradle 9.0.

You can use '--warning-mode all' to show the individual deprecation warnings and determine if they come from your own scripts or plugins.

For more on this, please refer to https://docs.gradle.org/8.14.3/userguide/command_line_interface.html#sec:command_line_warnings in the Gradle documentation.

BUILD FAILED in 1m 43s
59 actionable tasks: 59 executed
```
