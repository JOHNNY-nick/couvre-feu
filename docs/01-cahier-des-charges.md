# Cahier des charges — Couvre-Feu

> Application Android de verrouillage programmé du téléphone
> Version 1.0 — décembre 2026 — Statut : à valider

---

## 1. Contexte et objectifs

### 1.1 Contexte
Le projet part d'une roadmap d'apprentissage (Kotlin / Android Studio, 8 étapes, ~12 h). Il est aussi un **projet vitrine DevSecOps** : chaque fonctionnalité est livrée par une chaîne d'intégration et de livraison sécurisée, avec les mécanismes qu'on retrouve en entreprise.

### 1.2 Objectifs
| # | Objectif | Indicateur de réussite |
|---|----------|------------------------|
| O1 | Empêcher l'usage du téléphone sur une plage horaire choisie | Le blocage tient pendant toute la plage, y compris après redémarrage |
| O2 | Apprendre Kotlin et l'écosystème Android | App fonctionnelle publiée sur GitHub |
| O3 | Démontrer une démarche DevSecOps complète | Pipeline CI/CD vert, 0 vulnérabilité haute/critique, SBOM et provenance publiées à chaque release |
| O4 | Constituer une pièce de portfolio | README, documentation, rapport de sécurité, démo vidéo |

### 1.3 Hors périmètre (v1)
- Publication sur le Google Play Store (distribution par APK signé via GitHub Releases).
- Contrôle parental à distance, synchronisation cloud, compte utilisateur.
- Support iOS.
- Rallumage automatique d'un téléphone éteint (impossible par logiciel sur la plupart des appareils, voir §5).

---

## 2. Parties prenantes et utilisateurs

| Rôle | Description |
|------|-------------|
| **Utilisateur principal** | Personne qui veut s'imposer une coupure numérique (sommeil, révisions, travail profond). Il configure lui-même son blocage. |
| **Développeur / Ops / Sec** | Toi : tu cumules les trois rôles. Les revues de code se font via une checklist de PR (voir cahier technique). |
| **Testeur** | Émulateur + un téléphone de test dédié (recommandé pour le mode Device Owner). |

### Persona
**Yanis, 22 ans, étudiant.** Il se couche tard parce qu'il scrolle. Il veut que son téléphone devienne inutilisable de 23 h 30 à 7 h, sauf pour les appels d'urgence et le réveil. Il sait qu'il essaiera de contourner le blocage : le système doit tenir.

---

## 3. Exigences fonctionnelles

Priorités MoSCoW : **M** = Must, **S** = Should, **C** = Could, **W** = Won't (v1).

### 3.1 Programmation
| ID | Exigence | Priorité |
|----|----------|----------|
| F-01 | Créer une plage de blocage : heure de début + durée (15 min à 12 h) | M |
| F-02 | Choisir les jours de répétition (lun–dim, ou une seule fois) | S |
| F-03 | Gérer plusieurs plages (liste, activation/désactivation par interrupteur) | S |
| F-04 | Refuser les plages qui se chevauchent, avec un message clair | M |
| F-05 | Afficher le prochain blocage prévu sur l'écran d'accueil | M |

### 3.2 Blocage
| ID | Exigence | Priorité |
|----|----------|----------|
| F-10 | À l'heure de début, l'écran se verrouille et un **écran de blocage** plein écran s'affiche avec un compte à rebours | M |
| F-11 | **Mode Standard** (sans configuration avancée) : verrouillage via Device Admin, puis reverrouillage automatique à chaque réveil de l'écran pendant la plage | M |
| F-12 | **Mode Forcé** (Device Owner, sans root) : épinglage en Lock Task Mode — pas d'accès à l'accueil, aux notifications ni aux autres apps | S |
| F-13 | **Mode Extinction** (root, expérimental) : extinction complète du téléphone à l'heure de début | C |
| F-14 | À la fin de la durée, le blocage se lève automatiquement : l'utilisateur déverrouille ensuite normalement avec son code | M |
| F-15 | Le blocage reprend s'il est en cours au moment d'un redémarrage | M |

### 3.3 Sécurité de l'utilisateur (exigences non négociables)
| ID | Exigence | Priorité |
|----|----------|----------|
| F-20 | Les **appels d'urgence** restent toujours accessibles depuis l'écran de blocage | M |
| F-21 | **Sortie d'urgence** : un code de secours (défini à l'installation, stocké haché) lève le blocage. Chaque usage est journalisé. | M |
| F-22 | Durée maximale d'un blocage plafonnée à 12 h | M |
| F-23 | L'alarme/réveil système reste fonctionnelle pendant le blocage | S |
| F-24 | Une liste d'apps autorisées est configurable (ex. téléphone, SMS) | C |

### 3.4 Notifications et annulation
| ID | Exigence | Priorité |
|----|----------|----------|
| F-30 | Notification 5 minutes avant le début (délai configurable) | S |
| F-31 | Annuler ou reporter une plage **avant** son début uniquement | M |
| F-32 | Option « mode strict » : aucune annulation possible dans les 30 dernières minutes | C |

### 3.5 Journal
| ID | Exigence | Priorité |
|----|----------|----------|
| F-40 | Historique local : blocages effectués, durées, sorties d'urgence, tentatives de contournement détectées | S |
| F-41 | Statistiques simples (heures bloquées / semaine) | C |

---

## 4. Exigences non fonctionnelles

### 4.1 Sécurité (référentiel OWASP MASVS v2)
| ID | Exigence |
|----|----------|
| NF-S01 | **Aucune permission réseau** (`INTERNET` absente du manifest) : aucune donnée ne sort du téléphone |
| NF-S02 | Aucun composant exporté sans nécessité ; ceux qui le sont sont protégés par une permission système |
| NF-S03 | Sauvegarde Android désactivée (`allowBackup=false`, règles d'extraction des données) |
| NF-S04 | Le code de secours est stocké sous forme de hachage salé (PBKDF2), jamais en clair |
| NF-S05 | Résistance aux contournements connus : changement d'heure système, redémarrage, mode sans échec, désinstallation (voir modèle de menaces) |
| NF-S06 | Build release minifié (R8), logs de debug supprimés |
| NF-S07 | APK signé, empreinte SHA-256 publiée, provenance de build attestée |

### 4.2 Qualité et fiabilité
| ID | Exigence |
|----|----------|
| NF-Q01 | Précision de déclenchement : ±1 minute en mode Doze |
| NF-Q02 | Couverture de tests unitaires ≥ 70 % sur la logique métier (calcul des plages, chevauchements, états) |
| NF-Q03 | 0 alerte bloquante Android Lint / detekt sur la branche principale |
| NF-Q04 | Aucun crash sur Android 8.0 (API 26) à la dernière version stable |

### 4.3 Compatibilité
- `minSdk` 26 (Android 8.0), `targetSdk` = dernier niveau d'API stable.
- Testé sur : émulateur Pixel (API 26, 30, dernière), un téléphone physique.

### 4.4 Ergonomie et accessibilité
- Interface en français, textes externalisés (prêt pour l'anglais).
- Thème clair/sombre, contraste WCAG AA, cibles tactiles ≥ 48 dp, compatible TalkBack.

### 4.5 Vie privée
- Données strictement locales, aucune télémétrie, aucun SDK tiers de suivi.
- Politique de confidentialité d'une page dans le dépôt.

---

## 5. Contraintes et points d'attention techniques

Ces points corrigent ou précisent la roadmap initiale.

1. **On ne peut pas « déverrouiller » un téléphone par programme.** `lockNow()` verrouille. À la fin du blocage, l'app arrête simplement de bloquer et l'utilisateur saisit son code comme d'habitude.
2. **`lockNow()` seul n'est pas un contrôle forcé** : l'utilisateur peut déverrouiller juste après. D'où le mode Standard (reverrouillage à chaque allumage d'écran) et le mode Forcé (Lock Task Mode via Device Owner, **sans root**).
3. **Alarmes exactes** : depuis Android 14, la permission `SCHEDULE_EXACT_ALARM` est refusée par défaut pour les apps nouvellement installées qui ciblent Android 13+. L'app doit vérifier `canScheduleExactAlarms()` et guider l'utilisateur vers le réglage.
4. **Root / extinction** : une fois le téléphone éteint par `reboot -p`, aucune app ne peut le rallumer. Le « rallumage après la durée » de la roadmap n'est pas réalisable de façon générale. Certains constructeurs proposent un allumage/extinction programmés dans les réglages système : c'est indépendant de l'app.
5. **Device Owner** : s'active avec `adb shell dpm set-device-owner` sur un appareil **sans compte configuré** (en pratique : un appareil réinitialisé ou un émulateur). C'est réversible depuis l'app.

---

## 6. Livrables

| Livrable | Format | Jalon |
|----------|--------|-------|
| Cahier des charges, cahier technique, modèle de menaces | Markdown dans `docs/` | J0 |
| Maquettes des écrans | Canva IA (4 écrans) + aperçus PNG | J0 |
| Dépôt GitHub avec pipeline DevSecOps | GitHub Actions | J1 |
| App v0.1 : programmation + mode Standard | APK signé | J2 |
| App v0.2 : mode Forcé (Device Owner) + journal | APK signé | J3 |
| App v1.0 : durcissement, rapport de sécurité, SBOM, provenance | GitHub Release | J4 |
| (Option) Mode Extinction root | Branche `experimental/root` | après v1.0 |

## 7. Planning indicatif

| Jalon | Contenu | Charge estimée |
|-------|---------|----------------|
| J0 | Setup Android Studio, bases Kotlin, documents | 5 h |
| J1 | Dépôt, pre-commit, CI, CodeQL, Dependabot | 3 h |
| J2 | UI, AlarmManager, Device Admin, mode Standard, tests | 6 h |
| J3 | Device Owner, Lock Task, reprise après redémarrage, journal | 6 h |
| J4 | Durcissement, pentest de ta propre app (MobSF, drozer), release | 4 h |

Total : **~24 h** (la roadmap annonçait 12 h, sans la partie DevSecOps).

## 8. Critères d'acceptation (recette)

- [ ] Une plage 22:00 + 30 min bloque le téléphone à 22:00 ±1 min, écran éteint et app fermée.
- [ ] Redémarrer pendant la plage → le blocage reprend au démarrage.
- [ ] Changer l'heure système pendant la plage ne raccourcit pas le blocage.
- [ ] Appel d'urgence possible depuis l'écran de blocage.
- [ ] Le code de secours lève le blocage et l'événement apparaît dans le journal.
- [ ] Pipeline CI vert ; rapport CodeQL sans alerte haute ; SBOM et attestation jointes à la release.
- [ ] `adb shell am broadcast` vers les récepteurs de l'app depuis une autre app → rejeté.
