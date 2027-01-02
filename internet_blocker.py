from __future__ import annotations

import hashlib
import json
import os
import subprocess
import tkinter as tk
from dataclasses import dataclass
from pathlib import Path
from tkinter import filedialog, messagebox, ttk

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


class InternetBlockerApp:
    def __init__(self, root: tk.Tk) -> None:
        self.root = root
        self.root.title("Contrôle réseau des applications")
        self.root.geometry("760x420")
        self.root.minsize(640, 360)
        self._applications: list[BlockedApplication] = []

        container = ttk.Frame(root, padding=12)
        container.pack(fill="both", expand=True)

        ttk.Label(
            container,
            text="Programmes bloqués",
            font=("Segoe UI", 12, "bold"),
        ).pack(anchor="w")
        ttk.Label(
            container,
            text=(
                "Les connexions réseau sortantes sont bloquées pour les programmes sélectionnés. "
                "Cela concerne Internet et le réseau local."
            ),
            wraplength=700,
        ).pack(anchor="w", pady=(4, 12))

        self.tree = ttk.Treeview(
            container,
            columns=("application", "path"),
            show="headings",
            selectmode="browse",
        )
        self.tree.heading("application", text="Application")
        self.tree.heading("path", text="Fichier .exe")
        self.tree.column("application", width=180, anchor="w")
        self.tree.column("path", width=520, anchor="w")
        self.tree.pack(fill="both", expand=True)

        buttons = ttk.Frame(container)
        buttons.pack(fill="x", pady=(12, 0))
        ttk.Button(
            buttons,
            text="Bloquer un programme…",
            command=self.block_program,
        ).pack(side="left")
        ttk.Button(
            buttons,
            text="Autoriser le programme sélectionné",
            command=self.unblock_selected,
        ).pack(side="left", padx=(8, 0))
        ttk.Button(
            buttons,
            text="Actualiser",
            command=self.refresh,
        ).pack(side="left", padx=(8, 0))

        self.status = tk.StringVar(value="Chargement…")
        ttk.Label(container, textvariable=self.status).pack(anchor="w", pady=(8, 0))
        self.root.after(100, self.refresh)

    def block_program(self) -> None:
        path = filedialog.askopenfilename(
            parent=self.root,
            title="Choisir un programme à bloquer",
            filetypes=(("Applications Windows", "*.exe"),),
        )
        if not path:
            return

        try:
            block_application(path)
        except (FirewallError, ValueError, OSError) as exc:
            self._show_error(exc)
            return

        self.refresh()
        messagebox.showinfo(
            "Programme bloqué",
            "Le programme a été bloqué avec succès.",
            parent=self.root,
        )

    def unblock_selected(self) -> None:
        selection = self.tree.selection()
        if not selection:
            messagebox.showwarning(
                "Aucune sélection",
                "Sélectionnez d’abord un programme dans la liste.",
                parent=self.root,
            )
            return

        application = self._applications[int(selection[0])]
        try:
            remove_blocked_application(application.rule_name)
        except (FirewallError, ValueError, OSError) as exc:
            self._show_error(exc)
            return

        self.refresh()
        messagebox.showinfo(
            "Programme autorisé",
            "La règle de blocage a été supprimée.",
            parent=self.root,
        )

    def refresh(self) -> None:
        try:
            applications = list_blocked_applications()
        except (FirewallError, OSError) as exc:
            self._applications = []
            self._clear_tree()
            self.status.set("Impossible de lire les règles du Pare-feu.")
            self._show_error(exc)
            return

        self._applications = applications
        self._clear_tree()
        for index, application in enumerate(applications):
            self.tree.insert(
                "",
                "end",
                iid=str(index),
                values=(Path(application.path).name, application.path),
            )
        self.status.set(f"{len(applications)} programme(s) bloqué(s).")

    def _clear_tree(self) -> None:
        for item in self.tree.get_children():
            self.tree.delete(item)

    def _show_error(self, error: Exception) -> None:
        message = str(error)
        if "access is denied" in message.lower() or "accès refusé" in message.lower():
            message += "\n\nRelancez l’application en tant qu’administrateur."
        messagebox.showerror("Contrôle réseau", message, parent=self.root)


def main() -> None:
    root = tk.Tk()
    InternetBlockerApp(root)
    root.mainloop()


if __name__ == "__main__":
    main()
