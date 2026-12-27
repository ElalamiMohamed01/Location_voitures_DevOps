# Architecture

```mermaid
flowchart LR
  Dev[Développeur] --> Git[GitHub]
  Git --> CI[GitHub Actions<br/>Maven, JaCoCo, Gitleaks, Trivy]
  CI --> GHCR[GHCR<br/>image tag SHA]
  CI -->|OIDC + push develop| Recette[Kubernetes / recette]
  CI -->|validation manuelle| Prod[Kubernetes / production]
  TF[Terraform] --> AWS[AWS VPC + EKS]
  Ansible[Ansible + Kustomize] --> AWS
  Recette --> DB1[(PostgreSQL + PVC)]
  Prod --> DB2[(PostgreSQL + PVC)]
  Prom[Prometheus + Alertmanager] --> API[Actuator /prometheus]
  Grafana --> Prom
  API --> Loki[Loki]
  FluentBit[Fluent Bit] --> Loki
```

L'API est une application Spring Boot sans état ; les réservations sont stockées dans PostgreSQL avec migrations Flyway. Les trois namespaces (`development`, `staging`, `production`) partagent les mêmes manifests de base, puis Kustomize ajuste l'image, l'hôte et le nombre de réplicas. L'image publiée est identifiée par le SHA Git afin que le déploiement soit traçable et réversible.

La recette est déployée depuis `develop`. La production est déclenchée manuellement depuis le workflow dédié ; les reviewers obligatoires se configurent dans les environnements GitHub. L'accès de GitHub à AWS utilise OIDC, pas une clé AWS permanente dans le dépôt. Les métriques sont exposées par Spring Boot Actuator, les logs du conteneur sont collectés par Fluent Bit vers Loki, et Alertmanager envoie les alertes par e-mail après configuration SMTP.

La disponibilité 99,5 %, la latence p95 sous 300 ms et la détection sous cinq minutes sont des objectifs à mesurer lors de la démonstration. Ce dépôt installe les instruments et les règles ; il ne prétend pas prouver ces objectifs sans tests de charge et observation dans le cluster.
