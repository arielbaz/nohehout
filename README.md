# Nohehout — Pointage (Collel Lev Mordehai)

Application Android de pointage des arrivées / départs pour les deux sedarim (**Seder א** le matin, **Seder ב** l'après-midi), avec total des minutes de retard par mois. Disponible en **français** et en **hébreu**.

## Télécharger l'APK

La dernière version est dans la section **[Releases](../../releases/latest)** : téléchargez `Nohehout-v1.7.apk`, ouvrez-le sur le téléphone et autorisez l'installation depuis cette source.
Téléchargement direct : **https://nohehout.aribaz.com/Nohehout-v1.7.apk**.
Ou via USB : `adb install -r Nohehout-v1.7.apk`.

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
  - une journée sans saisie est considérée **présente** (0 minute de retard) ; chaque minute de retard compte : **retard à l'arrivée + minutes manquantes en cas de départ avant la fin normale** (ex. arrivée à 09:30 pour 09:15 et départ à 12:00 pour 13:00 = 15 + 60 = 75 min comptées), avec une tolérance réglable (0 par défaut).
- **Derniers jours** : chaque journée affiche deux bulles colorées — **א** (ambre) et **ב** (rose) — avec les minutes de retard de chaque seder (`-45`, `-15`, ou `✓`). Touchez une ligne pour ouvrir la journée et saisir ou corriger les heures.
- **Récapitulatif du mois hébraïque** : le mois suit le calendrier hébraïque (du 1er au 29/30, ex. Tichri, Hèchvan, Kislev… Adar I / Adar II les années embolismiques) avec les bornes grégoriennes, le total des minutes de retard (dimanche → jeudi uniquement), le détail par seder et le nombre de jours en retard. Tout le mois est affiché d'un coup dans une grille compacte (une case par jour, couleur selon le statut, point orange si le jour a une note) ; touchez un jour (ou « Saisir / modifier une journée » pour choisir n'importe quelle date) pour saisir une arrivée, un départ, une **note libre**, ou tout effacer : le total est recalculé immédiatement.
- **Date hébraïque partout** : l'écran principal affiche la date hébraïque du jour (`13 Tévèt 5787` / `י״ג טבת תשפ״ז`) sous la date grégorienne ; la fiche d'édition, le récapitulatif et la version web (navigation de mois hébraïque en mois hébraïque, jours 1 → 29/30, guématria en hébreu) suivent aussi le calendrier hébraïque.
- **Notes** : chaque journée peut recevoir une note libre, enregistrée localement et incluse dans l'export/import CSV.
- **Pointage automatique** (Réglages → Pointage automatique) : arrivée et départ déclenchés exactement comme les boutons par **Wi‑Fi**, **boîtier Bluetooth**, **puce NFC**, **QR code** (bouton QR sur l'écran principal ou scan dans les réglages) ou **position précise** (rayon réglable, 10 m possible mais peu fiable en intérieur). La surveillance ne tourne que pendant les plages des sedarim.
- **Réglages** : horaires des deux sedarim, heure et activation du rappel du matin, tolérance, synchronisation calendrier, **langue (Français / עברית)**.

## Notification

Chaque matin à l'heure réglée (09:15 par défaut, jours comptés uniquement), une notification **« Nohehout · Seder א »** propose le bouton **« J'arrive »** qui pointe l'arrivée directement depuis la notification. Si l'arrivée est déjà pointée, la notification n'est pas affichée. Le rappel est reprogrammé après redémarrage du téléphone.

## Synchronisation calendrier / Google Agenda

Dans Réglages → Calendrier, activez « Synchroniser avec le calendrier », autorisez l'accès au calendrier puis choisissez un calendrier.
Chaque pointage crée ou met à jour un événement **« Nohehout · Seder א · 13 Tévèt 5787 »** (en hébreu : `י״ג טבת תשפ״ז`) : la date hébraïque figure dans le titre et la description, avec l'heure d'arrivée → heure de départ ou fin normale et le retard éventuel.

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

- **v1.7** : comptabilité mensuelle explicitement par mois hébraïque, du 1er au 1er du mois suivant (ex. du 1 Tichri au 1 Hèchvan). La période comptable est affichée sur la carte du mois (accueil) et dans le récapitulatif (Android et web), avec les bornes grégoriennes en second. Le réglage « Calendrier hébraïque » reste activé par défaut.
- **v1.6** : réglage « Calendrier hébraïque » dans les paramètres (Android et web), activé par défaut. Désactivé, l'application revient au calendrier grégorien : date grégorienne seule sur l'accueil et dans la fiche d'édition, événements du téléphone sans date hébraïque, récapitulatif mensuel grégorien (Android et web).
- **v1.5** : date hébraïque dans les événements du calendrier synchronisé (titre + description, FR/HE), date hébraïque sur l'écran principal et dans la fiche d'édition ; la version web (PWA) passe tout le récapitulatif mensuel au calendrier hébraïque (navigation, jours 1 → 29/30, guématria en hébreu, bornes grégoriennes).
- **v1.4.1** : les départs anticipés comptent aussi comme retard (minutes manquantes avant la fin normale du seder), en plus du retard à l'arrivée ; la tolérance s'applique au total de la séance.
- **v1.4** : notes par journée, mois hébraïque complet en grille, pointage automatique (Wi‑Fi, Bluetooth, NFC, QR, position).
- **v1.3 / v1.3.1** : export/import CSV, nouveau logo.
- **v1.2** : automatisation (Wi‑Fi, Bluetooth, NFC, QR, position).
- **v1.1** : édition des jours passés (y compris mois précédents), boutons vert « Arrivé au Collel » / rouge « Reparti du Collel » selon les horaires, jours dimanche → jeudi uniquement, bulles א / ב dans « Derniers jours », plus de statut « En retard », application en hébreu (RTL).
- **v1.0** : version initiale.
