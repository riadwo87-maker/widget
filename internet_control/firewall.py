from __future__ import annotations

import hashlib
import json
import os
import subprocess
from dataclasses import dataclass

RULE_PREFIX = "Internet Blocker"
POWERSHELL_TIMEOUT_SECONDS = 30


class FirewallError(RuntimeError):
    pass


@dataclass(frozen=True)
class BlockedApplication:
    rule_name: str
    path: str


def normalize_executable(path: str) -> str:
    executable = os.path.abspath(os.path.expanduser(path))
    if os.path.splitext(executable)[1].lower() != ".exe":
        raise ValueError("Sélectionnez un fichier avec l’extension .exe.")
    return executable


def rule_name_for(path: str) -> str:
    executable = normalize_executable(path)
    digest = hashlib.sha256(executable.casefold().encode("utf-8")).hexdigest()[:12]
    return f"{RULE_PREFIX} - {digest}"


def _ps_quote(value: str) -> str:
    return "'" + value.replace("'", "''") + "'"


def _run_powershell(script: str) -> str:
    command = [
        "powershell.exe",
        "-NoProfile",
        "-NonInteractive",
        "-Command",
        script,
    ]
    try:
        completed = subprocess.run(
            command,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            timeout=POWERSHELL_TIMEOUT_SECONDS,
            check=False,
        )
    except FileNotFoundError as exc:
        raise FirewallError("PowerShell est introuvable sur ce PC.") from exc
    except subprocess.TimeoutExpired as exc:
        raise FirewallError("PowerShell a mis trop de temps à répondre.") from exc

    if completed.returncode != 0:
        detail = completed.stderr.strip() or completed.stdout.strip()
        if not detail:
            detail = f"PowerShell a échoué avec le code {completed.returncode}."
        raise FirewallError(detail)
    return completed.stdout


def block_application(path: str) -> BlockedApplication:
    executable = normalize_executable(path)
    if not os.path.isfile(executable):
        raise ValueError(f"Le fichier est introuvable : {executable}")

    rule_name = rule_name_for(executable)
    quoted_name = _ps_quote(rule_name)
    quoted_path = _ps_quote(executable)
    script = f"""$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Remove-NetFirewallRule -DisplayName {quoted_name} -ErrorAction SilentlyContinue
New-NetFirewallRule -DisplayName {quoted_name} -Direction Outbound -Action Block -Program {quoted_path} -Enabled True -Profile Any -Description 'Blocage réseau géré par Internet Blocker.'
"""
    _run_powershell(script)
    return BlockedApplication(rule_name=rule_name, path=executable)


def remove_blocked_application(rule_name: str) -> None:
    if not rule_name.startswith(f"{RULE_PREFIX} - "):
        raise ValueError("Cette règle ne fait pas partie d’Internet Blocker.")

    script = f"""$ErrorActionPreference = 'Stop'
Remove-NetFirewallRule -DisplayName {_ps_quote(rule_name)} -ErrorAction SilentlyContinue
"""
    _run_powershell(script)


def list_blocked_applications() -> list[BlockedApplication]:
    display_name_pattern = _ps_quote(f"{RULE_PREFIX} - *")
    script = f"""$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Get-NetFirewallRule -DisplayName {display_name_pattern} |
    Where-Object {{ $_.Enabled -eq $true -and $_.Direction -eq 'Outbound' -and $_.Action -eq 'Block' }} |
    ForEach-Object {{
        $rule = $_
        $filter = Get-NetFirewallApplicationFilter -AssociatedRule $rule.Name
        if ($null -ne $filter -and -not [string]::IsNullOrWhiteSpace($filter.Program)) {{
            [PSCustomObject]@{{
                RuleName = $rule.DisplayName
                Path = $filter.Program
            }}
        }}
    }} | ConvertTo-Json -Compress
"""
    output = _run_powershell(script).strip().lstrip("\ufeff").strip()
    if not output:
        return []

    try:
        payload = json.loads(output)
    except json.JSONDecodeError as exc:
        raise FirewallError("La réponse de PowerShell est illisible.") from exc

    if payload is None:
        return []
    if isinstance(payload, dict):
        payload = [payload]
    if not isinstance(payload, list):
        raise FirewallError("La réponse de PowerShell a un format inattendu.")

    applications = []
    for item in payload:
        if not isinstance(item, dict):
            continue
        rule_name = item.get("RuleName")
        path = item.get("Path")
        if isinstance(rule_name, str) and isinstance(path, str) and path:
            applications.append(BlockedApplication(rule_name=rule_name, path=path))
    return applications
