#!/bin/sh
set -eu
exec sh .github/scripts/verify-release-jar-manifest.sh build/libs/passbird.jar "${EXPECTED_RELEASE_VERSION:?planned release version is required}"
