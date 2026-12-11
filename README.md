# 🌙 Couvre-Feu

> Moins d'écrans, plus de toi.

Application Android qui verrouille ton téléphone sur une plage horaire choisie, **sans root**, construite avec une chaîne **DevSecOps** complète.

![CI](https://github.com/JOHNNY-nick/couvre-feu/actions/workflows/ci.yml/badge.svg)
![CodeQL](https://github.com/JOHNNY-nick/couvre-feu/actions/workflows/codeql.yml/badge.svg)
[![OpenSSF Scorecard](https://api.securityscorecards.dev/projects/github.com/JOHNNY-nick/couvre-feu/badge)](https://securityscorecards.dev/viewer/?uri=github.com/JOHNNY-nick/couvre-feu)

## Fonctionnalités
- Plages de blocage récurrentes (heure + durée jusqu'à 12 h, jours de la semaine) ou uniques
- Refus des chevauchements, avertissement avant le début avec « Reporter », **mode strict**
- 3 modes : **Standard** (Device Admin), **Forcé** (Device Owner + Lock Task), **Extinction** (root, expérimental)
- Résiste au redémarrage (y compris avant le premier déverrouillage), au changement d'heure, au mode sans échec (mode Forcé)
- Appel d'urgence toujours disponible ; code de secours haché (PBKDF2), anti-force brute, chaque usage journalisé
- Journal local et statistiques sur 7 jours
- **Aucune permission Internet** : aucune donnée ne quitte le téléphone ([politique de confidentialité](docs/05-politique-de-confidentialite.md))

## Sécurité et chaîne DevSecOps
pre-commit (gitleaks, ktlint, detekt) → CI (ktlint, Lint, detekt, tests, couverture Kover ≥ 70 %) → SAST (CodeQL, mobsfscan) → SCA (OSV-Scanner sur lockfile, Dependabot) → release signée + SBOM CycloneDX + provenance SLSA.

Vérifier un APK : voir [SECURITY.md](SECURITY.md).

## Démarrage rapide
Prérequis : JDK 21, Android SDK 36 (`ANDROID_HOME`).

```bash
pipx install pre-commit && pre-commit install
./gradlew ktlintCheck lint detekt testDebugUnitTest koverVerify assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Mode Forcé (appareil de test **sans compte Google**) :
```bash
adb shell dpm set-device-owner dev.couvrefeu/.system.admin.AdminReceiver
# build debug : dev.couvrefeu.debug/dev.couvrefeu.system.admin.AdminReceiver
```

| Commande | Rôle |
|----------|------|
| `./gradlew testDebugUnitTest` | 83 tests (JVM + Robolectric) |
| `./gradlew koverHtmlReport` | Couverture → `app/build/reports/kover/html/` |
| `./gradlew assembleRelease cyclonedxBom` | APK R8 + SBOM (`app/build/reports/bom.json`) |
| `./gradlew :app:dependencies --write-locks` | Met à jour `app/gradle.lockfile` après un changement de dépendance |
| `./gradlew ktlintFormat` | Corrige le style |

## Structure
```
app/src/main/java/dev/couvrefeu/
  domain/   logique pure : calendrier, double horloge, machine à états, code de secours
  data/     Room (plages, journal) + DataStore device-protected (réglages, blocage en cours)
  system/   AlarmManager, receivers, Device Admin/Owner, enforcers, service de blocage
  ui/       Jetpack Compose : accueil, édition, blocage, réglages, journal
docs/       cahier des charges, cahier technique, modèle de menaces, design, recette, ADR
```

## Documentation
Voir [`docs/00-LISEZ-MOI.md`](docs/00-LISEZ-MOI.md) (avec l'état de réalisation exigence par exigence).

## Mise en place GitHub (une fois)
1. `git init` puis, depuis Windows : `git update-index --chmod=+x gradlew` (sinon la CI ne peut pas l'exécuter).
2. Settings → Rules → Ruleset sur `main` : PR obligatoire, checks `ci` + `codeql` requis, commits signés.
3. Settings → Code security : Dependabot alerts, secret scanning, push protection, private vulnerability reporting.
4. Settings → Environments → `release` : approbation requise ; secrets `KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.
5. Publie ici l'empreinte SHA-256 du certificat de signature (`apksigner verify --print-certs`).

## Licences tierces
Police Space Grotesk : SIL Open Font License 1.1 ([`third_party/fonts`](third_party/fonts/OFL-SpaceGrotesk.txt)).
