from __future__ import annotations

import tkinter as tk
from pathlib import Path
from tkinter import filedialog, messagebox, ttk

from . import firewall


class InternetBlockerApp:
    def __init__(self, root: tk.Tk) -> None:
        self.root = root
        self.root.title("Contrôle réseau des applications")
        self.root.geometry("760x420")
        self.root.minsize(640, 360)
        self._applications: list[firewall.BlockedApplication] = []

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
            firewall.block_application(path)
        except (firewall.FirewallError, ValueError, OSError) as exc:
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
            firewall.remove_blocked_application(application.rule_name)
        except (firewall.FirewallError, ValueError, OSError) as exc:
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
            applications = firewall.list_blocked_applications()
        except (firewall.FirewallError, OSError) as exc:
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
