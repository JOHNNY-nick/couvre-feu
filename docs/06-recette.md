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
| R11 | Quitter l'écran de blocage | Pendant le blocage : Accueil, Récents, ouvrir Réglages → infos de l'app | L'écran de blocage reste devant (Réglages : revient en moins d'une seconde) |
| R10 | Avertissement | Plage T+7 min, avertissement 5 min | Notification à T-5 avec action « Reporter » (absente si stricte) |

### Résultats — émulateur Pixel 6, API 35 (google_apis x86_64), 11/12/2026

| # | Résultat | Observations |
|---|----------|--------------|
| R1 | ✅ | Écran de blocage à 23:30 pile, app tuée et écran éteint ; service au premier plan actif |
| R2 | ⏳ | Non exécuté |
| R3 | ✅ (après correctif) | 1er essai en échec : Android 14+ bloquait le lancement d'activité depuis `BOOT_COMPLETED` (BAL). Correctif : la notification plein écran est republiée 1,2 s après `lockNow`. Ensuite l'écran de blocage est au premier plan après le démarrage et après le déverrouillage ; journal « Reprise après redémarrage » |
| R4 | ✅ | Heure +3 h 10 : le compte à rebours continue normalement ; journal « Tentative de contournement · Heure système modifiée » |
| R5 | ✅ | `EmergencyDialer` s'ouvre ; « Retour » ramène à l'écran de blocage |
| R6 | ✅ | « Nouvel essai dans 30 s » au 3e échec ; le bon code après le délai lève le blocage (service arrêté) ; journal « Sortie d'urgence » |
| R7 | ✅ | En uid shell : activité refusée (« not exported »), broadcast ignoré. En root, le broadcast arrive mais `END` ne peut pas raccourcir une plage en cours |
| R11 | ✅ (après correctif) | Signalé sur BlueStacks : l'écran de blocage se quittait avec Accueil. Correctif : fenêtre superposée + surveillance. Accueil, Récents et Réglages ne permettent plus de sortir ; appel d'urgence et code de secours (touche ✓ du clavier) vérifiés |
| R8–R10 | ⏳ | Couverts par les tests unitaires, pas encore vérifiés sur appareil |
| F1–F6 | ⏳ | À faire sur un appareil de test dédié |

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
