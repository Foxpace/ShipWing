# JVM tests

Run from the root with JDK 17 and Android SDK 37.1.

~~~sh
./gradlew :app:testDebugUnitTest
./gradlew :app:testDebugUnitTest --tests 'com.tomasrepcik.shipwing.architecture.*'
./gradlew check
~~~

The last command includes Android lint, Detekt and the JVM suites. [Architecture tests](java/com/tomasrepcik/shipwing/architecture) inspect compiled dependencies and Kotlin metadata for screen contracts, workflow ownership and infrastructure access.

Use Given, When and Then in test names and comments. Configure fakes in Given, exercise the production interface in When and assert observable results in Then. Use [shared fixtures](../sharedTest/kotlin/com/tomasrepcik/shipwing/testing) in both suites and [JVM fixtures](java/com/tomasrepcik/shipwing/testing) for coroutine tests.

See [device tests](../androidTest/README.md) for UI, persistence and installation.
