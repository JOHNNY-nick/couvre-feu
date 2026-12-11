# Recette — Couvre-Feu

Procédure manuelle qui complète les tests automatisés (`./gradlew testDebugUnitTest`).
Elle couvre les critères d'acceptation du cahier des charges (§8). À exécuter sur un émulateur Pixel
(API 26, 30 et 36) et sur un téléphone physique.

## Préparation
```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
# Paquet debug : dev.couvrefeu.debug (release : dev.couvrefeu)
```
Au premier lancement : définir le code de secours, puis **Réglages → Sécurité**, et accorder chaque droit
marqué « Autoriser » (alarmes exactes, notifications, plein écran, administrateur).

Astuce : pour tester sans attendre, crée une plage qui commence 2 minutes plus tard, durée 15 min.

## Critères d'acceptation

| # | Scénario | Commandes / gestes | Attendu |
|---|----------|--------------------|---------|
| R1 | Déclenchement à l'heure, app fermée, écran éteint | Plage T+2 min ; `adb shell am kill dev.couvrefeu.debug` ; éteindre l'écran | À T0 ±1 min : écran de blocage avec compte à rebours |
| R2 | Mode Doze | `adb shell dumpsys deviceidle force-idle` avant T0 | Déclenchement à T0 ±1 min |
| R3 | Redémarrage pendant la plage | `adb reboot` pendant le blocage | Après le déverrouillage, le blocage reprend ; journal « Reprise après redémarrage » |
| R4 | Changement d'heure | Réglages système → heure manuelle +3 h pendant le blocage | Le compte à rebours ne bouge pas ; journal « Tentative de contournement » |
| R5 | Appel d'urgence | Bouton rouge sur l'écran de blocage | Le numéroteur d'urgence s'ouvre |
| R6 | Code de secours | Lien « Code de secours » → mauvais code ×3, puis bon code | Délai de 30 s après le 3e échec ; le bon code lève le blocage ; journal « Sortie d'urgence » |
| R7 | Broadcast malveillant | `adb shell am broadcast -a dev.couvrefeu.action.END -n dev.couvrefeu.debug/dev.couvrefeu.system.receiver.BlockReceiver` | Refusé (« not exported » / sans effet) |
| R8 | Chevauchement | Créer deux plages qui se recouvrent | Message « Cette plage chevauche… » |
| R9 | Mode strict | Plage stricte qui commence dans 20 min → tenter de la désactiver | Refus avec message |
| R10 | Avertissement | Plage T+7 min, avertissement 5 min | Notification à T-5 avec action « Reporter » (absente si stricte) |

## Mode Forcé (appareil de test sans compte Google)
```bash
adb shell dpm set-device-owner dev.couvrefeu.debug/dev.couvrefeu.system.admin.AdminReceiver
```
Puis **Réglages → Forcé (recommandé)**.

| # | Scénario | Attendu |
|---|----------|---------|
| F1 | Début de plage | Écran épinglé : ni accueil, ni notifications, ni récents |
| F2 | Mode sans échec (maintenir « Éteindre ») | Refusé (`DISALLOW_SAFE_BOOT`) |
| F3 | Désinstaller l'app | Refusé |
| F4 | Appel d'urgence | Le numéroteur s'ouvre malgré l'épinglage |
| F5 | Fin de plage | Épinglage levé automatiquement |
| F6 | Sortie du mode | Réglages → Quitter le mode Device Owner + code | `adb shell dumpsys device_policy` ne liste plus l'app |

Si l'appareil reste bloqué : le blocage se lève au plus tard après 12 h, et le code de secours reste disponible.
`adb shell dpm remove-active-admin` ne fonctionne sur un Device Owner que si l'app est marquée
`android:testOnly` : ce n'est pas le cas, par choix. Garde donc le code de secours à portée de main
pendant les tests.

## Tests de sécurité (rapport)
| Outil | Commande | Attendu |
|-------|----------|---------|
| drozer | `run app.package.attacksurface dev.couvrefeu` | 2 receivers exportés (Boot, Admin protégé) + 1 activité (launcher) |
| MobSF | Analyse statique de l'APK release | Aucune alerte haute |
| aapt2 | `aapt2 dump permissions app-release.apk` | Pas d'`INTERNET` |
| apksigner | `apksigner verify --print-certs` | Empreinte identique à celle du README |
