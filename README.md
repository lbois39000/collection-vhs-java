# Collection VHS en Java

Portage du catalogue C# vers Java 21, Spring Boot, Thymeleaf et Spring Security.
Les pages HTML et l’API JSON utilisent le même catalogue. Spring JDBC exécute
les requêtes et Flyway crée le schéma et importe les données versionnées.

## Démarrer

Avec Java 21 et Maven 3.9, exécuter `mvn spring-boot:run` depuis ce dossier.
L’application écoute sur le port 8080 et conserve les données dans `data/`
avec H2. Créer un compte depuis la page d’accueil, puis se connecter.

Pour une base MySQL dédiée au projet Java, renseigner `VHS_DB_URL`,
`VHS_DB_USER` et `VHS_DB_PASSWORD`. Exemple d’URL JDBC
`jdbc:mysql://localhost:3306/collection_vhs_java`. Flyway applique les
migrations au démarrage. La base et les comptes de la version C# demandent
une migration distincte.

## Parcours et API

- Accueil public, inscription, connexion et déconnexion par formulaire.
- Couverture `/Page1`, catalogue à raison de quatre fiches par page, puis notes.
- `GET /api/catalogue/categories` et `GET /api/catalogue/pages/{page}`.
- `GET /api/images/{filename}`, `POST /api/images` (champ multipart `file`) et
  `GET /api/antiforgery/token`. Pour le POST, renvoyer le jeton CSRF dans
  l’en-tête indiqué par la réponse de l’API.
- `GET /health` vérifie également la connexion à la base.

Le catalogue et les API utilisent la session Spring Security. Un appel
anonyme à l’API renvoie HTTP 401.

## Origine des données

Les migrations EF Core du [dépôt C#](https://github.com/lbois39000/collection-vhs/tree/7f85ad9b984340a44c6699ba95bc6698262f21f1)
ont fourni la base initiale de 84 fiches. La migration Flyway V4 complète
les données avec la [maquette HTML de 30 pages](https://drive.google.com/drive/folders/1BHMd4PkS-tmNkHMPMf5FMIp3T__oQzjx).
Elle conserve les identifiants des fiches existantes, ajoute 11 entrées
et reprend l’ordre, les prix et les crédits des diapositives. Les deux
exemplaires de Pédale douce figurent sur des fiches distinctes.

Les 95 affiches référencées par les pages HTML correspondent aux fichiers
de [l’archive des affiches](https://drive.google.com/file/d/12o7T55CAZNyns0Wh5LkbcCJCo8X6Cdef/view?usp=drivesdk).
Les fichiers CSS de la version C# servent de base au rendu Thymeleaf.

Les images téléversées sont stockées dans `data/images/`. Définir
`VHS_IMAGE_DIR` pour choisir un autre répertoire. Définir `VHS_REMEMBER_KEY`
pour conserver les connexions mémorisées lors du redémarrage du service.
