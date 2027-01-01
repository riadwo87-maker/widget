# Contact favori

Application Android pour appeler plusieurs contacts favoris, avec un widget par contact et une interface Android Auto.

## Utilisation

1. Ouvrir l’application et accepter les autorisations **Contacts** et **Téléphone**.
2. Appuyer sur **Ajouter un contact** et sélectionner le contact.
3. Si le contact possède plusieurs numéros, choisir dans la liste celui à appeler.
4. La photo du contact est utilisée automatiquement si elle est disponible. Tu peux aussi choisir une photo personnalisée avec **Photo**, puis zoomer et déplacer l’image pour choisir la partie centrale.
5. Ajouter un widget **Contact favori** depuis le launcher, puis choisir le contact dans la configuration.
6. Redimensionner le widget si nécessaire : il affiche une version compacte ou étendue avec le nom du contact.
7. Appuyer sur le widget ou sur le badge téléphone pour lancer l’appel.

Tu peux ajouter plusieurs contacts et créer un widget pour chacun. Le contact, son numéro et sa photo sont stockés localement dans l’application.

## Android Auto

L’application expose une interface **Android for Cars** pour Android Auto. Ouvre **Contact favori** sur Android Auto pour afficher la liste des contacts et lancer un appel. Cette interface doit être testée avec Android Auto ou un émulateur compatible.

L’appel utilise l’action Android `ACTION_CALL` et ne passe pas par l’écran du composeur. La permission `CALL_PHONE` est donc nécessaire.

## Compilation

```bash
./gradlew :app:assembleDebug
```
