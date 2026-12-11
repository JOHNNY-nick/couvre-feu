# Couvre-Feu — dossier de projet

| Fichier | Contenu |
|---------|---------|
| `01-cahier-des-charges.md` | Objectifs, exigences fonctionnelles et non fonctionnelles, recette, planning |
| `02-cahier-technique.md` | Architecture, code clé, sécurité applicative, chaîne DevSecOps, tests |
| `03-modele-de-menaces.md` | STRIDE, évaluation des risques, risques acceptés |
| `04-design.md` | Maquette de référence Canva IA (4 écrans), corrections à faire, design system |
| `05-politique-de-confidentialite.md` | Politique de confidentialité (exigence §4.5) |
| `06-recette.md` | Procédure de recette manuelle, mode Forcé, tests de sécurité |
| `adr/` | Décisions d'architecture (Architecture Decision Records), dont 0004 : stockage device-protected |

## État de réalisation (v0.1.0)

| Exigence | Statut | Où |
|----------|--------|----|
| F-01 à F-05 Programmation (durée, jours, plusieurs plages, chevauchements, prochain blocage) | ✅ | `ScheduleCalculator`, `ui/home`, `ui/edit` |
| F-10, F-11 Écran de blocage, mode Standard | ✅ | `BlockActivity`, `StandardEnforcer`, `BlockService` |
| F-12 Mode Forcé (Device Owner + Lock Task) | ✅ | `LockTaskEnforcer`, `DevicePolicies` |
| F-13 Mode Extinction (root) | ✅ expérimental | `RootEnforcer` |
| F-14, F-15 Fin automatique, reprise après redémarrage | ✅ | `BlockCoordinator`, `BootReceiver` |
| F-20 à F-23 Urgence, code de secours journalisé, plafond 12 h, réveil | ✅ | `BlockScreen`, `EmergencyPinVerifier`, `DeviceState.lockTaskAllowedPackages` |
| F-24 Liste d'apps autorisées configurable (Could) | ⏳ v0.2 (liste fixe : numéroteur, urgences, réveil) | |
| F-30 à F-32 Avertissement, report, mode strict | ✅ | `Notifier`, `ScheduleRepository.skipNext` |
| F-40, F-41 Journal, statistiques 7 jours | ✅ | `ui/journal`, `JournalStats` |
| NF-S01 à NF-S07 Sécurité | ✅ | manifest, CI, `ManifestSecurityTest` |
| NF-Q02 Couverture ≥ 70 % du domaine | ✅ 99 % | Kover (`koverVerify` en CI) |
| NF-Q03 0 alerte Lint / detekt | ✅ | |

Les écarts par rapport au cahier technique sont listés dans `02-cahier-technique.md` §11.

## Corrections apportées à la roadmap d'origine

| Étape | Dans la roadmap | En réalité | Ce qu'on fait |
|-------|-----------------|------------|---------------|
| 1 | « Empty Activity » | Ce modèle génère du Jetpack Compose, pas du XML | Compose recommandé ; « Empty Views Activity » si tu veux suivre l'étape 3 en XML |
| 4 | `setExactAndAllowWhileIdle` sans contrôle | Depuis Android 14, `SCHEDULE_EXACT_ALARM` est refusée par défaut aux nouvelles installations | `setAlarmClock()` + vérification `canScheduleExactAlarms()` + écran pour l'autoriser |
| 5 | « Le déverrouille automatiquement » | Une app ne peut pas déverrouiller un téléphone protégé par code | Fin du blocage = l'app arrête de bloquer ; l'utilisateur saisit son code |
| 5 | `lockNow()` = « contrôle forcé » | On peut déverrouiller juste après | Mode Standard (reverrouillage) + mode Forcé (Device Owner + Lock Task) |
| 6 | SharedPreferences | Remplacé par DataStore ; EncryptedSharedPreferences est dépréciée | Room + DataStore (ADR 0003) |
| 6 | BOOT_COMPLETED reprogramme | Il faut aussi reprendre un blocage **en cours** et gérer les changements d'heure | `BootReceiver` + `TimeChangeReceiver` + `elapsedRealtime` |
| 7 | Root nécessaire pour un contrôle fort | Device Owner suffit, sans root | Root relégué en mode expérimental (ADR 0001) |
| 7 | Magisk « patche le bootloader » | Magisk patche l'image de **boot** ; le bootloader doit être déverrouillé avant | Corrigé dans le cahier technique |
| 7 | `libsuperuser` | Bibliothèque abandonnée | `libsu` (même auteur que Magisk) |
| 7 | Rallumage automatique après la durée | Impossible : un téléphone éteint n'exécute aucune app | Retiré du périmètre |
| 8 | « APK installable sur n'importe quel téléphone rooté » | Le mode Standard/Forcé ne demande pas de root | APK pour tout Android 8+ |
| — | Liens vidéo YouTube | Je n'ai pas pu vérifier qu'ils pointent vers les bonnes vidéos | Vérifie-les avant de t'y fier ; la doc officielle developer.android.com reste la référence |
