#!/usr/bin/env python3
import argparse
import base64
import html
import json
import re
import subprocess
import sys
from pathlib import Path

REPO = "albrivas/GasGuru"
DEFAULT_BASE = "develop"
EVIDENCE_BRANCH = "qa-evidence"
EVIDENCE_IMAGE_WIDTH = 240
LOCAL_IMAGE = re.compile(r"(?<!`)!\[([^\]]*)\]\((/[^)\s]+\.(?:png|jpe?g))\)(?!`)")


def gh(*args, stdin=None, check=True):
    result = subprocess.run(["gh", *args], input=stdin, capture_output=True, text=True)
    if check and result.returncode != 0:
        sys.exit(f"FAILED: gh {' '.join(args[:3])}\n{result.stderr.strip()}")
    return result


def ensure_evidence_branch(base_branch):
    if gh("api", f"repos/{REPO}/branches/{EVIDENCE_BRANCH}", check=False).returncode == 0:
        return
    base_sha = gh("api", f"repos/{REPO}/git/ref/heads/{base_branch}", "--jq", ".object.sha").stdout.strip()
    gh("api", "-X", "POST", f"repos/{REPO}/git/refs",
       "-f", f"ref=refs/heads/{EVIDENCE_BRANCH}", "-f", f"sha={base_sha}")


def upload(local_path, remote_path):
    data = Path(local_path)
    if not data.is_file():
        sys.exit(f"FAILED: evidence file not found: {local_path}")
    existing = gh("api", f"repos/{REPO}/contents/{remote_path}?ref={EVIDENCE_BRANCH}",
                  "--jq", ".sha", check=False)
    payload = {
        "message": f"chore: add qa evidence {remote_path}",
        "content": base64.b64encode(data.read_bytes()).decode(),
        "branch": EVIDENCE_BRANCH,
    }
    if existing.returncode == 0:
        payload["sha"] = existing.stdout.strip()
    gh("api", "-X", "PUT", f"repos/{REPO}/contents/{remote_path}", "--input", "-",
       stdin=json.dumps(payload))
    return f"https://github.com/{REPO}/blob/{EVIDENCE_BRANCH}/{remote_path}?raw=true"


def html_attribute(value):
    return html.escape(value, quote=True).replace("|", "&#124;")


def image_tag(url, alt):
    return (f'<img src="{html_attribute(url)}" alt="{html_attribute(alt)}" '
            f'width="{EVIDENCE_IMAGE_WIDTH}">')


def replace_local_images(body, url_for):
    return LOCAL_IMAGE.sub(lambda match: image_tag(url_for(match.group(2)), match.group(1)), body)


def parse_args():
    parser = argparse.ArgumentParser(
        description=(
            "Open or update a Pull Request on albrivas/GasGuru. "
            "Local screenshots referenced as ![alt](/abs/path.png) in the body file "
            f"are uploaded to the '{EVIDENCE_BRANCH}' branch and rewritten to <img> tags."
        )
    )
    parser.add_argument("branch", help="Head branch of the pull request")
    parser.add_argument("title", help="Pull request title (English, e.g. 'Feat - Short description')")
    parser.add_argument("body_file", help="Path to markdown file with the pull request body")
    parser.add_argument(
        "base",
        nargs="?",
        default=DEFAULT_BASE,
        help=f"Base branch for the pull request (default: {DEFAULT_BASE})",
    )
    return parser.parse_args()


def main():
    args = parse_args()
    branch = args.branch
    title = args.title
    body_file = args.body_file
    base = args.base

    body = Path(body_file).read_text()

    local_paths = sorted({local_path for _, local_path in LOCAL_IMAGE.findall(body)})
    if local_paths:
        missing = [local_path for local_path in local_paths if not Path(local_path).is_file()]
        if missing:
            sys.exit(f"FAILED: evidence file not found: {missing[0]}")
        ensure_evidence_branch(DEFAULT_BASE)
        folder = branch.replace("/", "-")
        urls = {
            local_path: upload(local_path, f"{folder}/{Path(local_path).name}")
            for local_path in local_paths
        }
        body = replace_local_images(body, urls.__getitem__)
    Path(body_file).write_text(body)

    existing = gh("pr", "view", branch, "-R", REPO, "--json", "url,state", check=False)
    if existing.returncode == 0 and json.loads(existing.stdout)["state"] == "OPEN":
        gh("pr", "edit", branch, "-R", REPO, "--title", title, "--body-file", body_file)
        print(f"UPDATED {json.loads(existing.stdout)['url']}")
        return
    created = gh("pr", "create", "-R", REPO, "--base", base, "--head", branch,
                 "--title", title, "--body-file", body_file)
    print(f"OPENED {created.stdout.strip()}")


if __name__ == "__main__":
    main()
