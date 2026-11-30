# GitHub release distribution

Official GitHub releases publish an executable asset named `passbird.jar`.
The JAR reports the release version and runs on the supported minimum runtime,
Java 17, using the documented [startup syntax](../terminal/startup.md). The
release candidate workflow checks the manifest version and runs the application
smoke test on its Java matrix before publication.

Stable GitHub releases use plain semantic version tags. GitHub's Latest
endpoint identifies the newest stable release. Manual development publication
creates prereleases, which are visible in the releases list and leave Latest
available for the stable channel.

[Passbird-Updater](https://github.com/christianpflugradt/Passbird-Updater)
consumes the named asset. Its default channel follows stable releases, and its
development channel requires explicit selection.
