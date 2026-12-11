# Modèle de menaces — Couvre-Feu

> Méthode : STRIDE appliqué aux flux de données, puis évaluation du risque (Probabilité × Impact, échelle 1–3).
> À relire à chaque nouvelle fonctionnalité (« threat modeling as code » : ce fichier vit dans le dépôt).

## 1. Périmètre et actifs

| Actif | Pourquoi il compte |
|-------|--------------------|
| A1 — Intégrité du blocage | C'est la promesse de l'app : il ne doit pas être contournable facilement |
| A2 — Code de secours | Permet de lever le blocage |
| A3 — Disponibilité du téléphone hors plage et pour les urgences | Un bug ne doit jamais rendre le téléphone inutilisable |
| A4 — Journal d'activité | Données comportementales (vie privée) |
| A5 — Clé de signature de l'APK | Si elle fuit, n'importe qui peut publier une fausse mise à jour |
| A6 — Pipeline CI/CD et dépendances | Chaîne d'approvisionnement logicielle |

## 2. Acteurs de menace

| Acteur | Motivation | Capacité |
|--------|-----------|----------|
| **T1 — L'utilisateur lui-même** (principal !) | Contourner son propre blocage à 1 h du matin | Accès physique, réglages, adb s'il est développeur |
| T2 — App malveillante installée | Abuser des droits Device Admin/Owner de Couvre-Feu, ou bloquer le téléphone | Envoi d'intents, lecture de fichiers partagés |
| T3 — Attaquant supply chain | Injecter du code via une dépendance ou une action GitHub compromise | Accès au registre ou au dépôt amont |
| T4 — Voleur du téléphone | Lire le journal | Accès physique, appareil verrouillé |

## 3. Diagramme de flux (frontières de confiance)

```mermaid
flowchart LR
  U((Utilisateur)) -->|UI| App[App Couvre-Feu]
  OS[[Android OS\nAlarmManager, Boot, DPM]] -->|broadcasts| App
  Other[Autres apps] -.->|intents\nfrontière de confiance| App
  App -->|lockNow, LockTask| OS
  App --> DB[(Stockage privé\nRoom + DataStore)]
  Dev((Développeur)) --> GH[GitHub + Actions]
  Deps[(Maven Central,\nGoogle Maven)] -.->|frontière| GH
  GH -->|APK signé + provenance| U
```

## 4. Analyse STRIDE

| ID | STRIDE | Menace | Acteur | P | I | Risque | Contre-mesure | Statut |
|----|--------|--------|--------|---|---|--------|---------------|--------|
| M01 | Tampering | Changer l'heure système pour terminer le blocage plus tôt | T1 | 3 | 2 | **6** | Fin calculée avec `elapsedRealtime` ; heure auto imposée en mode Forcé ; journal `BYPASS_ATTEMPT` | ✅ `Deadline`, `TimeChangeReceiver` — `DeadlineTest`, `BlockCoordinatorTest` |
| M02 | Tampering | Redémarrer le téléphone pour sortir du blocage | T1 | 3 | 3 | **9** | `BootReceiver` + `directBootAware` → reprise immédiate ; en mode Forcé, app définie comme écran d'accueil persistant | ✅ `BootReceiver` (+ LOCKED_BOOT, stockage device-protected) — `BlockCoordinatorTest`. Écran d'accueil persistant non fait (voir cahier technique §11) |
| M18 | Tampering | Quitter l'écran de blocage (Accueil, Récents, notification) en mode Standard | T1 | 3 | 3 | **9** | Fenêtre superposée (`SYSTEM_ALERT_WINDOW`) + surveillance qui ramène l'écran de blocage devant Réglages | ✅ `BlockOverlay`, vérifié sur émulateur (recette R11). Sans le droit de superposition, l'écran reste quittable : bannière d'avertissement |
| M03 | Tampering | Démarrer en mode sans échec (apps tierces désactivées) | T1 | 2 | 3 | **6** | `DISALLOW_SAFE_BOOT` (Device Owner). Risque accepté en mode Standard | ✅ mode Forcé (`DevicePolicies`) ; accepté en Standard |
| M04 | Tampering | Désactiver l'administrateur ou désinstaller l'app | T1 | 3 | 3 | **9** | Mode Forcé : `setUninstallBlocked` ; mode Standard : détection + journal + avertissement | ✅ Forcé : `setUninstallBlocked` ; Standard : `AdminReceiver.onDisabled` → journal |
| M05 | Spoofing | Une app tierce envoie un faux broadcast « STOP » | T2 | 2 | 3 | **6** | Receivers `exported=false`, intents explicites, vérification d'action | ✅ `ManifestSecurityTest`, `AlarmSchedulerTest` |
| M06 | Elevation | Une app tierce détourne un `PendingIntent` mutable | T2 | 1 | 3 | 3 | `FLAG_IMMUTABLE` partout ; règle Lint en erreur | ✅ Lint `UnspecifiedImmutableFlag` en erreur ; `AlarmSchedulerTest` vérifie l'immuabilité |
| M07 | Elevation | Abus des droits Device Owner (activité exportée qui agit sur le DPM) | T2 | 1 | 3 | 3 | Aucune activité exportée hormis le launcher ; politiques DPM appelées uniquement depuis le code interne ; revue CODEOWNERS | ✅ `ManifestSecurityTest` (3 composants exportés) |
| M08 | Spoofing | Force brute sur le code de secours | T1 | 2 | 2 | 4 | 6 chiffres min, délai exponentiel persistant, PBKDF2 | ✅ `LockoutPolicy` — `BlockCoordinatorTest` |
| M09 | Info. disclosure | Extraction du journal via `adb backup` ou transfert d'appareil | T4 | 2 | 1 | 2 | `allowBackup=false`, `dataExtractionRules` | ✅ `ManifestSecurityTest` |
| M10 | Info. disclosure | Fuite de données par le réseau | T2/T3 | 1 | 2 | 2 | Pas de permission `INTERNET` (vérifié en CI) | ✅ CI (manifest fusionné) + `ManifestSecurityTest` |
| M11 | Denial of service | Bug → téléphone bloqué indéfiniment, urgence impossible | — | 2 | 3 | **6** | Plafond 12 h, sortie d'urgence, numéroteur autorisé en Lock Task, tests des cas limites, désactivation Device Owner possible par adb | ✅ plafond 12 h appliqué aussi au temps restant, urgence en Lock Task, Extinction → Standard après rallumage |
| M12 | Repudiation | « Ce n'est pas moi qui ai levé le blocage » | T1 | 1 | 1 | 1 | Journal horodaté des sorties d'urgence | ✅ journal `EMERGENCY_EXIT` |
| M13 | Tampering | Dépendance Maven compromise | T3 | 1 | 3 | 3 | Dependabot, OSV-Scanner, vérification des checksums Gradle (`verification-metadata.xml`), SBOM | 🟡 Dependabot, OSV-Scanner (bloquant sur l'APK, informatif sur l'outillage), SBOM ; `verification-metadata.xml` non fait. Au 2026-12-11 : 0 vulnérabilité dans l'APK, des CVE connues dans l'outillage de build (netty, bouncycastle via Lint/UTP) |
| M14 | Tampering | Action GitHub compromise (cf. incident tj-actions/changed-files, 2025) | T3 | 1 | 3 | 3 | Épinglage par SHA, `permissions` minimales, Scorecard | ✅ actions épinglées par SHA, `permissions` minimales, Scorecard |
| M15 | Info. disclosure | Fuite du keystore de signature | T3 | 1 | 3 | 3 | Secret GitHub dans un environment protégé, gitleaks, keystore hors dépôt, sauvegarde chiffrée hors ligne | ✅ environment `release`, gitleaks, `.gitignore` |
| M16 | Tampering | `gradle-wrapper.jar` remplacé par une PR malveillante | T3 | 1 | 3 | 3 | `gradle/actions/wrapper-validation` | ✅ `wrapper-validation` + `distributionSha256Sum` |
| M17 | Elevation | Mode root : une autre app abuse de `su` | T2 | 2 | 3 | **6** | Mode expérimental, isolé dans une branche ; Magisk demande une autorisation par app ; documenté comme risque | Accepté (expérimental) |

**Risque ≥ 6 = traité en priorité.** Statut mis à jour après la réalisation de la v0.1 (✅ implémenté et testé, 🟡 partiel).

## 5. Risques résiduels acceptés

- **Mode Standard** : un utilisateur déterminé peut désactiver l'administrateur via les réglages ou démarrer en mode sans échec. C'est un choix conscient : le mode Standard n'exige aucune manipulation adb. Le mode Forcé ferme ces portes.
- **Accès adb** : en mode Forcé, un développeur peut toujours retirer le Device Owner par adb si le débogage USB est actif. Contre-mesure possible : `DISALLOW_DEBUGGING_FEATURES` pendant le blocage. Attention au risque de se priver de son propre outil de dépannage (voir M11).
- **Contrôles côté client** : avec un appareil rooté et Frida, tout contrôle local est contournable. Ce n'est pas un objectif de défendre ce cas.

## 6. Suivi
- Chaque PR qui touche `system/`, le manifest ou `.github/` doit cocher « modèle de menaces relu » dans le template.
- Les menaces non traitées deviennent des issues GitHub étiquetées `security`.
