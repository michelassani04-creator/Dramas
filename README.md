# Dramas

Application Android (Kotlin / Jetpack Compose) + API + site admin.
Aucune donnée n'est figée dans l'application : tout vient du site admin.

## 1. Lancer le serveur (API + site admin)

```
cd server
ADMIN_PASSWORD="choisissez-un-mot-de-passe" node server.js
```

Ouvrez http://localhost:8080 et connectez-vous. Dans l'admin :

- Catalogue : créez une série, collez les URL des vidéos (MP4 ou HLS .m3u8), réglez « gratuits jusqu'à l'épisode X » et « prix des suivants Y ».
- Tarifs & VIP : packs de jetons, formules VIP.
- Codes promo, Réglages (plafond de pubs, récompenses des 7 jours, genres).

Les données sont dans `server/data/db.json` (à sauvegarder). Pour la production : hébergez `server/` sur un serveur Node avec HTTPS (variable `DATA_DIR` pour un disque persistant).

## 2. Compiler l'application

L'adresse du serveur est fixée à la compilation :

```
gradle assembleDebug -PapiUrl=https://votre-domaine
```

Avec GitHub Actions : poussez le projet, puis Settings > Secrets and variables > Actions > Variables > `API_URL`. L'APK est dans les artefacts du workflow « Build APK ».

Par défaut, `http://10.0.2.2:8080` (émulateur Android vers votre ordinateur).

## État actuel

Fait : catalogue, épisodes, prix, packs, VIP, config, codes promo (validés par le serveur, un usage par appareil), lecteur vertical, tiroir d'épisodes, paywall, récompenses, favoris, historique, profil.

Pas encore fait (phases suivantes) :
- Comptes et portefeuille de jetons côté serveur (aujourd'hui le solde est local à l'appareil).
- Paiements réels (Google Play Billing, Mobile Money) : dans la version debug les achats sont simulés, dans la version release ils sont désactivés.
- Publicités (AdMob, etc.), notifications push, DRM, analytique et tableau de bord admin, upload et encodage des vidéos (aujourd'hui : liens vers vos vidéos hébergées ailleurs).
