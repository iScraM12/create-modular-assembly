# Create: Modular Assembly - release notes for GitHub releases.
# Written with the help of Claude, an AI assistant by Anthropic.
#
# Usage: python3 tools/release/notes.py <version> <notes.md>
# Writes the notes for <version> (its CHANGELOG.md entry, the requirements from
# gradle.properties and the AI footer) to <notes.md> and prints "true" when the
# version is a pre-release (heading marked "(beta)" or "(alpha)"), else "false".
# Fails when CHANGELOG.md has no entry for the version.

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def changelog_entry(version):
    heading = None
    body = []
    for line in (ROOT / "CHANGELOG.md").read_text(encoding="utf-8").splitlines():
        if line.startswith("## "):
            if heading is not None:
                break
            if line[3:].split()[0] == version:
                heading = line
            continue
        if heading is not None:
            body.append(line)
    if heading is None:
        sys.exit(f"CHANGELOG.md has no entry for {version}")
    return heading, "\n".join(body).strip()


def properties():
    props = {}
    for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines():
        if "=" in line and not line.lstrip().startswith("#"):
            key, value = line.split("=", 1)
            props[key.strip()] = value.strip()
    return props


def requirements(props):
    create = props.get("create_version_range", "")
    match = re.fullmatch(r"\[([^,]+),([^)\]]+)\)", create)
    create_text = f"Create {match.group(1)} or newer below {match.group(2)}" if match else f"Create {create}"
    return (f"Requires Minecraft {props['minecraft_version']} with NeoForge "
            f"{props.get('neo_min_version', props.get('neo_version'))} or newer, and {create_text}.")


def main():
    if len(sys.argv) != 3:
        sys.exit("usage: notes.py <version> <notes.md>")
    version, out = sys.argv[1], sys.argv[2]
    heading, body = changelog_entry(version)
    pre = bool(re.search(r"\((beta|alpha)\)", heading, re.I)) or bool(re.search(r"-(beta|alpha)", version, re.I))
    notes = "\n\n".join([
        body,
        requirements(properties()),
        "---\nThis mod was made with the help of Claude, an AI assistant by Anthropic: "
        "its code, textures and texts. See the README for details.",
    ])
    Path(out).write_text(notes + "\n", encoding="utf-8")
    print("true" if pre else "false")


if __name__ == "__main__":
    main()
