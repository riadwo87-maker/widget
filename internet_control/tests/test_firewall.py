import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from internet_control import firewall


class FirewallTests(unittest.TestCase):
    def test_normalize_executable_rejects_other_extensions(self):
        with self.assertRaises(ValueError):
            firewall.normalize_executable("programme.txt")

    def test_rule_name_is_stable_and_case_insensitive(self):
        first = firewall.rule_name_for("/Apps/Chrome.exe")
        second = firewall.rule_name_for("/apps/chrome.EXE")

        self.assertEqual(first, second)
        self.assertTrue(first.startswith("Internet Blocker - "))

    def test_block_application_creates_outbound_block_rule(self):
        with tempfile.TemporaryDirectory() as directory:
            executable = Path(directory) / "mon app's.exe"
            executable.touch()
            with mock.patch.object(firewall, "_run_powershell", return_value="") as run:
                result = firewall.block_application(str(executable))

        script = run.call_args.args[0]
        self.assertIn("New-NetFirewallRule", script)
        self.assertIn("-Direction Outbound", script)
        self.assertIn("-Action Block", script)
        self.assertIn("mon app''s.exe", script)
        self.assertEqual(result.path, os.path.abspath(executable))

    def test_block_application_requires_existing_file(self):
        with tempfile.TemporaryDirectory() as directory:
            missing = Path(directory) / "missing.exe"
            with self.assertRaises(ValueError):
                firewall.block_application(str(missing))

    def test_remove_application_deletes_only_managed_rule(self):
        rule_name = "Internet Blocker - abc123"
        with mock.patch.object(firewall, "_run_powershell", return_value="") as run:
            firewall.remove_blocked_application(rule_name)

        script = run.call_args.args[0]
        self.assertIn("Remove-NetFirewallRule", script)
        self.assertIn(rule_name, script)

    def test_remove_application_rejects_unmanaged_rule(self):
        with self.assertRaises(ValueError):
            firewall.remove_blocked_application("Règle quelconque")

    def test_list_applications_parses_powershell_json(self):
        payload = [
            {
                "RuleName": "Internet Blocker - abc123",
                "Path": r"C:\Apps\Chrome.exe",
            }
        ]
        with mock.patch.object(
            firewall,
            "_run_powershell",
            return_value=json.dumps(payload),
        ):
            applications = firewall.list_blocked_applications()

        self.assertEqual(
            applications,
            [
                firewall.BlockedApplication(
                    rule_name="Internet Blocker - abc123",
                    path=r"C:\Apps\Chrome.exe",
                )
            ],
        )

    def test_list_applications_accepts_single_json_object(self):
        payload = {
            "RuleName": "Internet Blocker - abc123",
            "Path": r"C:\Apps\Chrome.exe",
        }
        with mock.patch.object(
            firewall,
            "_run_powershell",
            return_value=json.dumps(payload),
        ):
            applications = firewall.list_blocked_applications()

        self.assertEqual(len(applications), 1)

    def test_list_applications_filters_enabled_rules_in_powershell(self):
        with mock.patch.object(
            firewall,
            "_run_powershell",
            return_value="",
        ) as run:
            firewall.list_blocked_applications()

        script = run.call_args.args[0]
        self.assertNotIn("-Enabled True", script)
        self.assertIn("$_.Enabled -eq $true", script)

    def test_list_applications_handles_empty_output(self):
        with mock.patch.object(firewall, "_run_powershell", return_value=""):
            self.assertEqual(firewall.list_blocked_applications(), [])

    def test_powershell_failure_raises_firewall_error(self):
        completed = mock.Mock(returncode=1, stderr="Access is denied.", stdout="")
        with mock.patch.object(firewall.subprocess, "run", return_value=completed):
            with self.assertRaisesRegex(firewall.FirewallError, "Access is denied"):
                firewall.list_blocked_applications()


if __name__ == "__main__":
    unittest.main()
