# Spring Boot 4 — 19 décembre 2026

Le projet utilise Java 21 et Spring Boot 4.2.1. Le BOM gère Spring Security 7.2.1,
Jackson 3.1.9, Tomcat 11.0.30, PostgreSQL 42.7.15 et Log4j API 2.26.1.
Le parent 3.0.0-SNAPSHOT fixe Commons Lang à 3.22.0 et Nimbus JOSE JWT à 10.11.1.
Les tests utilisent JUnit Jupiter 6.1.3.
Springdoc 3.3.0 et lib-mail utilisent les annotations Swagger 3.0.0.

Lancer `mvn clean verify` pour les tests par défaut et la construction des JAR.
Les profils `integration` et `live` nécessitent une validation distincte.
Les mises à jour et le contrôle des versions embarquées ne constituent pas
un audit exhaustif des avis de sécurité.

---

# Mise à jour des dépendances — 27 octobre 2026

Les correctifs sont centralisés dans le `pom.xml` parent et s'appliquent à tous
les modules, dont `resource-utilitaire`. Spring Boot reste en 3.5.16 et Java en 21.
Cette version de Spring Boot est la dernière 3.5 disponible sur Maven Central
au moment du contrôle.

| Dépendance | Avant | Après |
| --- | --- | --- |
| Jackson (BOM, dont core et databind) | 2.21.4 | 2.21.8 |
| Nimbus JOSE JWT | 9.47 | 10.10 |
| Apache Commons Lang | 3.17.0 | 3.21.0 |
| Log4j API (BOM Log4j) | 2.24.3 | 2.25.5 |
| Tomcat embarqué | 10.1.55 | 10.1.61 |
| PostgreSQL JDBC | 42.7.11 | 42.7.14 |

Les propriétés du BOM Spring Boot pilotent les familles de dépendances afin de
conserver leurs versions alignées. Nimbus est explicitement géré dans
`dependencyManagement` : la version importée transitivement par Spring Security
restait en 9.47.

## Contrôle effectué

Les coordonnées Maven des dépendances réellement embarquées dans les quatre
JAR ont été interrogées auprès de [OSV](https://osv.dev/) via son API `querybatch`.
Le composant Spring Boot `spring-boot-jarmode-tools` a été vérifié séparément.
Les versions correctives ont été vérifiées sur [Maven Central](https://repo.maven.apache.org/maven2/).

Le contrôle passe de **21 à 2 associations dépendance/avis de sécurité**.
Les 19 associations supprimées concernent Jackson, Nimbus, Commons Lang,
Log4j API, Tomcat et PostgreSQL JDBC. Ces résultats dépendent des avis publiés
à la date du contrôle ; ils ne garantissent pas l'absence de vulnérabilités.
Le contrôle porte sur les dépendances embarquées, pas sur les plugins Maven
ni les dépendances exclusivement utilisées pour les tests.

## Deux alertes restantes : Spring MVC 6.2.19

- [CVE-2026-47890 / GHSA-j9f9-w8pj-32f8](https://osv.dev/vulnerability/GHSA-j9f9-w8pj-32f8) : corruption des flux SSE lors du rendu de fragments.
- [CVE-2026-47884 / GHSA-pc63-qcmh-9cmg](https://osv.dev/vulnerability/GHSA-pc63-qcmh-9cmg) : limitation de chemins dans `XsltView`.

Les avis incluent la branche 6.2 jusqu'à 6.2.19. Aucun correctif public 6.2 plus
récent n'était disponible sur Maven Central lors du contrôle. Les correctifs
publics signalés par les avis sont en Spring Framework 7.0.9. Leur adoption
nécessite une migration compatible de l'ensemble Spring Boot / Spring Security /
Springdoc ; forcer seulement Spring Framework 7 dans Boot 3.5 serait incohérent.
L'exploitabilité de ces deux fonctionnalités dans cette application n'a pas été
établie par ce contrôle de versions. Ces alertes restent ouvertes et ne sont
pas supprimées de l'audit.

## Validation

- Reconstruction de tous les modules avec `clean package -DskipTests` : réussie.
- `verify` : **15 tests réussis**, aucun échec.
- Tests d'intégration et tests live exclus par la configuration Maven habituelle.
- Variables de test : ports à `0` et `LOGGING_LEVEL_ORG=INFO`.
- Un keystore de test temporaire `mytest.jks` (alias `mytest`) a été généré pour
  les tests d'autorisation, puis supprimé. Les tests existants le demandent
  explicitement ; la clé privée de production n'a pas été utilisée pour ces tests.
