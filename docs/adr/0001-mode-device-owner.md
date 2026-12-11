# ADR 0001 — Mode Forcé via Device Owner plutôt que root

- **Statut :** accepté
- **Date :** 2026-12

## Contexte
La roadmap proposait le root pour obtenir un « contrôle forcé ». `lockNow()` seul se contourne en déverrouillant immédiatement.

## Décision
Le mode Forcé repose sur **Device Owner + Lock Task Mode**. Le root reste un mode expérimental isolé dans une branche.

## Conséquences
- (+) Aucun déverrouillage du bootloader, aucune perte de garantie, surface d'attaque réduite.
- (+) Politiques natives : `DISALLOW_SAFE_BOOT`, `setUninstallBlocked`, heure automatique imposée.
- (−) Activation via adb sur un appareil sans compte : à documenter pas à pas.
- (−) Le téléphone n'est pas éteint, seulement inutilisable.
