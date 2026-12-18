# claude/dreamy-mendel-rhjx6i @ 1be7fed

- время: 2026-12-18T20:30:32Z
- сборка: failure
- запуск: https://github.com/svladimir-cloud/harness-android/actions/runs/50381962509

## Ошибки
```
ParseTest > contextCost FAILED
> Task :app:testDebugUnitTest FAILED
* What went wrong:
BUILD FAILED in 1m 32s
```
## Хвост
```
> Task :app:compileDebugJavaWithJavac NO-SOURCE
> Task :app:processDebugJavaRes
> Task :app:bundleDebugClassesToCompileJar
> Task :app:compileReleaseJavaWithJavac NO-SOURCE
> Task :app:bundleDebugClassesToRuntimeJar
> Task :app:compileDebugUnitTestKotlin
> Task :app:dexBuilderRelease
> Task :app:compileDebugUnitTestJavaWithJavac NO-SOURCE
> Task :app:processDebugUnitTestJavaRes

> Task :app:testDebugUnitTest

ParseTest > contextCost FAILED
    org.junit.ComparisonFailure at ParseTest.kt:66

72 tests completed, 1 failed

> Task :app:testDebugUnitTest FAILED
> Task :app:finalizeTestRoborazziDebug
gradle/actions: Writing build results to /home/runner/work/_temp/.gradle-actions/build-results/gradle-1797625745029.json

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

BUILD FAILED in 1m 32s
64 actionable tasks: 64 executed
```
