# Location de voitures — projet DevOps EMSI

API REST Java 17 / Spring Boot pour gérer un petit parc automobile et ses réservations. Le dépôt illustre la chaîne du cahier des charges : Git, tests et couverture, analyse de code, scans de sécurité, image Docker, Terraform/Ansible, Kubernetes, métriques, alertes et logs.

## Fonctionnalités de l'API

| Méthode | Route | Action |
| --- | --- | --- |
| `GET` | `/api/cars` | Lister les voitures |
| `GET` | `/api/cars/{id}` | Lire une voiture |
| `POST` | `/api/cars` | Ajouter une voiture |
| `DELETE` | `/api/cars/{id}` | Supprimer une voiture |
| `GET` | `/api/rentals` | Lister les réservations |
| `POST` | `/api/rentals` | Réserver une voiture pour une période |
| `POST` | `/api/rentals/{id}/cancel` | Annuler une réservation |

Exemple de voiture : `{"brand":"Dacia","model":"Logan","registration":"123-A-1","dailyRate":300}`.
Exemple de réservation : `{"carId":1,"customerName":"Ali","startDate":"2026-10-01","endDate":"2026-10-05"}`.
Les réservations dont les dates se chevauchent sont refusées. Les erreurs renvoient un objet JSON avec un champ `error`.

## Démarrage local

Prérequis : Java 17, Maven 3.6+ et Docker Desktop en fonctionnement.

```powershell
mvn spring-boot:run
```

Sans configuration de base, l'application utilise une base H2 en mémoire. Pour démarrer l'API avec PostgreSQL dans Docker :

```powershell
docker compose up --build
```

L'interface de gestion s'ouvre sur `http://localhost:8080` ; elle permet d'ajouter des voitures et de créer/annuler des réservations. L'API REST reste accessible sous `/api/cars` et `/api/rentals`. Liveness/readiness : `/actuator/health/liveness` et `/actuator/health/readiness`. Métriques Prometheus : `/actuator/prometheus`.

## Pipeline GitHub Actions

Le workflow `CI-CD` s'exécute sur les pushes vers `main`/`develop` et les pull requests. Il lance Maven, JaCoCo et Checkstyle, vérifie les secrets avec Gitleaks, construit l'image et bloque une vulnérabilité critique détectée par Trivy. Une image SHA est publiée sur GHCR lors d'un push. SonarQube s'ajoute si `SONAR_TOKEN` et `SONAR_HOST_URL` sont configurés.

Après avoir poussé ce dépôt sur GitHub :

1. Protéger `main` et `develop`, exiger une pull request et le workflow `verify` avant fusion.
2. Pour SonarQube ou SonarCloud, ajouter le secret `SONAR_TOKEN` et la variable `SONAR_HOST_URL`. Pour SonarCloud, ajouter aussi `SONAR_ORGANIZATION`; pour les deux modes, `SONAR_PROJECT_KEY` est facultatif et vaut `location-voitures` par défaut. Le workflow attend le quality gate avec `sonar.qualitygate.wait=true`.
3. Pour le déploiement AWS, ajouter le secret `AWS_ROLE_ARN` et les variables `AWS_REGION` et `EKS_CLUSTER_NAME` (détails dans `docs/DEPLOIEMENT.md`).
4. Créer les environnements GitHub `recette` et `production`. Ajouter des reviewers requis à `production` pour que le déploiement manuel soit validé par une personne.

`develop` publie l'image et déploie automatiquement vers la recette. Le workflow `Production deployment` lance le déploiement en production après validation de l'environnement. Le rollback s'effectue avec `kubectl rollout undo deployment/location-api -n production`.

## Infrastructure et environnements

- `terraform/eks` décrit un VPC et un cluster AWS EKS avec groupe de nœuds géré. Le point d'accès Kubernetes est limité au CIDR d'administration fourni dans `admin_cidrs`.
- `ansible/playbook.yml` applique de façon idempotente les manifests avec Kustomize après la préparation du cluster.
- `kubernetes/overlays/{development,staging,production}` isole les trois environnements par namespace. La production inclut un HPA.
- `kubernetes/base` contient l'API, PostgreSQL persistant, Ingress TLS, sondes, limites de ressources, RBAC, NetworkPolicies et règles Prometheus.
- PostgreSQL utilise un PVC. Le manifeste est prévu pour un projet pédagogique ; une base de production réelle demande aussi sauvegardes, restauration testée et maintenance.

Les commandes, secrets nécessaires, installation de l'Ingress, du monitoring et du collecteur de logs sont décrits dans [`docs/DEPLOIEMENT.md`](docs/DEPLOIEMENT.md). Le schéma de bout en bout est dans [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), et le guide de démonstration dans [`docs/DEMONSTRATION.md`](docs/DEMONSTRATION.md).

## Organisation Git suggérée

- `main` : versions stables et production.
- `develop` : intégration et déploiement recette.
- `feature/*` : changements livrés par pull request vers `develop`.
- Tags `vMAJEUR.MINEUR.PATCH` : versions démontrables. Les tags SHA d'image utilisés dans Kubernetes sont immuables.

Faire des commits personnels courts et réguliers. Ne jamais committer `terraform.tfvars`, un fichier d'état Terraform, un mot de passe, un token, une clé privée ou un kubeconfig.

## Couverture des exigences du cahier des charges

| Exigence | Fichiers / preuve |
| --- | --- |
| Git et branches | `.gitignore`, règles de protection à activer sur GitHub, historique personnel |
| Build, tests et couverture | `pom.xml`, `src/test`, rapport JaCoCo dans `target/site/jacoco/` |
| Qualité et sécurité | workflow : SonarQube optionnel, Gitleaks, Trivy |
| Docker et registre | `Dockerfile`, `docker-compose.yml`, publication GHCR |
| IaC, configuration | `terraform/eks`, `ansible/` |
| Kubernetes, 3 environnements, rollback | `kubernetes/overlays`, workflows recette/production, commande de rollback ci-dessus |
| Métriques et alertes | Actuator/Prometheus, ServiceMonitor, 4 règles Prometheus |
| Logs | Loki + Fluent Bit, voir guide de déploiement |
| Documentation | README et répertoire `docs/` |

## Limites à connaître

Le cluster EKS n'est pas créé automatiquement par ce dépôt : il faut un compte AWS, des autorisations IAM et les outils AWS CLI/Terraform. Un cluster EKS, ses machines, le NAT et le stockage AWS peuvent générer des frais. Ne lance pas `terraform apply` avant d'avoir vérifié les coûts, la région et les CIDR. `terraform destroy` supprime les ressources gérées, mais vérifier d'abord les données à conserver.

Les noms `location.example.com` et les certificats TLS sont des exemples. Il faut les remplacer par un domaine et fournir le certificat avant d'exposer l'API. Aucun secret réel n'est inclus dans le dépôt.
