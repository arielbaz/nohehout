# Nohehout — Pointage (Collel Lev Mordehai)

Application Android de pointage des arrivées / départs pour les deux sedarim (**Seder א** le matin, **Seder ב** l'après-midi), avec total des minutes de retard par mois. Disponible en **français** et en **hébreu**.

## Télécharger l'APK

La dernière version est dans la section **[Releases](../../releases/latest)** : téléchargez `Nohehout-v1.1.apk`, ouvrez-le sur le téléphone et autorisez l'installation depuis cette source.
Ou via USB : `adb install -r Nohehout-v1.1.apk`.

## Version web (PWA) — https://nohehout.aribaz.com

La même application est aussi disponible en ligne sur **https://nohehout.aribaz.com** (hébergée sur Cloudflare Workers Static Assets, dossier `web/`). Elle fonctionne en français et en hébreu, s'installe sur l'écran d'accueil du téléphone et fonctionne hors ligne.
**Toutes les données restent uniquement dans le téléphone** : la version web enregistre ses pointages dans le stockage local du navigateur (`localStorage`), sans compte ni serveur ; aucune donnée n'est envoyée sur Internet (une politique CSP bloque même les scripts tiers). La version web et l'APK ont chacune leurs propres données (pas de synchronisation entre les deux). Le rappel du matin fonctionne sur le Web quand la page est ouverte ou en arrière-plan (notifications du navigateur).

Redéploiement : `cd web && npm install && npm run deploy` (authentification Cloudflare via `CLOUDFLARE_API_TOKEN` et `CLOUDFLARE_ACCOUNT_ID`).

## Fonctionnement

- **Jours comptés** : uniquement du **dimanche au jeudi** (les horaires ne s'appliquent pas le vendredi ni le samedi, ces jours sont affichés « Ne compte pas » et exclus des totaux).
- **Écran principal** :
  - carte du seder en cours (Seder א le matin, Seder ב l'après-midi) ; l'heure d'arrivée s'affiche ensuite en grand, sans mention « en retard » ;
  - bouton **vert « Arrivé au Collel »**, affiché uniquement pendant les horaires du seder (de 30 min avant le début jusqu'à la fin du seder) ;
  - bouton **rouge « Reparti du Collel »**, affiché uniquement pendant les horaires du seder après avoir pointé son arrivée ; sans action, la séance est clôturée automatiquement à l'heure de fin (13:00 / 19:00) ;
  - **« Corriger l'heure »** (puis « Modifier ») pour ajuster l'heure d'arrivée ;
  - les pastilles **SEDER א / SEDER ב** permettent de passer d'un seder à l'autre ;
  - une journée sans saisie est considérée **présente** (0 minute de retard) ; chaque minute de retard compte (5 min de retard = 5 min comptées), avec une tolérance réglable (0 par défaut).
- **Derniers jours** : chaque journée affiche deux bulles colorées — **א** (ambre) et **ב** (rose) — avec les minutes de retard de chaque seder (`-45`, `-15`, ou `✓`). Touchez une ligne pour ouvrir la journée et saisir ou corriger les heures.
- **Récapitulatif du mois** : total des minutes de retard (dimanche → jeudi uniquement), détail par seder, nombre de jours en retard, navigation mois précédent / suivant, liste du 1er au 30/31. Touchez un jour (ou « Saisir / modifier une journée » pour choisir n'importe quelle date, mois précédents compris) pour saisir une arrivée, un départ, ou tout effacer : le total est recalculé immédiatement.
- **Réglages** : horaires des deux sedarim, heure et activation du rappel du matin, tolérance, synchronisation calendrier, **langue (Français / עברית)**.

## Notification

Chaque matin à l'heure réglée (09:15 par défaut, jours comptés uniquement), une notification **« Nohehout · Seder א »** propose le bouton **« J'arrive »** qui pointe l'arrivée directement depuis la notification. Si l'arrivée est déjà pointée, la notification n'est pas affichée. Le rappel est reprogrammé après redémarrage du téléphone.

## Synchronisation calendrier / Google Agenda

Dans Réglages → Calendrier, activez « Synchroniser avec le calendrier », autorisez l'accès au calendrier puis choisissez un calendrier.
Chaque pointage crée ou met à jour un événement **« Nohehout · Seder א » ou « Seder ב »** (heure d'arrivée → heure de départ ou fin normale, retard dans la description).

- Si vous choisissez le calendrier de votre **compte Google** sur le téléphone, les événements sont synchronisés automatiquement avec **Google Agenda**.
- Sans compte Google, la synchronisation se fait avec le calendrier local du téléphone.
- L'application n'utilise pas d'API Google Cloud : tout passe par le calendrier du téléphone (aucune connexion externe, données stockées en local).

## Technique

- Kotlin, vues XML, Material 3. minSdk 26 (Android 8.0), targetSdk 35.
- Données : SharedPreferences (`pointage_prefs`), aucun serveur.
- Localisation : `res/values/strings.xml` (français) et `res/values-he/strings.xml` + `res/values-iw/strings.xml` (hébreu — `iw` est le code historique qu'Android utilise pour résoudre les ressources ; garder les deux fichiers identiques).
- Compilation : `./gradlew assembleRelease` (Gradle 8.14.3, AGP 8.11.1, JDK 17). Le SDK Android doit être indiqué dans `local.properties` (`sdk.dir=...`).
- Signature : la clé n'est jamais dans Git. Copier `keystore.properties.example` en `keystore.properties` (ignoré par Git) et le remplir, ou passer `NOHEHOUT_KEYSTORE`, `NOHEHOUT_STORE_PASSWORD`, `NOHEHOUT_KEY_ALIAS`, `NOHEHOUT_KEY_PASSWORD`. Sans clé, `assembleRelease` produit un APK non signé.

## Historique

- **v1.1** : édition des jours passés (y compris mois précédents), boutons vert « Arrivé au Collel » / rouge « Reparti du Collel » selon les horaires, jours dimanche → jeudi uniquement, bulles א / ב dans « Derniers jours », plus de statut « En retard », application en hébreu (RTL).
- **v1.0** : version initiale.
