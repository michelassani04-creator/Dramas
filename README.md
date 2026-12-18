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

## Hébergement gratuit sur Render (serveur + admin)

1. Créez une base Postgres gratuite (Neon ou Supabase) et copiez son adresse de connexion (`postgresql://...`).
2. Sur render.com : New > Web Service > choisissez le dépôt GitHub Dramas.
   - Root Directory : `server`
   - Build Command : `npm install`
   - Start Command : `node server.js`
   - Instance Type : Free
3. Variables d'environnement :
   - `ADMIN_PASSWORD` : un mot de passe long et secret
   - `DATABASE_URL` : l'adresse de la base de l'étape 1
4. Une fois en ligne (`https://dramas-api.onrender.com`, par exemple), ouvrez cette adresse : c'est votre site admin.
5. Sur GitHub, mettez cette adresse dans la variable `API_URL` (Settings > Secrets and variables > Actions > Variables), puis relancez un build pour obtenir un APK qui pointe vers votre serveur en ligne.

Sans `DATABASE_URL`, le serveur écrit dans un fichier local, qui est effacé à chaque redémarrage sur Render.
Sur la formule gratuite, le serveur s'endort après 15 minutes sans visite et met environ une minute à se réveiller.

## Version « refonte » : ce qui se configure dans le site admin

- **Catalogue** : studio, étiquettes, public (Hommes/Femmes/LGBTQ+), doublé, anime, VIP seul, date de sortie (futur = « Bientôt »), réduction du jour.
- **Tarifs & VIP** : packs (le % bonus est calculé), formules VIP (prix barré, étiquette, avec/sans pubs, note).
- **Réglages** : lignes de filtres de « Catégories », sections du Top 10, tâches de récompenses, échange de points, coffre quotidien, liens CGU / confidentialité.
- Les vues (Classement quotidien/hebdo/mensuel/annuel) sont comptées par le serveur.

Limites : portefeuille, points, rappels et suivis restent locaux à l'appareil ; achats et pubs simulés en debug uniquement.

## V2 : comptes et portefeuille sur le serveur

- Chaque téléphone obtient un **compte invité** au premier lancement. Jetons, points, VIP, épisodes débloqués, connexion quotidienne, coffre et tâches sont **gérés par le serveur** (l'app affiche une copie et le serveur fait foi).
- Écran **Compte** : créer un compte (e-mail + mot de passe) pour retrouver ses jetons après réinstallation ou sur un autre téléphone. Pas encore de récupération de mot de passe.
- Admin : onglet **Utilisateurs** (liste, cadeau de jetons ou de jours VIP).
- Variable d'environnement **ALLOW_SIMULATED_PURCHASES=1** (Render, Environment) : autorise les achats et pubs SIMULÉS pour les tests. À laisser absente en production : les achats répondent alors « Paiement bientôt disponible ».
- Les récompenses « lien / notifications / e-mail / invitation » ne sont pas vérifiables : elles sont limitées par compte et par jour, mais un utilisateur peut créer plusieurs comptes invités. Gardez des montants raisonnables.
