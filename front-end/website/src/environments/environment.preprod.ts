/**
 * @license
 * Copyright Akveo. All Rights Reserved.
 * Licensed under the MIT License. See License.txt in the project root for license information.
 */
export const environment = {
  production: true,
  resource_adherents: 'https://apidev.jalle-astro.fr/resource-adherents',
  resource_authorization: 'https://apidev.jalle-astro.fr/resource-authorization',
  resource_utilitaire: 'https://apidev.jalle-astro.fr/resource-utilitaire',

  endpoint_authorisation_serveur: 'https://apidev.jalle-astro.fr/authorization-server/oauth/',
  as_clientId: 'espaceAdh-web',
  // Une valeur vide utilise /auth/callback sous l’URL de base de l’application.
  as_redirectUri: '',
  as_scope: [
    'ress-autorization-read', 'ress-autorization-write', 'ress-autorization-del',
    'ress-adherent-admin', 'ress-adherent-read', 'ress-adherent-write', 'ress-adherent-del',
    'ress-adhesion-admin', 'ress-adhesion-read', 'ress-adhesion-write', 'ress-adhesion-del',
    'ress-communication-read',
  ].join(' '),


  // Lien des dépots des photos de profil (attention a mettre le / en fin d'url)
  url_photo_profil: 'https://apidev.jalle-astro.fr/partage/photosprofil/',

  // Lien vers les documents (attention a mettre le / en fin d'url)
  url_document: 'https://apidev.jalle-astro.fr/partage/documents/',
};
