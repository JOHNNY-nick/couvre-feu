# Politique de sécurité

## Versions supportées
Seule la dernière release publiée reçoit des correctifs de sécurité.

## Signaler une vulnérabilité
Merci de **ne pas** ouvrir d'issue publique. Utilise la fonction
**Security → Report a vulnerability** (signalement privé GitHub).

Engagement : accusé de réception sous 72 h, évaluation sous 7 jours,
correctif ou plan d'action sous 30 jours pour une vulnérabilité haute ou critique.

## Vérifier un APK
```bash
sha256sum -c SHA256SUMS.txt
gh attestation verify couvre-feu-vX.Y.Z.apk -R JOHNNY-nick/couvre-feu
apksigner verify --print-certs couvre-feu-vX.Y.Z.apk
```
L'empreinte du certificat de signature attendue est publiée dans le README.
