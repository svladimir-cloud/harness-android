# ui/polish-1 @ 4d2c106

- время: 2026-12-14T14:11:40Z
- сборка: failure
- запуск: https://github.com/svladimir-cloud/harness-android/actions/runs/49305557973

## Ошибки
```
> Task :app:testReleaseUnitTest FAILED
ScreenshotTest > capture_dialog FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_empty FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_offline FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > ideas FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > capture_question FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_expanded_task FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
ScreenshotTest > now_busy FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
* What went wrong:
BUILD FAILED in 41s
```
## Хвост
```

ScreenshotTest > capture_question FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
        Caused by: java.util.concurrent.ExecutionException at AbstractFuture.java:596
            Caused by: java.io.IOException at HttpURLConnection.java:2059

ScreenshotTest > now_expanded_task FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
        Caused by: java.util.concurrent.ExecutionException at AbstractFuture.java:596
            Caused by: java.io.IOException at HttpURLConnection.java:2059

ScreenshotTest > now_busy FAILED
    java.lang.AssertionError at MavenArtifactFetcher.java:129
        Caused by: java.util.concurrent.ExecutionException at AbstractFuture.java:596
            Caused by: java.io.IOException at HttpURLConnection.java:2059

10 tests completed, 7 failed

> Task :app:finalizeTestRoborazziRelease SKIPPED
gradle/actions: Writing build results to /home/runner/work/_temp/.gradle-actions/build-results/gradle-1797257461472.json

[Incubating] Problems report is available at: file:///home/runner/work/harness-android/harness-android/build/reports/problems/problems-report.html

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:testReleaseUnitTest'.
> There were failing tests. See the report at: file:///home/runner/work/harness-android/harness-android/app/build/reports/tests/testReleaseUnitTest/index.html

* Try:
> Run with --scan to get full insights.

Deprecated Gradle features were used in this build, making it incompatible with Gradle 9.0.

You can use '--warning-mode all' to show the individual deprecation warnings and determine if they come from your own scripts or plugins.

For more on this, please refer to https://docs.gradle.org/8.14.3/userguide/command_line_interface.html#sec:command_line_warnings in the Gradle documentation.

BUILD FAILED in 41s
69 actionable tasks: 69 executed
```
