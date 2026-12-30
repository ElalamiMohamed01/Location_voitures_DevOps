"""Exercise workflow guardrails and shell branches offline, with fake tools."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
import xml.etree.ElementTree as ET

import yaml

ROOT = Path(__file__).resolve().parents[2]
WORKFLOWS = ROOT / ".github/workflows"
SHA = "a" * 40
REPOSITORY = "ElalamiMohamed01/Location_voitures_DevOps"


def workflow(name):
    return yaml.load((WORKFLOWS / name).read_text(encoding="utf-8"), Loader=yaml.BaseLoader)


CI = workflow("ci-cd.yml")
PRODUCTION = workflow("production.yml")
JOBS = CI["jobs"]
VERIFY = {step.get("name"): step for step in JOBS["verify"]["steps"] if step.get("name")}


class PipelineTests(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.tmp = Path(directory.name)
        self.summary = self.tmp / "summary"
        self.env = {
            "PATH": str(self.tmp) + os.pathsep + os.environ["PATH"],
            "GITHUB_STEP_SUMMARY": str(self.summary),
            "GITHUB_OUTPUT": str(self.tmp / "output"),
            "GITHUB_SHA": SHA,
            "GITHUB_REPOSITORY": REPOSITORY,
            "GITHUB_REF": "refs/heads/main",
            "IMAGE_TAG": SHA,
            "SONAR_TOKEN": "",
            "SONAR_HOST_URL": "",
            "SONAR_PROJECT_KEY": "",
            "SONAR_ORGANIZATION": "",
        }

    def fake(self, name, source):
        tool = self.tmp / name
        tool.write_text("#!/bin/bash\n" + source + "\n", encoding="utf-8")
        tool.chmod(0o700)

    def shell(self, step, **env):
        return subprocess.run(["bash", "-eo", "pipefail", "-c", step["run"]], cwd=self.tmp,
                              capture_output=True, text=True, timeout=10, env={**self.env, **env})

    def test_triggers_and_release_dependencies(self):
        self.assertEqual(CI["on"]["push"]["branches"], ["**"])
        self.assertEqual(CI["on"]["pull_request"]["branches"], ["**"])
        publish = JOBS["publish-image"]
        self.assertIn("verify", publish["needs"])
        self.assertIn("infrastructure" if "infrastructure" in JOBS else "pipeline-tests", publish["needs"])
        condition = "github.event_name == 'push' && (github.ref == 'refs/heads/main' || github.ref == 'refs/heads/develop')"
        self.assertEqual(publish["if"], condition)
        for name in ("Save the exact scanned image", "Transfer scanned image to publishing job"):
            self.assertEqual(VERIFY[name]["if"], condition)
        self.assertIn("docker save", VERIFY["Save the exact scanned image"]["run"])
        publish_commands = " ".join(s.get("run", "") for s in publish["steps"])
        self.assertIn("docker load", publish_commands)
        self.assertNotIn("docker build", publish_commands)
        self.assertIn("docker push", publish_commands)
        self.assertIn("sha256:", publish_commands)
        self.assertEqual(publish["steps"][0]["with"]["name"], VERIFY["Transfer scanned image to publishing job"]["with"]["name"])
        self.assertEqual(JOBS["deploy-staging"]["needs"], ["publish-image", "staging-status"])
        self.assertIn("github.event_name == 'push'", JOBS["deploy-staging"]["if"])
        self.assertIn("refs/heads/develop", JOBS["deploy-staging"]["if"])
        self.assertIn("vars.STAGING_ENABLED == 'true'", JOBS["deploy-staging"]["if"])

    def test_security_gates_and_reports(self):
        for name in ("Scan filesystem", "Scan image"):
            step = VERIFY[name]
            self.assertNotIn("continue-on-error", step)
            self.assertNotIn("if", step)
            for key, value in {"severity": "CRITICAL", "exit-code": "1", "ignore-unfixed": "false",
                               "limit-severities-for-sarif": "true"}.items():
                self.assertEqual(step["with"][key], value)
        self.assertNotIn("continue-on-error", JOBS["verify"])
        self.assertNotIn("always()", JOBS["publish-image"]["if"])
        self.assertIn("failBuildOnCVSS=9", VERIFY["Scan Maven dependencies"]["run"])
        self.assertEqual(VERIFY["Scan Maven dependencies"]["env"]["NVD_API_KEY"], "${{ secrets.NVD_API_KEY }}")
        self.assertIn("GITHUB_TOKEN", VERIFY["Check for committed secrets"]["env"])
        self.assertIn("clean verify checkstyle:check", VERIFY["Maven tests, coverage and Checkstyle"]["run"])
        self.assertIn("spotbugs-maven-plugin", VERIFY["Static analysis and SAST (SpotBugs and FindSecBugs)"]["run"])
        self.assertIn("findsecbugs-plugin", (ROOT / "pom.xml").read_text(encoding="utf-8"))
        ET.parse(ROOT / "pom.xml")
        reports = VERIFY["Upload security and coverage reports"]
        self.assertEqual(reports["if"], "always()")
        self.assertEqual(reports["with"]["if-no-files-found"], "error")
        for report in ("jacoco", "surefire", "dependency-check", "spotbugs", "trivy-fs.sarif", "trivy-image.sarif"):
            self.assertIn(report, reports["with"]["path"])

    def test_permissions_and_manual_production(self):
        self.assertEqual(CI["permissions"], {"contents": "read"})
        for name, job in JOBS.items():
            permissions = job.get("permissions", CI["permissions"])
            self.assertEqual(permissions.get("packages") == "write", name == "publish-image")
            self.assertEqual(permissions.get("id-token") == "write", name == "deploy-staging")
        self.assertEqual(set(PRODUCTION["on"]), {"workflow_dispatch"})
        self.assertEqual(PRODUCTION["permissions"], {})
        release = PRODUCTION["jobs"]["verify-release"]
        self.assertEqual(release["permissions"], {"actions": "read"})
        deploy = PRODUCTION["jobs"]["deploy-production"]
        self.assertEqual(deploy["needs"], "verify-release")
        self.assertEqual(deploy["environment"], "production")
        self.assertEqual(deploy["if"], "github.ref == 'refs/heads/main'")
        self.assertEqual(deploy["permissions"], {"contents": "read", "id-token": "write"})
        for job in (JOBS["deploy-staging"], deploy):
            for step in job["steps"]:
                if "run" in step:
                    for script in ("check-deployment.sh", "rollout.sh"):
                        if script in step["run"]:
                            self.assertTrue((ROOT / "scripts" / script).is_file())

    def test_sonar_unconfigured(self):
        self.fake("mvn", "exit 42")
        sonar = VERIFY["SonarQube analysis (when configured)"]
        for env in ({}, {"SONAR_HOST_URL": "https://sonar.invalid"}, {"SONAR_TOKEN": "test-only"}):
            result = self.shell(sonar, **env)
            self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("Sonar non exécuté", self.summary.read_text(encoding="utf-8"))

    def test_sonar_invocation_and_failure(self):
        self.fake("mvn", 'printf "%s\\n" "$@"; exit "${FAKE_EXIT:-0}"')
        sonar = VERIFY["SonarQube analysis (when configured)"]
        self.assertEqual(sonar["env"]["SONAR_TOKEN"], "${{ secrets.SONAR_TOKEN }}")
        env = {"SONAR_TOKEN": "test-only", "SONAR_HOST_URL": "https://sonar.invalid"}
        failed = self.shell(sonar, **env, FAKE_EXIT="7")
        self.assertEqual(failed.returncode, 7)
        self.assertFalse(self.summary.exists())
        result = self.shell(sonar, **env, SONAR_ORGANIZATION="demo")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("-Dsonar.qualitygate.wait=true", result.stdout)
        self.assertIn("-Dsonar.organization=demo", result.stdout)
        self.assertIn("-Dsonar.projectKey=location-voitures", result.stdout)
        self.assertNotIn("test-only", result.stdout + result.stderr + self.summary.read_text(encoding="utf-8"))
        self.assertIn("Sonar exécuté", self.summary.read_text(encoding="utf-8"))

    def test_reports_required_before_publication(self):
        step = VERIFY["Require coverage and security reports"]
        self.assertNotEqual(self.shell(step).returncode, 0)
        for name in ("target/site/jacoco/jacoco.xml", "target/checkstyle-result.xml",
                     "target/dependency-check/dependency-check-report.json", "trivy-fs.sarif", "trivy-image.sarif"):
            path = self.tmp / name
            path.parent.mkdir(exist_ok=True, parents=True)
            path.write_text("example")
        self.assertEqual(self.shell(step).returncode, 0)
        path.write_text("")
        self.assertNotEqual(self.shell(step).returncode, 0)

    def test_published_digest_required(self):
        step = next(s for s in JOBS["publish-image"]["steps"] if s.get("id") == "publish")
        self.fake("docker", 'if [[ "$1" == "image" ]]; then echo "${FAKE_DIGEST:-}"; fi')
        image = "ghcr.io/" + REPOSITORY.lower()
        digest = "sha256:" + "a" * 64
        for ref in ("", image + "@sha256:bad", "ghcr.io/other/app@" + digest):
            self.assertNotEqual(self.shell(step, FAKE_DIGEST=ref).returncode, 0)
            self.assertFalse((self.tmp / "image-reference.txt").exists())
        self.assertEqual(self.shell(step, FAKE_DIGEST=image + "@" + digest).returncode, 0)
        self.assertEqual((self.tmp / "image-reference.txt").read_text().strip(), image + "@" + digest)

    def test_production_ref_and_sha_validation(self):
        step = PRODUCTION["jobs"]["verify-release"]["steps"][0]
        self.fake("gh", "echo 12345")
        for env in ({"GITHUB_REF": "refs/heads/develop"}, {"IMAGE_TAG": "latest"}, {"IMAGE_TAG": "b" * 40}):
            self.assertNotEqual(self.shell(step, **env).returncode, 0)
        self.assertEqual(self.shell(step).returncode, 0)
        self.fake("gh", "echo ''")
        self.assertNotEqual(self.shell(step).returncode, 0)

    def test_production_digest_validation(self):
        step = PRODUCTION["jobs"]["verify-release"]["steps"][-1]
        release = self.tmp / "release"
        release.mkdir()
        ref = release / "image-reference.txt"
        digest = "sha256:" + "a" * 64
        image = "ghcr.io/" + REPOSITORY.lower()
        for value in (image + ":latest", image + "@sha256:bad", "ghcr.io/other/project@" + digest):
            ref.write_text(value + "\n")
            self.assertNotEqual(self.shell(step).returncode, 0)
        ref.write_text(image + "@" + digest + "\n")
        self.assertEqual(self.shell(step).returncode, 0)
        self.assertEqual((self.tmp / "output").read_text().strip(), "digest=" + digest)
