#!/bin/sh
# Sets up a fresh clone for development. Run once (on Windows, in Git Bash).
set -eu
cd "$(dirname "$0")/.."

# The hooks in .githooks: the commit message format, no secrets in commits,
# and the full check before each push.
git config core.hooksPath .githooks

# The hermod-client submodule (and its protocol submodule): fetch them,
# keep them in step on checkout and pull, and refuse to push a commit that
# points at one that is not pushed yet.
git submodule update --init --recursive
git config submodule.recurse true
git config push.recurseSubmodules check

# The engine is built for Android phones and the emulator.
if command -v rustup >/dev/null 2>&1; then
    rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
fi
command -v cargo-ndk >/dev/null 2>&1 || echo "Install cargo-ndk: cargo install --locked cargo-ndk"

# Work happens on dev; main only gets releases.
if git show-ref --verify --quiet refs/heads/dev && [ "$(git branch --show-current)" = main ]; then
    git switch dev
fi

echo "Ready. Branch from dev, commit as Conventional Commits, and push."
