## Quoi / pourquoi
<!-- Résumé, issue liée : Closes #… -->

## Type
- [ ] feat  - [ ] fix  - [ ] sec  - [ ] chore/ci  - [ ] docs

## Checklist qualité
- [ ] Tests unitaires ajoutés ou mis à jour
- [ ] `./gradlew lint detekt testDebugUnitTest` passe en local
- [ ] Captures d'écran si l'UI change

## Checklist sécurité
- [ ] Aucun nouveau composant exporté (ou justifié + protégé par permission)
- [ ] `PendingIntent` en `FLAG_IMMUTABLE`, intents explicites
- [ ] Aucune nouvelle permission (ou justifiée dans le cahier technique)
- [ ] Aucun secret, aucune donnée personnelle dans les logs
- [ ] Modèle de menaces relu si `system/`, le manifest ou `.github/` changent
