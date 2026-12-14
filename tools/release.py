# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright 2026 Jeremiah Ticket and the Hermod contributors
"""Prepares a stable release of Hermod for Android on dev, as one commit, ready to bring main up to:

    python tools/release.py 0.1.0
    python tools/release.py 0.1.0 --date 2026-12-20

On dev, CHANGELOG.md's newest notes are under "## [<next version>] Unreleased". The release turns
that heading into "## [<version>] <date>", so main, which holds only releases, never says
Unreleased, and sets baseVersionName in app/build.gradle.kts, in the same commit. Then push main,
and once release.yml has published the release, start the next version's notes on dev and push it:

    git push origin dev:main
    python tools/release.py --next
    git push origin dev

As Heidrun's tools/release.py, without its F-Droid metadata.
"""
import argparse
import datetime
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[1]
GRADLE = ROOT / "app" / "build.gradle.kts"
CHANGELOG = ROOT / "CHANGELOG.md"
# The heading of the notes not released yet, on dev: "## [0.1.1] Unreleased", or "## [Unreleased]".
UNRELEASED = r"^## \[(?:\d+\.\d+\.\d+\] Unreleased|Unreleased\])[ \t]*\n"


def fail(message):
    print(message, file=sys.stderr)
    sys.exit(1)


def git(*args):
    return subprocess.run(["git", *args], cwd=ROOT, check=True, capture_output=True,
                          text=True).stdout.strip()


def read(path):
    """A file's text with \\n line endings, and the line ending to write it back with."""
    text = path.read_bytes().decode("utf-8")
    newline = "\r\n" if "\r\n" in text else "\n"
    return text.replace("\r\n", "\n"), newline


def write(path, text, newline):
    path.write_bytes(text.replace("\n", newline).encode("utf-8"))


def version_tuple(version):
    return tuple(int(part) for part in version.split("."))


def next_patch(version):
    parts = version.split(".")
    return ".".join(parts[:-1] + [str(int(parts[-1]) + 1)])


def base_version(gradle):
    m = re.search(r'^val baseVersionName = "(.*)"$', gradle, re.M)
    if not m:
        fail("baseVersionName wasn't found in app/build.gradle.kts.")
    return m


def require_clean():
    # Changes to tracked files only: the engine submodule's own build output doesn't count.
    if git("status", "--porcelain", "--untracked-files=no"):
        fail("There are uncommitted changes; commit them first.")


def start_next():
    """After a release, starts the next version's notes on dev, under "## [<next patch>] Unreleased"."""
    require_clean()
    gradle, _ = read(GRADLE)
    upcoming = next_patch(base_version(gradle).group(1))
    changelog, changelog_nl = read(CHANGELOG)
    if re.search(UNRELEASED, changelog, re.M):
        fail("CHANGELOG.md already has a section for unreleased notes.")
    first = re.search(r"^## \[", changelog, re.M)
    if not first:
        fail("CHANGELOG.md has no version sections.")
    changelog = changelog[:first.start()] + f"## [{upcoming}] Unreleased\n\n" + changelog[first.start():]
    write(CHANGELOG, changelog, changelog_nl)
    git("add", str(CHANGELOG))
    git("commit", "-q", "-m", f"docs: start the changelog for {upcoming}")
    print(f'Committed "## [{upcoming}] Unreleased" at the top of CHANGELOG.md. Push dev when ready.')


def release(version, date):
    if not re.fullmatch(r"\d+\.\d+\.\d+", version):
        fail(f"{version} isn't a version like 0.1.0.")
    if not re.fullmatch(r"\d{4}-\d{2}-\d{2}", date):
        fail(f"{date} isn't a date like 2026-12-20.")
    require_clean()
    if git("tag", "--list", f"v{version}") or git("ls-remote", "--tags", "origin", f"refs/tags/v{version}"):
        fail(f"v{version} is already released.")

    gradle, gradle_nl = read(GRADLE)
    m = base_version(gradle)
    if version_tuple(version) < version_tuple(m.group(1)):
        fail(f"{version} is older than the current version, {m.group(1)}.")
    gradle = gradle[:m.start(1)] + version + gradle[m.end(1):]

    changelog, changelog_nl = read(CHANGELOG)
    if re.search(rf"^## \[{re.escape(version)}\] (?!Unreleased)", changelog, re.M):
        fail(f"CHANGELOG.md already has a section for {version}.")
    m = re.search(UNRELEASED + r"(.*?)(?=^## \[|\Z)", changelog, re.M | re.S)
    if not m:
        fail('CHANGELOG.md has no section for unreleased notes, "## [<version>] Unreleased".')
    notes = m.group(1).strip()
    if not notes:
        fail("CHANGELOG.md's unreleased section is empty, so there's nothing to release.")
    changelog = changelog[:m.start()] + f"## [{version}] {date}\n\n" + notes + "\n\n" + changelog[m.end():]

    write(GRADLE, gradle, gradle_nl)
    write(CHANGELOG, changelog, changelog_nl)
    git("add", str(GRADLE), str(CHANGELOG))
    git("commit", "-q", "-m", f"chore: release {version}")
    print(f"Committed the release of {version}. Then:")
    print("    git push origin dev:main")
    print("and once the release is published:")
    print("    python tools/release.py --next")
    print("    git push origin dev")


def main():
    parser = argparse.ArgumentParser(description="Prepare a stable release of Hermod for Android.")
    parser.add_argument("version", nargs="?", help="the new version, such as 0.1.0")
    parser.add_argument("--next", action="store_true",
                        help="after a release, start the next version's notes on dev")
    parser.add_argument("--date", default=datetime.date.today().isoformat(),
                        help="the release date for the changelog, YYYY-MM-DD (default: today)")
    args = parser.parse_args()
    if args.next:
        if args.version:
            parser.error("--next takes no version; it starts the next patch's notes")
        start_next()
    elif args.version:
        release(args.version, args.date)
    else:
        parser.error("give the version to release, such as 0.1.0, or --next")


if __name__ == "__main__":
    main()
