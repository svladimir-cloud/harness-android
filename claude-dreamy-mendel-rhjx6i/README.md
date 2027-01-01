# claude/dreamy-mendel-rhjx6i @ 367926c

- время: 2027-01-01T06:22:20Z
- сборка: failure
- запуск: https://github.com/svladimir-cloud/harness-android/actions/runs/53099919799

## Ошибки
```
> Task :app:compileDebugKotlin FAILED
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:404:134 Argument type mismatch: actual type is 'Function2<ERROR CLASS: Cannot infer type for parameter <unused var>, ERROR CLASS: Cannot infer type for parameter d, Unit>', but 'Function0<Unit>?' was expected.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:404:136 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:404:139 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:27 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:27 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:41 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:41 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:41 Unresolved reference. None of the following candidates is applicable because of a receiver type mismatch:
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:45 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:78 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:78 Not enough information to infer type argument for 'T'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:84 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:121 Unresolved reference 'due'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:137 Unresolved reference 'label'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:530:100 Argument type mismatch: actual type is 'Function2<ERROR CLASS: Cannot infer type for parameter res, ERROR CLASS: Cannot infer type for parameter <unused var>, Unit>', but 'Function0<Unit>?' was expected.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:530:102 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:530:107 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:532:53 Function invocation 'repeat(...)' expected.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:73:97 Unresolved reference 'kind'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:73:152 Unresolved reference 'payload'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:51 Unresolved reference 'kind'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:93 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:93 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:121 Unresolved reference 'payload'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:130 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:130 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:130 Unresolved reference. None of the following candidates is applicable because of a receiver type mismatch:
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:136 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:143 Unresolved reference 'has'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:161 Unresolved reference 'length'.
> Task :app:compileReleaseKotlin FAILED
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:404:134 Argument type mismatch: actual type is 'Function2<ERROR CLASS: Cannot infer type for parameter <unused var>, ERROR CLASS: Cannot infer type for parameter d, Unit>', but 'Function0<Unit>?' was expected.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:404:136 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:404:139 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:27 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:27 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:41 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:41 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:41 Unresolved reference. None of the following candidates is applicable because of a receiver type mismatch:
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:45 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:78 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:78 Not enough information to infer type argument for 'T'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:84 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:121 Unresolved reference 'due'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:405:137 Unresolved reference 'label'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:530:100 Argument type mismatch: actual type is 'Function2<ERROR CLASS: Cannot infer type for parameter res, ERROR CLASS: Cannot infer type for parameter <unused var>, Unit>', but 'Function0<Unit>?' was expected.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:530:102 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:530:107 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/MainActivity.kt:532:53 Function invocation 'repeat(...)' expected.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:73:97 Unresolved reference 'kind'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:73:152 Unresolved reference 'payload'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:51 Unresolved reference 'kind'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:93 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:93 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:121 Unresolved reference 'payload'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:130 Cannot infer type for this parameter. Specify it explicitly.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:130 Not enough information to infer type argument for 'R'.
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:130 Unresolved reference. None of the following candidates is applicable because of a receiver type mismatch:
e: file:///home/runner/work/harness-android/harness-android/app/src/main/java/ru/harness/dela/Outbox.kt:82:136 Cannot infer type for this parameter. Specify it explicitly.
```
## Хвост
```
[Incubating] Problems report is available at: file:///home/runner/work/harness-android/harness-android/build/reports/problems/problems-report.html

FAILURE: Build completed with 2 failures.

1: Task failed with an exception.
-----------
* What went wrong:
Execution failed for task ':app:compileReleaseKotlin'.
> A failure occurred while executing org.jetbrains.kotlin.compilerRunner.GradleCompilerRunnerWithWorkers$GradleKotlinCompilerWorkAction
   > Compilation error. See log for more details

* Try:
> Run with --stacktrace option to get the stack trace.
> Run with --info or --debug option to get more log output.
> Run with --scan to get full insights.
> Get more help at https://help.gradle.org.
==============================================================================

2: Task failed with an exception.
-----------
* What went wrong:
Execution failed for task ':app:compileDebugKotlin'.
> A failure occurred while executing org.jetbrains.kotlin.compilerRunner.GradleCompilerRunnerWithWorkers$GradleKotlinCompilerWorkAction
   > Compilation error. See log for more details

* Try:
> Run with --stacktrace option to get the stack trace.
> Run with --info or --debug option to get more log output.
> Run with --scan to get full insights.
> Get more help at https://help.gradle.org.
==============================================================================

Deprecated Gradle features were used in this build, making it incompatible with Gradle 9.0.

You can use '--warning-mode all' to show the individual deprecation warnings and determine if they come from your own scripts or plugins.

For more on this, please refer to https://docs.gradle.org/8.14.3/userguide/command_line_interface.html#sec:command_line_warnings in the Gradle documentation.

BUILD FAILED in 41s
56 actionable tasks: 56 executed
```
