# claude/cool-cannon-jiuezk @ 6b43c22

- время: 2026-12-16T03:34:54Z
- сборка: failure
- запуск: https://github.com/svladimir-cloud/harness-android/actions/runs/49711030883

## Ошибки
```
* What went wrong:
> Could not resolve all artifacts for configuration 'classpath'.
   > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.21.
      > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.21.
         > Could not get resource 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugin/2.1.21/kotlin-gradle-plugin-2.1.21.pom'.
            > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugin/2.1.21/kotlin-gradle-plugin-2.1.21.pom'. Received status code 429 from server: Too Many Requests
      > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.21.
         > Could not parse POM https://plugins.gradle.org/m2/org/jetbrains/kotlin/kotlin-gradle-plugin/2.1.21/kotlin-gradle-plugin-2.1.21.pom
            > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
               > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
                  > Could not get resource 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'.
                     > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'. Received status code 429 from server: Too Many Requests
               > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
                  > Could not get resource 'https://plugins.gradle.org/m2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'.
                     > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'. Received status code 429 from server: Too Many Requests
   > Could not resolve org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.21.
      > Could not resolve org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.21.
         > Could not get resource 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/compose-compiler-gradle-plugin/2.1.21/compose-compiler-gradle-plugin-2.1.21.pom'.
            > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/compose-compiler-gradle-plugin/2.1.21/compose-compiler-gradle-plugin-2.1.21.pom'. Received status code 429 from server: Too Many Requests
      > Could not resolve org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.21.
         > Could not parse POM https://plugins.gradle.org/m2/org/jetbrains/kotlin/compose-compiler-gradle-plugin/2.1.21/compose-compiler-gradle-plugin-2.1.21.pom
            > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
               > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
                  > Could not get resource 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'.
                     > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'. Received status code 429 from server: Too Many Requests
               > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
                  > Could not get resource 'https://plugins.gradle.org/m2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'.
                     > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'. Received status code 429 from server: Too Many Requests
BUILD FAILED in 39s
```
## Хвост
```
A problem occurred configuring root project 'dela'.
> Could not resolve all artifacts for configuration 'classpath'.
   > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.21.
     Required by:
         root project : > org.jetbrains.kotlin.android:org.jetbrains.kotlin.android.gradle.plugin:2.1.21
      > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.21.
         > Could not get resource 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugin/2.1.21/kotlin-gradle-plugin-2.1.21.pom'.
            > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugin/2.1.21/kotlin-gradle-plugin-2.1.21.pom'. Received status code 429 from server: Too Many Requests
      > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.21.
         > Could not parse POM https://plugins.gradle.org/m2/org/jetbrains/kotlin/kotlin-gradle-plugin/2.1.21/kotlin-gradle-plugin-2.1.21.pom
            > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
               > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
                  > Could not get resource 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'.
                     > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'. Received status code 429 from server: Too Many Requests
               > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
                  > Could not get resource 'https://plugins.gradle.org/m2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'.
                     > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'. Received status code 429 from server: Too Many Requests
   > Could not resolve org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.21.
     Required by:
         root project : > org.jetbrains.kotlin.plugin.compose:org.jetbrains.kotlin.plugin.compose.gradle.plugin:2.1.21
      > Could not resolve org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.21.
         > Could not get resource 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/compose-compiler-gradle-plugin/2.1.21/compose-compiler-gradle-plugin-2.1.21.pom'.
            > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/compose-compiler-gradle-plugin/2.1.21/compose-compiler-gradle-plugin-2.1.21.pom'. Received status code 429 from server: Too Many Requests
      > Could not resolve org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.21.
         > Could not parse POM https://plugins.gradle.org/m2/org/jetbrains/kotlin/compose-compiler-gradle-plugin/2.1.21/compose-compiler-gradle-plugin-2.1.21.pom
            > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
               > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
                  > Could not get resource 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'.
                     > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'. Received status code 429 from server: Too Many Requests
               > Could not resolve org.jetbrains.kotlin:kotlin-gradle-plugins-bom:2.1.21.
                  > Could not get resource 'https://plugins.gradle.org/m2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'.
                     > Could not GET 'https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugins-bom/2.1.21/kotlin-gradle-plugins-bom-2.1.21.pom'. Received status code 429 from server: Too Many Requests

* Try:
> Run with --stacktrace option to get the stack trace.
> Run with --info or --debug option to get more log output.
> Run with --scan to get full insights.
> Get more help at https://help.gradle.org.

BUILD FAILED in 39s
```
