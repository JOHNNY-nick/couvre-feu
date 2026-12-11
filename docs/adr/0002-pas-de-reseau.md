# ADR 0002 — Application sans accès réseau

- **Statut :** accepté

## Décision
L'app ne déclare pas `INTERNET` et la retire explicitement (`tools:node="remove"`). La CI échoue si elle réapparaît dans le manifest fusionné.

## Conséquences
- (+) Toute une catégorie de risques MASVS-NETWORK et de fuite de données disparaît.
- (+) Argument de confiance fort pour l'utilisateur.
- (−) Pas de rapport de crash distant : on s'appuie sur les tests et le journal local.
