"""Match a GitHub dispatch to a completed build, its SCM revision and its parameters."""
import base64
import json
import os
import pathlib
import re
import time
import urllib.request


def verify_build(build, sha, suite, browser):
    if build.get("building") is not False or build.get("result") != "SUCCESS":
        raise ValueError("Jenkins build has not completed successfully")
    actions = [action for action in build["actions"] if action]
    revisions = {action["lastBuiltRevision"]["SHA1"] for action in actions if action.get("lastBuiltRevision")}
    if not re.fullmatch("[0-9a-f]{40}", sha) or revisions != {sha}:
        raise ValueError("Jenkins SCM revision missing, ambiguous or different from GitHub")
    params = {p["name"]: p["value"] for action in actions for p in action.get("parameters", [])}
    expected = {"EXPECTED_SHA": sha, "SUITE": suite, "BROWSER": browser}
    if any(params.get(key) != value for key, value in expected.items()):
        raise ValueError("Jenkins parameters do not match this dispatch")


def main():
    env = os.environ
    headers = (pathlib.Path(env["RUNNER_TEMP"]) / "jenkins-response-headers").read_text()
    match = re.search(r"(?im)^location: [^\n]*/queue/item/(\d+)/?\s*$", headers)
    if not match:
        raise SystemExit("No Jenkins queue ID returned")
    root = env["JENKINS_URL"].rstrip("/")
    auth = base64.b64encode((env["JENKINS_USER"] + ":" + env["JENKINS_TOKEN"]).encode()).decode()

    class NoRedirect(urllib.request.HTTPRedirectHandler):
        def redirect_request(self, *args):
            return None

    client = urllib.request.build_opener(NoRedirect())

    def get(path):
        req = urllib.request.Request(root + path, headers={"Authorization": "Basic " + auth})
        with client.open(req, timeout=20) as response:
            return json.load(response)

    number = None
    for _ in range(300):
        if number is None:
            item = get("/queue/item/" + match[1] + "/api/json")
            if item.get("cancelled"):
                raise SystemExit("Jenkins queue item was cancelled")
            if item.get("executable"):
                number = int(item["executable"]["number"])
        if number is not None:
            build = get(f"/job/nopCommerce-E2E-Automation-Pipeline/{number}/api/json")
            if build.get("building") is False and build.get("result"):
                verify_build(build, env["GITHUB_SHA"], env["SUITE"], env["BROWSER"])
                with open(env["GITHUB_STEP_SUMMARY"], "a") as summary:
                    print(f"Jenkins build #{number} passed at {env['GITHUB_SHA']}", file=summary)
                break
        time.sleep(10)
    else:
        raise SystemExit("Timed out awaiting the Jenkins build")


if __name__ == "__main__":
    main()
