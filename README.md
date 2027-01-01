# Contact favori

Application Android avec un widget d’écran d’accueil pour appeler directement un contact favori.

## Utilisation

1. Ouvrir l’application et accepter les autorisations **Contacts** et **Téléphone**.
2. Appuyer sur **Choisir un contact** et sélectionner le contact favori.
3. Si le contact possède plusieurs numéros, choisir dans la liste celui à appeler.
4. La photo du contact est utilisée automatiquement si elle est disponible. Tu peux aussi appuyer sur **Choisir une photo** pour sélectionner une image personnalisée.
5. Ajouter le widget **Contact favori** depuis le launcher du téléphone.
6. Appuyer sur le widget ou sur le badge téléphone pour lancer l’appel.

Le widget occupe une cellule **1 × 1** et affiche la photo circulaire avec le badge téléphone.

L’appel utilise l’action Android `ACTION_CALL` et ne passe pas par l’écran du composeur. La permission `CALL_PHONE` est donc nécessaire. Sans contact configuré ou sans cette permission, le widget ouvre l’application pour la configuration.

Le contact favori, son numéro et sa photo sont stockés localement dans l’application.

## Compilation

```bash
./gradlew :app:assembleDebug
```
