# Pattern engine

The site draws a wave from the code that the reader types. This module turns that code into the wave. It is a Kotlin/JS build of the pattern classes of `jindong-core`, plus a small reader for the pattern DSL. So the picture shows what the library calculates, and an example that the library refuses is refused here too.

`dist/` is in the repository, so you can work on the site without Gradle. Build it again after you change this module, or the pattern classes in `jindong-core`:

```sh
./gradlew -p documentation/engine jsBrowserProductionLibraryDistribution
cp documentation/engine/build/dist/js/productionLibrary/*.mjs documentation/engine/build/dist/js/productionLibrary/*.d.mts documentation/engine/dist/
```

Then run the tests:

```sh
node --test documentation/engine/test/limits.test.mjs
```

A workflow does the same and fails when `dist/` is out of date.

The reader knows the DSL, numbers, `val`, and simple arithmetic. It does not run other Kotlin code.
