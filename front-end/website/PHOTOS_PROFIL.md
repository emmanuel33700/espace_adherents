# Photos de profil privées

## Mission pour l’IA backend

Implémenter la lecture authentifiée dans resource-adherents à partir des contrats partagés déjà modifiés. Angular utilise directement le client généré. Aucun accès de secours au partage public n’est prévu.

### Contrat OpenAPI à respecter

- À la racine du dépôt, utiliser `swaggers/resource-adherents.yaml` et `swaggers/resource-utilitaire.yaml` comme sources de vérité. Régénérer les interfaces et modèles Java selon les conventions du backend, puis implémenter les contrôleurs, services et DAO. Préserver les personnalisations existantes. Ne pas créer de route parallèle ni modifier manuellement le client Angular généré.
- Implémenter GET `/adherent/{idadh}/photo`, tag `adherent`, operationId `getUserPhoto`, identifiant positif int64. Conserver le PUT multipart existant. Vérifier le scope OAuth2 `ress-adherent-read` (403 si absent) puis les droits sur la cible.
- Angular appelle `AdherentService.getUserPhoto({ idadh })` et attend un `Observable<Blob>`. Répondre au header `Accept: image/png` avec un PNG valide non vide, schéma OpenAPI string/binary. Convertir les anciens formats à l’import ou à la lecture. Ne pas simplement changer leur type MIME. Ne renvoyer ni JSON, ni base64, ni URL.
- Réutiliser la validation Bearer de l’API. Répondre 401 avec WWW-Authenticate pour un jeton absent ou invalide. Ne jamais accepter de jeton dans l’URL.
- Vérifier côté serveur le droit du demandeur à voir la photo de cet adhérent à chaque lecture. Examiner les règles du profil personnel, du trombinoscope, de la gestion de saison, des événements et des groupes de diffusion. Respecter les restrictions de visibilité existantes. Documenter la matrice retenue. Si une règle manque, refuser par défaut et signaler l’arbitrage métier. La connaissance de l’identifiant ou la seule connexion ne suffit pas.
- Répondre 400 pour un identifiant mal formé, 404 uniforme pour une cible interdite, inconnue ou sans photo. Ne divulguer aucun chemin dans les erreurs. Journaliser en interne les incohérences de stockage.
- Répondre 200 avec Content-Type image/png, Cache-Control private, no-store et X-Content-Type-Options nosniff. Exclure la route du cache partagé. Prévoir CORS pour les origines du frontend, GET et Authorization avec prévol OPTIONS.
- Résoudre le fichier depuis la référence interne de l’adhérent. Garantir que le fichier reste dans le stockage privé, y compris pour les anciennes références et liens symboliques. Aucune redirection vers le partage. Conserver la compatibilité du PUT (file, fileName, réponse sans corps), contrôler les droits d’écriture, le format décodé, le poids et les dimensions. Générer la clé de stockage côté serveur indépendamment de fileName.

### Données et déploiement

1. Renseigner systématiquement `hasPhotoProfil` (booléen en lecture seule) dans Adherent, participantsEvenement et inscritsMailingListe. Renvoyer false si absent ou masqué. Ignorer la valeur envoyée à l’écriture. Garder la référence au fichier en interne et ne plus exposer lienPhotoProfil. Conserver `id` comme identifiant adhérent, issu de id_adherents dans AgendaDaoImpl et ListeDiffusionDAOImpl.
2. Déployer les deux ressources et le frontend de manière coordonnée. Vérifier que les jetons des utilisateurs autorisés portent le scope de lecture.
3. Fermer /partage/photosprofil/ à la source et au proxy sur tous les environnements, purger les caches publics éventuels et supprimer lienPhotoProfil des réponses après migration. Vérifier que toutes les anciennes photos restent disponibles via GET. Si l’infrastructure relève d’un autre dépôt, livrer les consignes de configuration et signaler cette dépendance.

### Recette backend

Automatiser les cas 200 pour soi et pour chaque consultation tierce autorisée, 401, 400 et 404 ci-dessus. Vérifier les en-têtes et les octets, le remplacement et le premier ajout par PUT suivis du GET, le refus d’écriture non autorisée, la cohérence des trois modèles et la révocation des droits. Vérifier après déploiement qu’une ancienne URL connue ne restitue plus le fichier. Livrer les tests exécutés et les éventuels arbitrages restants.
Implémenter l'interface dans AdherentApi et l'implémenter dans AdherentApiImpl. respecter les meme facon d'implémenter que les autres opérations

## Vérification de compatibilité Angular

Depuis `front-end/website`, avec ng-openapi-gen 1.1.0 disponible dans le PATH, lancer `npm run geneapiadh`, `npm run geneapiutil` puis `npm run build`. Vérifier que le client régénéré conserve getUserPhoto, le résultat Blob et les trois champs hasPhotoProfil. Toute évolution des contrats doit être coordonnée avec le frontend.

Tester le bandeau, la modification du profil, le trombinoscope, la liste et la fiche de saison, les participants à un événement et les inscrits à un groupe de diffusion. Vérifier le rafraîchissement après PUT et l’absence de requêtes vers /partage/photosprofil/.
