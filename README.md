# Contact favori

Application Android avec un widget d’écran d’accueil pour appeler directement un contact favori.

## Utilisation

1. Ouvrir l’application et accepter les autorisations **Contacts** et **Téléphone**.
2. Appuyer sur **Choisir un contact** et sélectionner le contact favori.
3. Si le contact possède plusieurs numéros, choisir dans la liste celui à appeler.
4. Ajouter le widget **Contact favori** depuis le launcher du téléphone.
5. Appuyer sur le widget ou sur **Appeler** pour lancer l’appel.

L’appel utilise l’action Android `ACTION_CALL` et ne passe pas par l’écran du composeur. La permission `CALL_PHONE` est donc nécessaire. Sans contact configuré ou sans cette permission, le widget ouvre l’application pour la configuration.

Le contact favori est stocké localement dans les préférences de l’application.

## Compilation

```bash
./gradlew :app:assembleDebug
```
