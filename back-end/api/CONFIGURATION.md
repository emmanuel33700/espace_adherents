# Configuration commune aux quatre JAR

Un seul fichier `.env`, à la racine de l'API, fournit les paramètres des quatre
services. Chaque `application.properties` embarqué référence ses variables.
Les bibliothèques `lib-*` utilisent la configuration du service qui les embarque.

Pour une nouvelle installation :

```bash
cp .env.example .env
chmod 600 .env
```

Renseigner les identifiants PostgreSQL, OAuth, Mailjet, les chemins et les URL.
Le `.env` local est ignoré par Git et reste à l'extérieur des JAR.
Les anciens `.env` par service sont remplacés par ce fichier commun.

Les paramètres identiques sont partagés. Ceux qui diffèrent portent un préfixe
`AUTHORIZATION_SERVER_`, `ADHERENTS_`, `AUTHORIZATION_` ou `UTILITAIRE_`.
Les connexions PostgreSQL restent configurables séparément pour chaque service.
Les ports sont `OAUTH_PORT`, `ADHERENTS_PORT`, `AUTHORIZATION_PORT` et `UTILITAIRE_PORT`.

## Lancement local

```bash
./start-resources.sh
# Ou, pour les JAR déjà compilés :
./start-resources-simple.sh
```

Les deux scripts transmettent le même chemin absolu `ENV_FILE` aux quatre JAR.
Les ports sont lus depuis le `.env` commun. Le profil se choisit au lancement
(`SPRING_PROFILES_ACTIVE`, ou `--profile` dans `start-resources.sh`).

Pour utiliser un fichier commun situé ailleurs :

```bash
ENV_FILE=/etc/espace-adherents/.env ./start-resources.sh --no-build --profile prod
```

## Lancement des JAR déployés

Fournir le même `ENV_FILE` à chaque processus Java :

```bash
ENV_FILE=/etc/espace-adherents/.env SPRING_PROFILES_ACTIVE=prod \
java -jar /opt/espace-adherents/resource-authorization.jar
```

Sans `ENV_FILE`, Spring charge `.env` dans le répertoire de travail du processus.
Pour lancer directement un JAR depuis la racine de l'API, ce défaut convient.
Depuis un autre répertoire, préciser le chemin absolu du fichier commun.

Les variables d'environnement du processus remplacent les valeurs du fichier.
Les arguments Spring (`--server.port=8083`, par exemple) restent prioritaires.
L'import est facultatif pour permettre de fournir toute la configuration par
l'environnement. Sans fichier, toutes les variables nécessaires doivent être définies.
Une modification du `.env` nécessite un redémarrage, sans recompilation du JAR.

## Format et compilation

Le `.env` est lu au **format Java Properties** : `NOM=valeur`, sans `export`
ni guillemets. Les espaces internes, `#`, `$` et `=` dans les valeurs sont littéraux ;
les antislashs doivent être doublés (`\\`). Ne pas charger ce fichier avec `source`.

Le `.env.example` ne contient pas de mots de passe. Renseigner les valeurs vides
pour les fonctions utilisées.

## Keystore externe

Les fichiers `mytest.jks` et `privatekey.jks` se trouvent à la racine de l'API,
à côté du `.env`. Ils sont ignorés par Git et exclus des JAR. Le `.env` choisit
le fichier utilisé pour signer les JWT :

```properties
JKS_KEYSTORE=mytest.jks
```

Un chemin relatif est résolu depuis le dossier du fichier `ENV_FILE` (ou du
`.env` par défaut). Un chemin absolu est également accepté, par exemple
`JKS_KEYSTORE=/etc/espace-adherents/privatekey.jks`. Le chargement se fait
uniquement depuis le système de fichiers. Conserver `JKS_KEYPASS` et `JKS_ALIAS`
correspondant au keystore choisi. Déployer ce fichier avec le `.env` et limiter
ses permissions, par exemple `chmod 600 *.jks`.

## Clés publiques externes

Les trois services de ressources partagent le fichier `public.txt` à la racine
de l'API, sélectionné dans le `.env` par `KEY_PUBLIC=public.txt`. Un chemin
relatif est résolu depuis le dossier du `.env`, comme pour le keystore ; un
chemin absolu est également accepté. Déployer cette clé avec le `.env`.

Les anciennes copies identiques des trois services sont regroupées en un seul
fichier. `publickey.txt` contient une autre clé et reste disponible à la racine
pour les configurations qui l'utilisent. Ces deux fichiers sont exclus des JAR.

Les ressources Maven excluent les `.env*`, les `*.jks` et les `application-*.properties`
des archives. Après migration, utiliser `clean package` pour supprimer les
anciennes copies de configuration dans `target/classes`.

## Configuration Logback commune

Les quatre JAR utilisent le même `logback.xml` externe, à la racine de l'API.
Les scripts transmettent son chemin absolu via `LOGGING_CONFIG`. Pour lancer
un JAR directement depuis la racine, le chemin par défaut `file:logback.xml`
convient. Depuis un autre dossier, fournir aussi le chemin Logback :

```bash
ENV_FILE=/etc/espace-adherents/.env \
LOGGING_CONFIG=file:/etc/espace-adherents/logback.xml \
java -jar /opt/espace-adherents/authorization-server.jar
```

Les deux scripts centralisent les journaux dans `api/logs/`, avec un fichier
`<spring.application.name>.log` par service. Les sorties console (y compris les
erreurs de démarrage) sont conservées dans `api/logs/console/<service>.log`.
Ce dossier est ignoré par Git. Les scripts passent un chemin absolu
`--logging.file.path`, indépendant du dossier de travail des JAR.
Pour un lancement direct sans script, le défaut reste `logs/` dans le dossier
de travail. Chaque service possède un nom distinct. Le niveau par défaut est INFO. `LOGGING_FILE_PATH` et `LOGGING_LEVEL_ROOT`
permettent de changer le dossier et le niveau via le `.env` ou l'environnement,
par exemple `/home/webuser/log` et `DEBUG`. Redémarrer les services après modification.

Les configurations `logback*.xml` sont exclues des ressources des JAR.
Les tests conservent leur propre `logback-test.xml`, utilisé uniquement par Maven.

## Redirection OAuth2 en préproduction

Dans `APP_DIR/.env` (par défaut `/home/webuser/application/.env`), définir la variable suivante.
Conserver les autres URI nécessaires sur la même ligne, séparées par des virgules.
Créer ce fichier avant le premier lancement. Spring le lit directement et le script le laisse intact.
Une variable exportée dans le shell est prioritaire. En local, laisser la variable
absente pour conserver le callback localhost.

```dotenv
OAUTH2_WEB_REDIRECT_URIS=https://dev.jalle-astro.fr/auth/callback
```

Avant redémarrage, vérifier la liste du processus actif. Si le callback est déjà
présent, examiner la réponse 400 et les journaux dans APP_DIR/logs/console/authorization-server.log
et APP_DIR/logs/access/ avant tout changement.

Après mise à jour des sources, depuis back-end/api, avec les JAR déjà compilés,
relancer les quatre services pendant une fenêtre de maintenance.

```bash
bash ./start-resources-dev.sh stop && bash ./start-resources-dev.sh
```

Actualiser aussi la copie du script dans /home/webuser/application si elle est utilisée.
Depuis https://dev.jalle-astro.fr, vérifier que la connexion ouvre la page de login
puis revient sur /auth/callback après authentification.

## Connexion et déconnexion des adhérents

Le serveur d’autorisation sert le formulaire, la confirmation de déconnexion
et la page publique de fin de session. Open Sans et sa licence sont embarquées.
Le proxy doit transmettre tout le contexte `/authorization-server`, y compris
`/auth/account.css`, `/auth/open-sans.woff2` et `/signed-out`.

Configurer `WEB_APP_BASE_URL` avec l’URL publique du site Angular, sans requête
ni fragment. Le sous-chemin éventuel est conservé. La racine du site déclenche
la connexion OAuth. La demande de réinitialisation utilise `auth/requestreset`
sous cette même racine.

| Environnement | WEB_APP_BASE_URL |
| --- | --- |
| Local (défaut) | http://localhost:4200 |
| Préproduction | https://dev.jalle-astro.fr |
| Production | URL HTTPS réelle de la racine du front de production |

Exemple local des trois services qui produisent les liens publics

```dotenv
WEB_APP_BASE_URL=http://localhost:4200
ADHERENTS_VALIDATIONMAIL_URL=http://localhost:4200/auth/register
VALIDATION_PASSWORD_URL=http://localhost:4200/auth/validreinitpwd
```

Avec un déploiement sous `/site`, ajouter `/site` après le port ou le domaine
dans les trois valeurs. Confirmer ces URL dans chaque environnement.
`authorization-server` ajoute `auth/requestreset` à la racine.
Les deux URL de courriel incluent déjà la route, sans requête ni fragment.
`resource-adherents` appelle `lib-adherent` pour produire `confirmation_link`
(`mail`, `id`). `resource-authorization` produit `valid_psw_link` (`key`, `id`).
Aucun appel à cet envoi d’activation n’a été identifié pour
`AUTHORIZATION_VALIDATIONMAIL_URL` ou `UTILITAIRE_VALIDATIONMAIL_URL`.

Le proxy du front doit servir le fichier Angular `index.html` sur ouverture
directe des routes sous `auth/`, en conservant le chemin et la requête.
Tester les deux courriels dans un navigateur vierge, sans consigner les URL,
clés ou mots de passe dans les journaux. Vérifier les CGU à l’activation,
le retour à la connexion et le refus des clés incorrectes, réutilisées ou
vieilles de dix minutes ou plus. Vérifier en PostgreSQL que
`users.datemodificationclee` conserve l’heure (type timestamp).
Confirmer pour chaque client l’URI exacte de retour `auth/callback` avec PKCE
et tester `auth/logout`, la confirmation Spring, le POST avec CSRF et `/signed-out`.


En préproduction, dans `/home/webuser/application/.env`, renseigner les deux
variables indépendantes (conserver les autres callbacks autorisés si nécessaire).

```dotenv
WEB_APP_BASE_URL=https://dev.jalle-astro.fr
OAUTH2_WEB_REDIRECT_URIS=https://dev.jalle-astro.fr/auth/callback
```

Après publication du code, depuis les sources à jour dans `back-end/api`,
reconstruire le JAR avant de relancer les quatre services pendant la maintenance.

```bash
mvn -pl authorization-server -am package -DskipTests
bash ./start-resources-dev.sh stop && bash ./start-resources-dev.sh
```

### Tests locaux avec un magasin temporaire

Avec un JDK 21, lancer `mvn clean test` depuis `back-end/api`. Le test OAuth2 génère un magasin JKS temporaire avec keytool. Pour utiliser un magasin de test existant, ajouter `-Dtest.keystore=/chemin/absolu/test.jks`.

### Recette navigateur

Avec un navigateur en anglais, en navigation privée sur mobile et ordinateur,
ouvrir la racine du front. Vérifier la page française, la tabulation, les erreurs
de saisie et le lien public de réinitialisation. Repartir de la racine, essayer
un mot de passe erroné puis le bon et vérifier le passage par le callback
jusqu’au tableau de bord. Ouvrir la déconnexion, vérifier que la simple
consultation conserve la session Spring, confirmer puis vérifier que le site
attend le clic sur « Se reconnecter ». Cliquer immédiatement et vérifier que
les identifiants sont de nouveau demandés et que l’ancien cookie de session
ne permet plus de reprendre la connexion.
