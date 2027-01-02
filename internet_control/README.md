# Contrôle réseau des applications

Application Windows 11 en Python avec une interface Tkinter. Elle permet de bloquer les connexions réseau sortantes d’un programme `.exe` et de supprimer ces blocages depuis la liste.

## Fonctionnement

L’application utilise les commandes PowerShell du Pare-feu Windows :

- `New-NetFirewallRule` crée une règle `Outbound` / `Block` pour le fichier `.exe` choisi ;
- `Get-NetFirewallRule` liste les règles créées par cette application ;
- `Remove-NetFirewallRule` supprime le blocage sélectionné.

**Important :** une règle de blocage sortant concerne Internet et le réseau local. L’application ne fait pas de distinction entre les deux.

## Prérequis

- Windows 11 avec PowerShell ;
- Python 3.10 ou plus récent, avec Tkinter ;
- droits administrateur pour créer ou supprimer des règles du Pare-feu.

Aucune bibliothèque Python tierce n’est nécessaire.

## Lancer l’application

Ouvrez un terminal **en tant qu’administrateur**, placez-vous à la racine du dépôt, puis exécutez :

```powershell
py -m internet_control
```

Cliquez sur **Bloquer un programme…** et sélectionnez le fichier `.exe` de l’application à bloquer. Sélectionnez ensuite une ligne et cliquez sur **Autoriser le programme sélectionné** pour supprimer son blocage.

## Tests

Les tests simulent PowerShell et peuvent être exécutés sur n’importe quel système avec Python :

```powershell
python -m unittest discover -s internet_control/tests -v
```
